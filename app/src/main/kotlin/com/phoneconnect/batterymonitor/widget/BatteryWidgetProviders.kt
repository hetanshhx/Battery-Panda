package com.phoneconnect.batterymonitor.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.widget.RemoteViews
import com.phoneconnect.batterymonitor.BuildConfig
import com.phoneconnect.batterymonitor.MainActivity
import com.phoneconnect.batterymonitor.diag.DevDiagnostics
import com.phoneconnect.batterymonitor.R
import com.phoneconnect.batterymonitor.data.BatteryHistoryStore
import com.phoneconnect.batterymonitor.data.BatteryRepository
import com.phoneconnect.batterymonitor.data.BatterySample
import com.phoneconnect.batterymonitor.data.NothingColorProfile
import com.phoneconnect.batterymonitor.data.TemperatureUnit
import com.phoneconnect.batterymonitor.data.ThemeMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class WidgetPrefs(
    val themeChoice: String = THEME_FOLLOW_APP,
    val profileName: String = PROFILE_FOLLOW_APP,
    val showSecondary: Boolean = true
) {
    companion object {
        const val THEME_FOLLOW_APP = "FOLLOW"
        const val THEME_DARK = "DARK"
        const val THEME_LIGHT = "LIGHT"
        const val PROFILE_FOLLOW_APP = "FOLLOW"

        private const val PREFS_NAME = "battery_panda_widgets"

        fun load(context: Context, widgetId: Int): WidgetPrefs {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return WidgetPrefs(
                themeChoice = prefs.getString("w_${widgetId}_theme", THEME_FOLLOW_APP) ?: THEME_FOLLOW_APP,
                profileName = prefs.getString("w_${widgetId}_profile", PROFILE_FOLLOW_APP) ?: PROFILE_FOLLOW_APP,
                showSecondary = prefs.getBoolean("w_${widgetId}_sec", true)
            )
        }

        fun save(context: Context, widgetId: Int, data: WidgetPrefs) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString("w_${widgetId}_theme", data.themeChoice)
                .putString("w_${widgetId}_profile", data.profileName)
                .putBoolean("w_${widgetId}_sec", data.showSecondary)
                .apply()
        }

        fun delete(context: Context, widgetId: Int) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .remove("w_${widgetId}_theme")
                .remove("w_${widgetId}_profile")
                .remove("w_${widgetId}_sec")
                .apply()
        }
    }
}

object BatteryWidgetUpdater {

    fun updateAll(context: Context) {
        val t0 = SystemClock.elapsedRealtime()
        val mgr = AppWidgetManager.getInstance(context)
        val compactIds = mgr.getAppWidgetIds(ComponentName(context, BatteryCompactWidgetProvider::class.java))
        if (compactIds.isNotEmpty()) updateCompact(context, mgr, compactIds)

        val overviewIds = mgr.getAppWidgetIds(ComponentName(context, BatteryOverviewWidgetProvider::class.java))
        if (overviewIds.isNotEmpty()) updateOverview(context, mgr, overviewIds)

        val usageIds = mgr.getAppWidgetIds(ComponentName(context, BatteryUsageWidgetProvider::class.java))
        if (usageIds.isNotEmpty()) updateUsage(context, mgr, usageIds)
        val totalWidgets = compactIds.size + overviewIds.size + usageIds.size
        if (BuildConfig.DEV_DIAGNOSTICS && totalWidgets > 0) {
            DevDiagnostics.logEvent(
                context,
                "WIDGET_UPDATE",
                durationMs = SystemClock.elapsedRealtime() - t0,
                details = mapOf("count" to totalWidgets)
            )
        }
    }

