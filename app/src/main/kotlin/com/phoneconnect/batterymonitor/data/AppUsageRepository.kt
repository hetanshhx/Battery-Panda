package com.phoneconnect.batterymonitor.data

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppUsageRepository(private val context: Context) {

    private val appContext = context.applicationContext

    fun hasUsageAccessPermission(): Boolean {
        val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun loadUsageSummary(
        hoursBack: Int = 24,
        estimatedHourlyDrainMah: Float = 380f,
        estimatedBatteryCapacityMah: Float = 4500f
    ): AppUsageSummary = withContext(Dispatchers.IO) {
        if (!hasUsageAccessPermission()) return@withContext AppUsageSummary()

        val usageStatsManager = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val startTime = endTime - hoursBack * 3_600_000L

        val stats = usageStatsManager.queryAndAggregateUsageStats(startTime, endTime)
        val (screenOnMs, wakeupsByPkg) = querySystemEvents(usageStatsManager, startTime, endTime)
        val networkByUid = queryNetworkByUid(startTime, endTime)

        if (stats.isNullOrEmpty()) {
            return@withContext AppUsageSummary(totalScreenOnTimeMs = screenOnMs)
        }

        val pm = appContext.packageManager
        val filtered = stats.values
            .filter { it.totalTimeInForeground >= 15_000L }
            .sortedByDescending { it.totalTimeInForeground }
            .take(30)

        val totalForegroundMs = filtered.sumOf { it.totalTimeInForeground }.coerceAtLeast(1L)

        val apps = filtered.mapNotNull { stat ->
            val appInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(stat.packageName, PackageManager.ApplicationInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(stat.packageName, 0)
                }
            }.getOrNull()

            val isSystemOnly = appInfo != null &&
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                pm.getLaunchIntentForPackage(stat.packageName) == null
            if (isSystemOnly) return@mapNotNull null

            val appName = appInfo?.let { pm.getApplicationLabel(it).toString() }
                ?: stat.packageName.substringAfterLast('.')
            val icon = runCatching { pm.getApplicationIcon(stat.packageName) }.getOrNull()

            val uid = appInfo?.uid ?: -1
            val (rxBytes, txBytes) = networkByUid[uid] ?: (0L to 0L)
            val wakeups = wakeupsByPkg[stat.packageName] ?: 0
            val bgServiceMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                stat.totalTimeForegroundServiceUsed
            } else {
                0L
            }

            val hoursUsed = stat.totalTimeInForeground / 3_600_000f
            val estMah = hoursUsed * estimatedHourlyDrainMah
            val estPercent = (estMah / estimatedBatteryCapacityMah) * 100f
            val sharePercent = (stat.totalTimeInForeground.toFloat() / totalForegroundMs) * 100f

            AppUsageItem(
                packageName = stat.packageName,
                appName = appName,
                icon = icon,
                foregroundTimeMs = stat.totalTimeInForeground,
                backgroundServiceTimeMs = bgServiceMs,
                wakeupCount = wakeups,
                networkRxBytes = rxBytes,
                networkTxBytes = txBytes,
                usageSharePercent = sharePercent,
                estimatedDrainMah = estMah,
                estimatedDrainPercent = estPercent,
                lastTimeUsedMs = stat.lastTimeUsed
            )
        }

        val resolvedScreenOnMs = if (screenOnMs > 0L) screenOnMs else totalForegroundMs
        AppUsageSummary(
            totalScreenOnTimeMs = resolvedScreenOnMs,
            totalWakeups = apps.sumOf { it.wakeupCount },
            totalNetworkBytes = apps.sumOf { it.totalNetworkBytes },
            totalEstimatedDrainMah = apps.sumOf { it.estimatedDrainMah.toDouble() }.toFloat(),
            apps = apps
        )
    }

    private fun querySystemEvents(
        usageStatsManager: UsageStatsManager,
        startTime: Long,
        endTime: Long
    ): Pair<Long, Map<String, Int>> {
        val wakeups = mutableMapOf<String, Int>()
        var screenOnTotalMs = 0L
        var lastScreenOnStart: Long? = null

        val events = runCatching { usageStatsManager.queryEvents(startTime, endTime) }.getOrNull()
            ?: return 0L to emptyMap()

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.SCREEN_INTERACTIVE -> {
                    if (lastScreenOnStart == null) {
                        lastScreenOnStart = event.timeStamp
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    val start = lastScreenOnStart
                    if (start != null && event.timeStamp > start) {
                        screenOnTotalMs += (event.timeStamp - start)
                    }
                    lastScreenOnStart = null
                }
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    val pkg = event.packageName
                    if (!pkg.isNullOrBlank()) {
                        wakeups[pkg] = (wakeups[pkg] ?: 0) + 1
                    }
                }
            }
        }
        // If screen is currently on, add elapsed time until endTime
        lastScreenOnStart?.let { start ->
            if (endTime > start) {
                screenOnTotalMs += (endTime - start)
            }
        }

        return screenOnTotalMs to wakeups
    }

    private fun queryNetworkByUid(startTime: Long, endTime: Long): Map<Int, Pair<Long, Long>> {
        val nsm = appContext.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return emptyMap()

        val totals = mutableMapOf<Int, Pair<Long, Long>>()
        val bucket = NetworkStats.Bucket()

        @Suppress("DEPRECATION")
        val transportTypes = listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)

        for (type in transportTypes) {
            runCatching {
                val stats = nsm.querySummary(type, null, startTime, endTime)
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val uid = bucket.uid
                    val prev = totals[uid] ?: (0L to 0L)
                    totals[uid] = (prev.first + bucket.rxBytes) to (prev.second + bucket.txBytes)
                }
                stats.close()
            }
        }
        return totals
    }
}
