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
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.widget.RemoteViews
import com.phoneconnect.batterymonitor.BuildConfig
import com.phoneconnect.batterymonitor.MainActivity
import com.phoneconnect.batterymonitor.R
import com.phoneconnect.batterymonitor.data.AppUsageItem
import com.phoneconnect.batterymonitor.data.BatteryHistoryStore
import com.phoneconnect.batterymonitor.data.BatteryRepository
import com.phoneconnect.batterymonitor.data.BatterySample
import com.phoneconnect.batterymonitor.data.NothingColorProfile
import com.phoneconnect.batterymonitor.data.TemperatureUnit
import com.phoneconnect.batterymonitor.data.ThemeMode
import com.phoneconnect.batterymonitor.diag.DevDiagnostics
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

        val ov2x1 = mgr.getAppWidgetIds(ComponentName(context, BatteryOverview2x1WidgetProvider::class.java))
        if (ov2x1.isNotEmpty()) updateOverview2x1(context, mgr, ov2x1)

        val ov2x2 = mgr.getAppWidgetIds(ComponentName(context, BatteryOverview2x2WidgetProvider::class.java))
        if (ov2x2.isNotEmpty()) updateOverview2x2(context, mgr, ov2x2)

        val ov4x2 = mgr.getAppWidgetIds(ComponentName(context, BatteryOverviewWidgetProvider::class.java))
        if (ov4x2.isNotEmpty()) updateOverview4x2(context, mgr, ov4x2)

        val us2x1 = mgr.getAppWidgetIds(ComponentName(context, BatteryUsage2x1WidgetProvider::class.java))
        if (us2x1.isNotEmpty()) updateUsage2x1(context, mgr, us2x1)

        val us2x2 = mgr.getAppWidgetIds(ComponentName(context, BatteryUsage2x2WidgetProvider::class.java))
        if (us2x2.isNotEmpty()) updateUsage2x2(context, mgr, us2x2)

        val us4x2 = mgr.getAppWidgetIds(ComponentName(context, BatteryUsageWidgetProvider::class.java))
        if (us4x2.isNotEmpty()) updateUsage4x2(context, mgr, us4x2)

        val totalWidgets = ov2x1.size + ov2x2.size + ov4x2.size + us2x1.size + us2x2.size + us4x2.size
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

    fun updateOverview2x1(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val store = BatteryHistoryStore.getInstance(context)
        val repo = BatteryRepository(context, store)
        val snapshot = repo.readSnapshot()
        val tempUnit = store.settings.value.temperatureUnit

        for (id in ids) {
            val wPrefs = WidgetPrefs.load(context, id)
            val (isDark, accentInt, primaryInt) = resolveColors(context, id, store)
            val mutedInt = if (isDark) AndroidColor.parseColor("#8A8A96") else AndroidColor.parseColor("#666670")
            val views = RemoteViews(context.packageName, R.layout.widget_overview_2x1).apply {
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

    fun updateOverview2x2(context: Context, manager: AppWidgetManager, ids: IntArray) =
        updateOverviewLayout(context, manager, ids, R.layout.widget_overview_2x2, compact = true)

    fun updateOverview4x2(context: Context, manager: AppWidgetManager, ids: IntArray) =
        updateOverviewLayout(context, manager, ids, R.layout.widget_overview, compact = false)

    private fun updateOverviewLayout(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        layoutRes: Int,
        compact: Boolean
    ) {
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
            val views = RemoteViews(context.packageName, layoutRes).apply {
                setInt(R.id.widget_root, "setBackgroundResource", if (isDark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light)
                setTextColor(R.id.widget_title, accentInt)
                setTextColor(R.id.widget_level, primaryInt)
                setTextColor(R.id.widget_status, mutedInt)
                setTextColor(R.id.widget_eta, mutedInt)
                setTextColor(R.id.widget_metric_1, primaryInt)
                setTextColor(R.id.widget_metric_2, primaryInt)
                if (!compact) setTextColor(R.id.widget_metric_3, primaryInt)

                setTextViewText(
                    R.id.widget_status,
                    if (compact) snapshot.plugTypeLabel else "${snapshot.statusLabel} // ${snapshot.plugTypeLabel}"
                )
                setTextViewText(R.id.widget_level, "${snapshot.level}%")

                val etaLine = buildString {
                    append(snapshot.estimatedTimeRemaining ?: "Standby")
                    if (wPrefs.showSecondary && snapshot.currentMa != null) {
                        if (compact) {
                            append("\n${snapshot.currentMa} mA")
                        } else {
                            val watts = snapshot.powerWatts?.let { String.format(Locale.US, "%.1f W", it) } ?: ""
                            append("\n${snapshot.currentMa} mA")
                            if (watts.isNotEmpty()) append(" • $watts")
                        }
                    }
                }
                setTextViewText(R.id.widget_eta, etaLine)

                if (compact) {
                    val healthStr = snapshot.healthPercent?.let { "HLTH: $it%" } ?: "HLTH: --"
                    setTextViewText(R.id.widget_metric_1, healthStr)
                    setTextViewText(R.id.widget_metric_2, formatTemp(snapshot.temperatureCelsius, tempUnit))
                } else {
                    val healthStr = snapshot.healthPercent?.let { "HEALTH: $it%" } ?: "HEALTH: --"
                    setTextViewText(R.id.widget_metric_1, healthStr)
                    setTextViewText(R.id.widget_metric_2, "TEMP: ${formatTemp(snapshot.temperatureCelsius, tempUnit)}")
                    setTextViewText(R.id.widget_metric_3, String.format(Locale.US, "CYC: %.2f", combinedCycles))
                }

                setImageViewBitmap(
                    R.id.widget_graph,
                    renderTrendBitmap(recentSamples, isDark, snapshot.level)
                )
                setOnClickPendingIntent(R.id.widget_root, launchAppIntent(context))
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateUsage2x1(context: Context, manager: AppWidgetManager, ids: IntArray) =
        updateUsageLayout(context, manager, ids, R.layout.widget_usage_2x1, mode = UsageWidgetMode.SIZE_2X1)

    fun updateUsage2x2(context: Context, manager: AppWidgetManager, ids: IntArray) =
        updateUsageLayout(context, manager, ids, R.layout.widget_usage_2x2, mode = UsageWidgetMode.SIZE_2X2)

    fun updateUsage4x2(context: Context, manager: AppWidgetManager, ids: IntArray) =
        updateUsageLayout(context, manager, ids, R.layout.widget_usage, mode = UsageWidgetMode.SIZE_4X2)

    private enum class UsageWidgetMode { SIZE_2X1, SIZE_2X2, SIZE_4X2 }

    private fun updateUsageLayout(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        layoutRes: Int,
        mode: UsageWidgetMode
    ) {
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
            val views = RemoteViews(context.packageName, layoutRes).apply {
                setInt(R.id.widget_root, "setBackgroundResource", if (isDark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light)
                setTextColor(R.id.widget_title, accentInt)
                setTextColor(R.id.widget_sot, primaryInt)
                setTextColor(R.id.widget_wakeups, mutedInt)
                if (mode != UsageWidgetMode.SIZE_2X1) setTextColor(R.id.widget_est_used, mutedInt)
                if (mode != UsageWidgetMode.SIZE_2X2) setTextColor(R.id.widget_top_app, primaryInt)

                if (today != null) {
                    setTextViewText(
                        R.id.widget_wakeups,
                        if (mode == UsageWidgetMode.SIZE_4X2) "${today.totalWakeups} WAKE-UPS" else "${today.totalWakeups} WK"
                    )
                    setTextViewText(R.id.widget_sot, formatDurationCompact(today.totalScreenOnTimeMs))
                    val topApp = today.apps.firstOrNull()

                    if (mode == UsageWidgetMode.SIZE_2X1) {
                        val topStr = if (topApp != null) {
                            "${topApp.appName} (${String.format(Locale.US, "%.0f%%", topApp.usageSharePercent)})"
                        } else {
                            "No activity"
                        }
                        setTextViewText(R.id.widget_top_app, topStr)
                    } else {
                        val rightText = if (wPrefs.showSecondary) {
                            if (mode == UsageWidgetMode.SIZE_2X2) {
                                String.format(Locale.US, "~%.0f%% USED", today.totalEstimatedDrainPercent)
                            } else {
                                String.format(
                                    Locale.US,
                                    "+%d%% / -%d%%\n~%.0f%% Est. Used",
                                    chargedPct,
                                    drainedPct,
                                    today.totalEstimatedDrainPercent
                                )
                            }
                        } else {
                            if (mode == UsageWidgetMode.SIZE_2X2) "SCREEN-ON" else "SCREEN-ON TIME"
                        }
                        setTextViewText(R.id.widget_est_used, rightText)

                        if (mode == UsageWidgetMode.SIZE_4X2) {
                            val topText = if (topApp != null) {
                                "TOP: ${topApp.appName} (${formatDurationCompact(topApp.foregroundTimeMs)})"
                            } else {
                                "TOP APP: No activity yet"
                            }
                            setTextViewText(R.id.widget_top_app, topText)
                        }
                    }
                } else {
                    setTextViewText(R.id.widget_wakeups, "TODAY")
                    setTextViewText(R.id.widget_sot, "--")
                    if (mode == UsageWidgetMode.SIZE_2X1) {
                        setTextViewText(R.id.widget_top_app, "Open app to sync")
                    } else {
                        setTextViewText(R.id.widget_est_used, "+$chargedPct% / -$drainedPct%")
                        if (mode == UsageWidgetMode.SIZE_4X2) {
                            setTextViewText(R.id.widget_top_app, "Open Battery Panda Usage tab to sync")
                        }
                    }
                }

                if (mode != UsageWidgetMode.SIZE_2X1) {
                    val apps = today?.apps ?: emptyList()
                    setImageViewBitmap(
                        R.id.widget_graph,
                        renderAppUsageChartBitmap(
                            apps = apps,
                            accentInt = accentInt,
                            primaryInt = primaryInt,
                            mutedInt = mutedInt,
                            isDark = isDark,
                            maxApps = if (mode == UsageWidgetMode.SIZE_2X2) 3 else 4,
                            compact = (mode == UsageWidgetMode.SIZE_2X2)
                        )
                    )
                }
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

    private fun renderAppUsageChartBitmap(
        apps: List<AppUsageItem>,
        accentInt: Int,
        primaryInt: Int,
        mutedInt: Int,
        isDark: Boolean,
        maxApps: Int,
        compact: Boolean
    ): Bitmap {
        val w = if (compact) 360 else 640
        val h = if (compact) 150 else 130
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val topApps = apps.take(maxApps)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryInt
            textSize = if (compact) 23f else 22f
            typeface = Typeface.MONOSPACE
        }
        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInt
            textSize = if (compact) 22f else 21f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }

        if (topApps.isEmpty()) {
            textPaint.color = mutedInt
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("No app usage data yet", w / 2f, h / 2f + 8f, textPaint)
            return bmp
        }

        val trackColor = if (isDark) AndroidColor.parseColor("#24242C") else AndroidColor.parseColor("#E0E0E8")
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackColor
            style = Paint.Style.FILL
        }
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        val rowH = h.toFloat() / maxApps
        val maxShare = topApps.maxOf { it.usageSharePercent }.coerceAtLeast(1f)
        val labelMaxLen = if (compact) 9 else 14
        val nameColW = if (compact) 142f else 205f
        val pctColW = if (compact) 68f else 78f
        val barLeft = nameColW
        val barRight = w - pctColW - 8f
        val barMaxW = (barRight - barLeft).coerceAtLeast(40f)
        val barH = if (compact) 14f else 13f

        topApps.forEachIndexed { idx, item ->
            val centerY = rowH * idx + rowH / 2f
            val name = if (item.appName.length > labelMaxLen) {
                item.appName.take(labelMaxLen - 1) + "…"
            } else {
                item.appName
            }
            canvas.drawText(name, 2f, centerY + 7f, textPaint)

            val trackRect = RectF(barLeft, centerY - barH / 2f, barRight, centerY + barH / 2f)
            canvas.drawRoundRect(trackRect, barH / 2f, barH / 2f, trackPaint)

            val frac = (item.usageSharePercent / maxShare).coerceIn(0.06f, 1f)
            val fillRight = barLeft + barMaxW * frac
            barPaint.color = if (idx == 0) accentInt else mutedInt
            val fillRect = RectF(barLeft, centerY - barH / 2f, fillRight, centerY + barH / 2f)
            canvas.drawRoundRect(fillRect, barH / 2f, barH / 2f, barPaint)

            val pctLabel = String.format(Locale.US, "%.0f%%", item.usageSharePercent)
            canvas.drawText(pctLabel, w - 2f, centerY + 7f, pctPaint)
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

class BatteryOverview2x1WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateOverview2x1(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}

class BatteryOverview2x2WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateOverview2x2(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}

class BatteryOverviewWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateOverview4x2(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}

class BatteryUsage2x1WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateUsage2x1(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}

class BatteryUsage2x2WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateUsage2x2(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}

class BatteryUsageWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BatteryWidgetUpdater.updateUsage4x2(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.delete(context, it) }
    }
}
