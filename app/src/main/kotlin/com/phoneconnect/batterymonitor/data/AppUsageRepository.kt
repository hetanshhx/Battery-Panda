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
import android.os.SystemClock
import com.phoneconnect.batterymonitor.BuildConfig
import com.phoneconnect.batterymonitor.diag.DevDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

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

    suspend fun loadLast7DaysUsage(
        estimatedHourlyDrainMah: Float = 380f,
        estimatedBatteryCapacityMah: Float = 4500f,
        historyStore: BatteryHistoryStore
    ): List<AppUsageSummary> = withContext(Dispatchers.IO) {
        if (!hasUsageAccessPermission()) return@withContext emptyList()

        val t0 = SystemClock.elapsedRealtime()
        val pm = appContext.packageManager
        val cachedByDate = historyStore.loadDailyUsageCacheMap()
        val dateKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val shortDayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val fullDayFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val now = System.currentTimeMillis()

        val days = (0..6).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startTime = cal.timeInMillis
            val endTime = if (daysAgo == 0) now else (startTime + 86_400_000L - 1L)
            val dateKey = dateKeyFmt.format(cal.time)
            val dayLabel = when (daysAgo) {
                0 -> "Today"
                1 -> "Yesterday"
                else -> shortDayFmt.format(cal.time)
            }
            val fullLabel = fullDayFmt.format(cal.time)

            val cached = cachedByDate[dateKey]
            if (daysAgo >= 1 && cached != null && cached.apps.isNotEmpty()) {
                cached.copy(
                    dayLabel = dayLabel,
                    fullDateLabel = fullLabel,
                    apps = cached.apps.map { item ->
                        item.copy(icon = runCatching { pm.getApplicationIcon(item.packageName) }.getOrNull())
                    }
                )
            } else {
                val fresh = queryDaySummary(
                    startTime = startTime,
                    endTime = endTime,
                    dateKey = dateKey,
                    dayLabel = dayLabel,
                    fullDateLabel = fullLabel,
                    estimatedHourlyDrainMah = estimatedHourlyDrainMah,
                    estimatedBatteryCapacityMah = estimatedBatteryCapacityMah
                )

                if (fresh.apps.isNotEmpty() || daysAgo == 0) {
                    fresh
                } else if (cached != null) {
                    cached.copy(
                        dayLabel = dayLabel,
                        fullDateLabel = fullLabel,
                        apps = cached.apps.map { item ->
                            item.copy(icon = runCatching { pm.getApplicationIcon(item.packageName) }.getOrNull())
                        }
                    )
                } else {
                    fresh
                }
            }
        }

        val allowedKeys = days.map { it.dateKey }.toSet()
        historyStore.saveDailyUsageCache(days, allowedKeys)
        if (BuildConfig.DEV_DIAGNOSTICS) {
            val today = days.firstOrNull()
            DevDiagnostics.logEvent(
                appContext,
                "USAGE_QUERY",
                durationMs = SystemClock.elapsedRealtime() - t0,
                details = mapOf(
                    "days" to days.size,
                    "todayApps" to (today?.apps?.size ?: 0),
                    "todaySotMin" to ((today?.totalScreenOnTimeMs ?: 0L) / 60_000L),
                    "todayEstPct" to String.format(Locale.US, "%.1f", today?.totalEstimatedDrainPercent ?: 0f),
                    "hourlyDrainMah" to estimatedHourlyDrainMah.toInt()
                )
            )
        }
        days
    }

    suspend fun loadUsageSummary(
        hoursBack: Int = 24,
        estimatedHourlyDrainMah: Float = 380f,
        estimatedBatteryCapacityMah: Float = 4500f
    ): AppUsageSummary = withContext(Dispatchers.IO) {
        if (!hasUsageAccessPermission()) return@withContext AppUsageSummary()
        val endTime = System.currentTimeMillis()
        val startTime = endTime - hoursBack * 3_600_000L
        queryDaySummary(
            startTime = startTime,
            endTime = endTime,
            dateKey = "",
            dayLabel = "Today",
            fullDateLabel = "",
            estimatedHourlyDrainMah = estimatedHourlyDrainMah,
            estimatedBatteryCapacityMah = estimatedBatteryCapacityMah
        )
    }

    private fun queryDaySummary(
        startTime: Long,
        endTime: Long,
        dateKey: String,
        dayLabel: String,
        fullDateLabel: String,
        estimatedHourlyDrainMah: Float,
        estimatedBatteryCapacityMah: Float
    ): AppUsageSummary {
        val usageStatsManager = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val stats = usageStatsManager.queryAndAggregateUsageStats(startTime, endTime)
        val eventsResult = querySystemEvents(usageStatsManager, startTime, endTime)
        val screenOnMs = eventsResult.screenOnMs
        val wakeupsByPkg = eventsResult.wakeupsByPkg
        val networkByUid = queryNetworkByUid(startTime, endTime)

        val mergedPackages = (stats?.keys.orEmpty() + eventsResult.foregroundMsByPkg.keys).distinct()
        if (mergedPackages.isEmpty()) {
            return AppUsageSummary(
                dateKey = dateKey,
                dayLabel = dayLabel,
                fullDateLabel = fullDateLabel,
                totalScreenOnTimeMs = screenOnMs
            )
        }

        val pm = appContext.packageManager
        val resolvedEntries = mergedPackages.mapNotNull { pkg ->
            val stat = stats?.get(pkg)
            // Prefer exact event-based foreground duration so bucket boundaries don't skew Today's usage.
            val fgMs = eventsResult.foregroundMsByPkg[pkg] ?: stat?.totalTimeInForeground ?: 0L
            if (fgMs < 15_000L) return@mapNotNull null
            Triple(pkg, fgMs, stat)
        }
            .sortedByDescending { it.second }
            .take(30)

        val totalForegroundMs = resolvedEntries.sumOf { it.second }.coerceAtLeast(1L)

        val apps = resolvedEntries.mapNotNull { (pkg, fgMs, stat) ->
            val appInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
            }.getOrNull()

            val isSystemOnly = appInfo != null &&
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                pm.getLaunchIntentForPackage(pkg) == null
            if (isSystemOnly) return@mapNotNull null

            val appName = appInfo?.let { pm.getApplicationLabel(it).toString() }
                ?: pkg.substringAfterLast('.')
            val icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()

            val uid = appInfo?.uid ?: -1
            val (rxBytes, txBytes) = networkByUid[uid] ?: (0L to 0L)
            val wakeups = wakeupsByPkg[pkg] ?: 0
            val bgServiceMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                stat?.totalTimeForegroundServiceUsed ?: 0L
            } else {
                0L
            }

            val hoursUsed = fgMs / 3_600_000f
            val estMah = hoursUsed * estimatedHourlyDrainMah
            val estPercent = (estMah / estimatedBatteryCapacityMah) * 100f
            val sharePercent = (fgMs.toFloat() / totalForegroundMs) * 100f

            AppUsageItem(
                packageName = pkg,
                appName = appName,
                icon = icon,
                foregroundTimeMs = fgMs,
                backgroundServiceTimeMs = bgServiceMs,
                wakeupCount = wakeups,
                networkRxBytes = rxBytes,
                networkTxBytes = txBytes,
                usageSharePercent = sharePercent,
                estimatedDrainMah = estMah,
                estimatedDrainPercent = estPercent,
                lastTimeUsedMs = eventsResult.lastUsedByPkg[pkg] ?: stat?.lastTimeUsed ?: 0L
            )
        }

        val resolvedScreenOnMs = if (screenOnMs > 0L) screenOnMs else totalForegroundMs
        return AppUsageSummary(
            dateKey = dateKey,
            dayLabel = dayLabel,
            fullDateLabel = fullDateLabel,
            totalScreenOnTimeMs = resolvedScreenOnMs,
            totalWakeups = apps.sumOf { it.wakeupCount },
            totalNetworkBytes = apps.sumOf { it.totalNetworkBytes },
            totalEstimatedDrainMah = apps.sumOf { it.estimatedDrainMah.toDouble() }.toFloat(),
            totalEstimatedDrainPercent = apps.sumOf { it.estimatedDrainPercent.toDouble() }.toFloat(),
            apps = apps
        )
    }

    private data class DayEventsResult(
        val screenOnMs: Long,
        val wakeupsByPkg: Map<String, Int>,
        val foregroundMsByPkg: Map<String, Long>,
        val lastUsedByPkg: Map<String, Long>
    )

    private fun querySystemEvents(
        usageStatsManager: UsageStatsManager,
        startTime: Long,
        endTime: Long
    ): DayEventsResult {
        val wakeups = mutableMapOf<String, Int>()
        val foregroundMs = mutableMapOf<String, Long>()
        val activeStartByPkg = mutableMapOf<String, Long>()
        val lastUsedByPkg = mutableMapOf<String, Long>()
        var screenOnTotalMs = 0L
        var lastScreenOnStart: Long? = null

        val events = runCatching { usageStatsManager.queryEvents(startTime, endTime) }.getOrNull()
            ?: return DayEventsResult(0L, emptyMap(), emptyMap(), emptyMap())

        fun closePackageSession(pkg: String, closeAt: Long) {
            val startedAt = activeStartByPkg.remove(pkg) ?: return
            if (closeAt > startedAt) {
                foregroundMs[pkg] = (foregroundMs[pkg] ?: 0L) + (closeAt - startedAt)
            }
            lastUsedByPkg[pkg] = maxOf(lastUsedByPkg[pkg] ?: 0L, closeAt)
        }

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName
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
                    // Close any active foreground app when the screen turns off.
                    activeStartByPkg.keys.toList().forEach { activePkg ->
                        closePackageSession(activePkg, event.timeStamp)
                    }
                }
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!pkg.isNullOrBlank()) {
                        wakeups[pkg] = (wakeups[pkg] ?: 0) + 1
                        if (!activeStartByPkg.containsKey(pkg)) {
                            activeStartByPkg[pkg] = event.timeStamp
                        }
                        lastUsedByPkg[pkg] = maxOf(lastUsedByPkg[pkg] ?: 0L, event.timeStamp)
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    if (!pkg.isNullOrBlank()) {
                        closePackageSession(pkg, event.timeStamp)
                    }
                }
            }
        }
        // If screen or an app is currently active, add elapsed time until endTime.
        lastScreenOnStart?.let { start ->
            if (endTime > start) {
                screenOnTotalMs += (endTime - start)
            }
        }
        activeStartByPkg.keys.toList().forEach { activePkg ->
            closePackageSession(activePkg, endTime)
        }

        return DayEventsResult(screenOnTotalMs, wakeups, foregroundMs, lastUsedByPkg)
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