    private fun resolveColors(context: Context, widgetId: Int, store: BatteryHistoryStore): Triple<Boolean, Int, Int> {
        val wPrefs = WidgetPrefs.load(context, widgetId)
        val appSettings = store.settings.value
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (wPrefs.themeChoice) {
            WidgetPrefs.THEME_DARK -> true
            WidgetPrefs.THEME_LIGHT -> false
            else -> when (appSettings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
        }
        val profile = runCatching {
            if (wPrefs.profileName == WidgetPrefs.PROFILE_FOLLOW_APP) {
                appSettings.colorProfile
            } else {
                NothingColorProfile.valueOf(wPrefs.profileName)
            }
        }.getOrDefault(appSettings.colorProfile)

        val accentInt = (if (isDark) profile.darkAccentHex else profile.lightAccentHex).toInt()
        val primaryInt = if (isDark) AndroidColor.parseColor("#F5F5F7") else AndroidColor.parseColor("#0D0D10")
        return Triple(isDark, accentInt, primaryInt)
    }

    private fun launchAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            10,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun formatTemp(celsius: Float, unit: TemperatureUnit): String {
        return when (unit) {
            TemperatureUnit.CELSIUS -> String.format(Locale.US, "%.1f°C", celsius)
            TemperatureUnit.FAHRENHEIT -> String.format(Locale.US, "%.1f°F", (celsius * 9f / 5f) + 32f)
        }
    }

    fun updateCompact(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val store = BatteryHistoryStore.getInstance(context)
        val repo = BatteryRepository(context, store)
        val snapshot = repo.readSnapshot()
        val tempUnit = store.settings.value.temperatureUnit

        for (id in ids) {
            val wPrefs = WidgetPrefs.load(context, id)
            val (isDark, accentInt, primaryInt) = resolveColors(context, id, store)
            val mutedInt = if (isDark) AndroidColor.parseColor("#8A8A96") else AndroidColor.parseColor("#666670")
            val views = RemoteViews(context.packageName, R.layout.widget_compact).apply {
                setInt(R.id.widget_root, "setBackgroundResource", if (isDark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light)
                setTextColor(R.id.widget_title, accentInt)
                setTextColor(R.id.widget_level, primaryInt)
                setTextColor(R.id.widget_source, mutedInt)
                setTextColor(R.id.widget_sub, mutedInt)

                setTextViewText(R.id.widget_source, snapshot.plugTypeLabel)
                setTextViewText(R.id.widget_level, "${snapshot.level}%")
                val sub = if (wPrefs.showSecondary) {
                    "${formatTemp(snapshot.temperatureCelsius, tempUnit)} • ${String.format(Locale.US, "%.2fV", snapshot.voltageVolts)}"
                } else {
                    snapshot.statusLabel
                }
                setTextViewText(R.id.widget_sub, sub)
                setImageViewBitmap(
                    R.id.widget_graph,
                    renderDotBarBitmap(snapshot.level, accentInt, isDark)
                )
                setOnClickPendingIntent(R.id.widget_root, launchAppIntent(context))
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateOverview(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val store = BatteryHistoryStore.getInstance(context)
        val repo = BatteryRepository(context, store)
        val snapshot = repo.readSnapshot()
        val tempUnit = store.settings.value.temperatureUnit
        val recentSamples = store.samples.value.takeLast(48)
        val combinedCycles = (snapshot.cycleCount?.takeIf { it > 0 } ?: 0).toFloat() + snapshot.trackedCycles

        for (id in ids) {
            val wPrefs = WidgetPrefs.load(context, id)
            val (isDark, accentInt, primaryInt) = resolveColors(context, id, store)
            val mutedInt = if (isDark) AndroidColor.parseColor("#8A8A96") else AndroidColor.parseColor("#666670")
            val views = RemoteViews(context.packageName, R.layout.widget_overview).apply {
                setInt(R.id.widget_root, "setBackgroundResource", if (isDark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light)
                setTextColor(R.id.widget_title, accentInt)
                setTextColor(R.id.widget_level, primaryInt)
                setTextColor(R.id.widget_status, mutedInt)
                setTextColor(R.id.widget_eta, mutedInt)
                setTextColor(R.id.widget_metric_1, primaryInt)
                setTextColor(R.id.widget_metric_2, primaryInt)
                setTextColor(R.id.widget_metric_3, primaryInt)

                setTextViewText(R.id.widget_status, "${snapshot.statusLabel} // ${snapshot.plugTypeLabel}")
                setTextViewText(R.id.widget_level, "${snapshot.level}%")

                val etaLine = buildString {
                    append(snapshot.estimatedTimeRemaining ?: "Standby")
                    if (wPrefs.showSecondary && snapshot.currentMa != null) {
                        val watts = snapshot.powerWatts?.let { String.format(Locale.US, "%.1f W", it) } ?: ""
                        append("\n${snapshot.currentMa} mA")
                        if (watts.isNotEmpty()) append(" • $watts")
                    }
                }
                setTextViewText(R.id.widget_eta, etaLine)

                val healthStr = snapshot.healthPercent?.let { "HEALTH: $it%" } ?: "HEALTH: --"
                setTextViewText(R.id.widget_metric_1, healthStr)
                setTextViewText(R.id.widget_metric_2, "TEMP: ${formatTemp(snapshot.temperatureCelsius, tempUnit)}")
                setTextViewText(R.id.widget_metric_3, String.format(Locale.US, "CYC: %.2f", combinedCycles))
                setImageViewBitmap(
                    R.id.widget_graph,
                    renderTrendBitmap(recentSamples, isDark, snapshot.level)
                )
                setOnClickPendingIntent(R.id.widget_root, launchAppIntent(context))
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateUsage(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val store = BatteryHistoryStore.getInstance(context)
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val today = store.loadDailyUsageCacheMap()[todayKey]
        val startOfDayMs = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todaySamples = store.samples.value.filter { it.timestampMillis >= startOfDayMs }
        var chargedPct = 0
        var drainedPct = 0
        for (i in 1 until todaySamples.size) {
            val delta = todaySamples[i].level - todaySamples[i - 1].level
            if (delta > 0) chargedPct += delta else if (delta < 0) drainedPct += -delta
        }

        for (id in ids) {
            val wPrefs = WidgetPrefs.load(context, id)
            val (isDark, accentInt, primaryInt) = resolveColors(context, id, store)
            val mutedInt = if (isDark) AndroidColor.parseColor("#8A8A96") else AndroidColor.parseColor("#666670")
            val views = RemoteViews(context.packageName, R.layout.widget_usage).apply {
                setInt(R.id.widget_root, "setBackgroundResource", if (isDark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light)
                setTextColor(R.id.widget_title, accentInt)
                setTextColor(R.id.widget_sot, primaryInt)
                setTextColor(R.id.widget_wakeups, mutedInt)
                setTextColor(R.id.widget_est_used, mutedInt)
                setTextColor(R.id.widget_top_app, primaryInt)

                if (today != null) {
                    setTextViewText(R.id.widget_wakeups, "${today.totalWakeups} WAKE-UPS")
                    setTextViewText(R.id.widget_sot, formatDurationCompact(today.totalScreenOnTimeMs))
                    val rightText = if (wPrefs.showSecondary) {
                        String.format(
                            Locale.US,
                            "+%d%% / -%d%%\n~%.0f%% Est. Used",
                            chargedPct,
                            drainedPct,
                            today.totalEstimatedDrainPercent
                        )
                    } else {
                        "SCREEN-ON TIME"
                    }
                    setTextViewText(R.id.widget_est_used, rightText)
                    val topApp = today.apps.firstOrNull()
                    val topText = if (topApp != null) {
                        "TOP: ${topApp.appName} (${formatDurationCompact(topApp.foregroundTimeMs)})"
                    } else {
                        "TOP APP: No activity yet"
                    }
                    setTextViewText(R.id.widget_top_app, topText)
                } else {
                    setTextViewText(R.id.widget_wakeups, "TODAY")
                    setTextViewText(R.id.widget_sot, "--")
                    setTextViewText(R.id.widget_est_used, "+$chargedPct% / -$drainedPct%")
                    setTextViewText(R.id.widget_top_app, "Open Battery Panda Usage tab to sync")
                }
                setImageViewBitmap(
                    R.id.widget_graph,
                    renderTrendBitmap(todaySamples, isDark, todaySamples.lastOrNull()?.level ?: 50)
                )
                setOnClickPendingIntent(R.id.widget_root, launchAppIntent(context))
            }
            manager.updateAppWidget(id, views)
        }
    }

    private fun formatDurationCompact(ms: Long): String {
        val mins = (ms / 60_000L).coerceAtLeast(0L)
        val h = mins / 60L
        val m = mins % 60L
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    private fun renderDotBarBitmap(level: Int, accentInt: Int, isDark: Boolean): Bitmap {
        val w = 360
        val h = 24
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val dots = 12
        val activeDots = ((level.coerceIn(0, 100) / 100f) * dots).toInt().coerceIn(0, dots)
        val inactiveColor = if (isDark) AndroidColor.parseColor("#2A2A32") else AndroidColor.parseColor("#D4D4DC")
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val step = w.toFloat() / dots
        val radius = 7.5f
        for (i in 0 until dots) {
            paint.color = if (i < activeDots) accentInt else inactiveColor
            canvas.drawCircle(step * i + step / 2f, h / 2f, radius, paint)
        }
        return bmp
    }

    private fun renderTrendBitmap(
        samples: List<BatterySample>,
        isDark: Boolean,
        fallbackLevel: Int
    ): Bitmap {
        val w = 600
        val h = 110
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val gridColor = if (isDark) AndroidColor.parseColor("#24242C") else AndroidColor.parseColor("#DDDDE4")
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridColor
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val padY = 10f
        val usableH = h - padY * 2f
        canvas.drawLine(0f, padY, w.toFloat(), padY, gridPaint)
        canvas.drawLine(0f, padY + usableH * 0.5f, w.toFloat(), padY + usableH * 0.5f, gridPaint)
        canvas.drawLine(0f, padY + usableH, w.toFloat(), padY + usableH, gridPaint)

        val redColor = AndroidColor.parseColor("#EF4444")
        val greenColor = AndroidColor.parseColor("#22C55E")
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = Paint.Style.STROKE
        }

        if (samples.size < 2) {
            val y = padY + usableH * (1f - fallbackLevel.coerceIn(0, 100) / 100f)
            linePaint.color = redColor
            canvas.drawLine(0f, y, w.toFloat(), y, linePaint)
            return bmp
        }

        val minT = samples.first().timestampMillis
        val spanT = (samples.last().timestampMillis - minT).coerceAtLeast(1L).toFloat()

        fun xFor(s: BatterySample) = ((s.timestampMillis - minT) / spanT) * (w - 16f) + 8f
        fun yFor(s: BatterySample) = padY + usableH * (1f - s.level.coerceIn(0, 100) / 100f)

        for (i in 1 until samples.size) {
            val prev = samples[i - 1]
            val curr = samples[i]
            val segColor = if (curr.isCharging || curr.level > prev.level) greenColor else redColor
            linePaint.color = segColor
            val path = Path().apply {
                moveTo(xFor(prev), yFor(prev))
                lineTo(xFor(curr), yFor(curr))
            }
            canvas.drawPath(path, linePaint)
        }

        val last = samples.last()
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (last.isCharging) greenColor else redColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(xFor(last), yFor(last), 6f, dotPaint)
        return bmp
    }
}

class BatteryCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateCompact(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}

class BatteryOverviewWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateOverview(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}

class BatteryUsageWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateUsage(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}
