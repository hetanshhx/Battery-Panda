package com.phoneconnect.batterymonitor.data

import android.content.Context
import android.os.SystemClock
import com.phoneconnect.batterymonitor.BuildConfig
import com.phoneconnect.batterymonitor.diag.DevDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

class BatteryHistoryStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val samplesFile = File(appContext.filesDir, "battery_samples.tsv")
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _samples = MutableStateFlow(loadSamples())
    val samples: StateFlow<List<BatterySample>> = _samples.asStateFlow()

    private var lastFlushedMillis = 0L
    private var lastFlushedLevel = -1
    private var lastFlushedCharging: Boolean? = null
    private var lastHealthSessionStartTs = prefs.getLong(KEY_LAST_HEALTH_SESSION_START_TS, 0L)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _sessionCapacities = MutableStateFlow(loadSessionCapacities())
    val sessionCapacities: StateFlow<List<Int>> = _sessionCapacities.asStateFlow()

    @Volatile
    private var cumulativeDischargedPct: Float = loadCumulativeDischargedPct()

    val trackedCycles: Float
        get() = cumulativeDischargedPct / 100f

    @Synchronized
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        saveSettings(updated)
        _settings.value = updated
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }

    fun setMonitoringEnabled(enabled: Boolean) = updateSettings { it.copy(monitoringEnabled = enabled) }

    fun completeOnboarding(enableMonitoring: Boolean) = updateSettings {
        it.copy(hasCompletedOnboarding = true, monitoringEnabled = enableMonitoring)
    }

    @Synchronized
    fun addSample(sample: BatterySample) {
        val current = _samples.value.toMutableList()
        val last = current.lastOrNull()
        val minGapMs = (_settings.value.samplingIntervalSec.coerceAtLeast(15) * 1000L) / 2L
        if (last != null &&
            sample.timestampMillis - last.timestampMillis < minGapMs &&
            last.level == sample.level &&
            last.isCharging == sample.isCharging
        ) {
            return
        }
        current.add(sample)
        val trimmed = if (current.size > MAX_SAMPLES) {
            current.takeLast(MAX_SAMPLES)
        } else {
            current
        }
        _samples.value = trimmed

        if (last != null && sample.level < last.level) {
            val delta = (last.level - sample.level).toFloat()
            cumulativeDischargedPct += delta
            prefs.edit().putFloat(KEY_CUMULATIVE_DISCHARGED_PCT, cumulativeDischargedPct).apply()
            if (BuildConfig.DEV_DIAGNOSTICS) {
                DevDiagnostics.logEvent(
                    appContext,
                    "CYCLE_DELTA",
                    details = mapOf(
                        "deltaPct" to delta,
                        "trackedCycles" to (cumulativeDischargedPct / 100f)
                    )
                )
            }
        }

        // Debounce expensive JSON serialization: flush on >=5% level change, charging state change, or every 5 minutes.
        val now = sample.timestampMillis
        val levelJump = lastFlushedLevel < 0 || abs(sample.level - lastFlushedLevel) >= 5
        val shouldFlush = levelJump ||
            sample.isCharging != lastFlushedCharging ||
            (now - lastFlushedMillis >= DISK_FLUSH_INTERVAL_MS)
        if (shouldFlush) {
            lastFlushedMillis = now
            lastFlushedLevel = sample.level
            lastFlushedCharging = sample.isCharging
            ioScope.launch {
                val t0 = SystemClock.elapsedRealtime()
                saveSamples(trimmed)
                if (BuildConfig.DEV_DIAGNOSTICS) {
                    DevDiagnostics.logEvent(
                        appContext,
                        "DISK_FLUSH",
                        durationMs = SystemClock.elapsedRealtime() - t0,
                        details = mapOf("samples" to trimmed.size)
                    )
                }
            }
        }

        // AccuBattery-style session calculation: when a contiguous charging/discharging segment
        // spans >= 10% level change with valid chargeCounterMah, record a session capacity estimate.
        evaluateLatestSession(trimmed)
    }

    fun flushSamplesNow() {
        val snapshot = _samples.value
        lastFlushedMillis = System.currentTimeMillis()
        snapshot.lastOrNull()?.let {
            lastFlushedLevel = it.level
            lastFlushedCharging = it.isCharging
        }
        saveSamples(snapshot)
    }

    private fun evaluateLatestSession(samples: List<BatterySample>) {
        if (samples.size < 6) return
        val latest = samples.last()
        val segment = samples.takeLastWhile { it.isCharging == latest.isCharging }
        val first = segment.firstOrNull { it.chargeCounterMah != null && it.chargeCounterMah > 0 } ?: return
        val last = segment.lastOrNull { it.chargeCounterMah != null && it.chargeCounterMah > 0 } ?: return
        val deltaLevel = abs(last.level - first.level)
        if (deltaLevel < 10) return

        val deltaMah = abs((last.chargeCounterMah ?: 0) - (first.chargeCounterMah ?: 0))
        if (deltaMah < 200) return

        val estimatedFullMah = ((deltaMah * 100f) / deltaLevel).roundToInt()
        if (estimatedFullMah in 1500..15000) {
            val sessions = _sessionCapacities.value.toMutableList()
            val isSameSession = first.timestampMillis == lastHealthSessionStartTs && sessions.isNotEmpty()
            val changed = if (isSameSession) {
                if (sessions.last() != estimatedFullMah) {
                    sessions[sessions.lastIndex] = estimatedFullMah
                    true
                } else {
                    false
                }
            } else {
                lastHealthSessionStartTs = first.timestampMillis
                prefs.edit().putLong(KEY_LAST_HEALTH_SESSION_START_TS, lastHealthSessionStartTs).apply()
                sessions.add(estimatedFullMah)
                true
            }
            if (changed) {
                val trimmed = sessions.takeLast(20)
                saveSessionCapacities(trimmed)
                _sessionCapacities.value = trimmed
                if (BuildConfig.DEV_DIAGNOSTICS) {
                    DevDiagnostics.logEvent(
                        appContext,
                        "HEALTH_SESSION",
                        details = mapOf(
                            "accepted" to true,
                            "updatedInPlace" to isSameSession,
                            "deltaLevel" to deltaLevel,
                            "deltaMah" to deltaMah,
                            "estimatedFullMah" to estimatedFullMah,
                            "sessionsCount" to trimmed.size
                        )
                    )
                }
            }
        } else if (BuildConfig.DEV_DIAGNOSTICS) {
            DevDiagnostics.logEvent(
                appContext,
                "HEALTH_SESSION",
                details = mapOf(
                    "accepted" to false,
                    "deltaLevel" to deltaLevel,
                    "deltaMah" to deltaMah,
                    "estimatedFullMah" to estimatedFullMah
                )
            )
        }
    }

    /**
     * Returns AccuBattery-style estimated full capacity (mAh) ONLY after extended telemetry
     * has been collected (at least 1 valid >=10% charge/discharge session).
     * Returns null while still calculating.
     */
    fun estimateAccuBatteryCapacityMah(): Int? {
        val sessions = _sessionCapacities.value
        if (sessions.isEmpty()) return null
        return sessions.average().roundToInt()
    }

    @Synchronized
    fun clearSamples() {
        runCatching { samplesFile.delete() }
        prefs.edit()
            .remove(KEY_SAMPLES)
            .remove(KEY_SESSION_CAPACITIES)
            .remove(KEY_CUMULATIVE_DISCHARGED_PCT)
            .remove(KEY_LAST_HEALTH_SESSION_START_TS)
            .apply()
        lastHealthSessionStartTs = 0L
        _samples.value = emptyList()
        _sessionCapacities.value = emptyList()
        cumulativeDischargedPct = 0f
    }

    private fun loadCumulativeDischargedPct(): Float {
        if (prefs.contains(KEY_CUMULATIVE_DISCHARGED_PCT)) {
            return prefs.getFloat(KEY_CUMULATIVE_DISCHARGED_PCT, 0f).coerceAtLeast(0f)
        }
        val existing = _samples.value
        var sum = 0f
        for (i in 1 until existing.size) {
            val diff = existing[i - 1].level - existing[i].level
            if (diff > 0) sum += diff.toFloat()
        }
        if (sum > 0f) {
            prefs.edit().putFloat(KEY_CUMULATIVE_DISCHARGED_PCT, sum).apply()
        }
        return sum
    }

    private fun loadSettings(): AppSettings {
        val theme = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name) ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)

        val profile = runCatching {
            NothingColorProfile.valueOf(
                prefs.getString(KEY_COLOR_PROFILE, NothingColorProfile.NOTHING_RED.name)
                    ?: NothingColorProfile.NOTHING_RED.name
            )
        }.getOrDefault(NothingColorProfile.NOTHING_RED)

        val tempUnit = runCatching {
            TemperatureUnit.valueOf(
                prefs.getString(KEY_TEMP_UNIT, TemperatureUnit.CELSIUS.name)
                    ?: TemperatureUnit.CELSIUS.name
            )
        }.getOrDefault(TemperatureUnit.CELSIUS)

        return AppSettings(
            themeMode = theme,
            colorProfile = profile,
            hasCompletedOnboarding = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
            monitoringEnabled = prefs.getBoolean(KEY_MONITORING_ENABLED, false),
            samplingIntervalSec = prefs.getInt(KEY_SAMPLING_INTERVAL, 60),
            startOnBoot = prefs.getBoolean(KEY_START_ON_BOOT, true),
            temperatureUnit = tempUnit,
            designCapacityOverrideMah = prefs.getInt(KEY_DESIGN_CAPACITY_OVERRIDE, 0),
            highTempAlertEnabled = prefs.getBoolean(KEY_HIGH_TEMP_ALERT, true),
            highTempThresholdCelsius = prefs.getFloat(KEY_HIGH_TEMP_THRESHOLD, 42f),
            chargeAlarmEnabled = prefs.getBoolean(KEY_CHARGE_ALARM_ENABLED, true),
            chargeAlarmPercent = prefs.getInt(KEY_CHARGE_ALARM_PERCENT, 90).coerceIn(80, 100),
            dualCellBattery = prefs.getBoolean(KEY_DUAL_CELL_BATTERY, false)
        )
    }

    private fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME_MODE, s.themeMode.name)
            .putString(KEY_COLOR_PROFILE, s.colorProfile.name)
            .putBoolean(KEY_ONBOARDING_DONE, s.hasCompletedOnboarding)
            .putBoolean(KEY_MONITORING_ENABLED, s.monitoringEnabled)
            .putInt(KEY_SAMPLING_INTERVAL, s.samplingIntervalSec)
            .putBoolean(KEY_START_ON_BOOT, s.startOnBoot)
            .putString(KEY_TEMP_UNIT, s.temperatureUnit.name)
            .putInt(KEY_DESIGN_CAPACITY_OVERRIDE, s.designCapacityOverrideMah)
            .putBoolean(KEY_HIGH_TEMP_ALERT, s.highTempAlertEnabled)
            .putFloat(KEY_HIGH_TEMP_THRESHOLD, s.highTempThresholdCelsius)
            .putBoolean(KEY_CHARGE_ALARM_ENABLED, s.chargeAlarmEnabled)
            .putInt(KEY_CHARGE_ALARM_PERCENT, s.chargeAlarmPercent)
            .putBoolean(KEY_DUAL_CELL_BATTERY, s.dualCellBattery)
            .apply()
    }

    private fun loadSessionCapacities(): List<Int> {
        val raw = prefs.getString(KEY_SESSION_CAPACITIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { i -> array.getInt(i) }
        }.getOrDefault(emptyList())
    }

    private fun saveSessionCapacities(list: List<Int>) {
        val array = JSONArray()
        list.forEach { array.put(it) }
        prefs.edit().putString(KEY_SESSION_CAPACITIES, array.toString()).apply()
    }

    private fun loadSamples(): List<BatterySample> {
        if (samplesFile.exists()) {
            val parsed = runCatching {
                buildList {
                    samplesFile.bufferedReader(Charsets.UTF_8).useLines { lines ->
                        lines.forEach { line ->
                            if (line.isBlank()) return@forEach
                            val t1 = line.indexOf('\t')
                            val t2 = if (t1 >= 0) line.indexOf('\t', t1 + 1) else -1
                            val t3 = if (t2 >= 0) line.indexOf('\t', t2 + 1) else -1
                            val t4 = if (t3 >= 0) line.indexOf('\t', t3 + 1) else -1
                            val t5 = if (t4 >= 0) line.indexOf('\t', t4 + 1) else -1
                            val t6 = if (t5 >= 0) line.indexOf('\t', t5 + 1) else -1
                            val t7 = if (t6 >= 0) line.indexOf('\t', t6 + 1) else -1
                            if (t5 >= 0) {
                                val isChargingStr = if (t6 >= 0) line.substring(t5 + 1, t6) else line.substring(t5 + 1)
                                val ccStr = when {
                                    t6 < 0 -> null
                                    t7 >= 0 -> line.substring(t6 + 1, t7)
                                    t6 + 1 < line.length -> line.substring(t6 + 1)
                                    else -> null
                                }
                                val screenOn = if (t7 >= 0 && t7 + 1 < line.length) {
                                    when (line.substring(t7 + 1)) {
                                        "1" -> true
                                        "0" -> false
                                        else -> null
                                    }
                                } else {
                                    null
                                }
                                add(
                                    BatterySample(
                                        timestampMillis = line.substring(0, t1).toLong(),
                                        level = line.substring(t1 + 1, t2).toInt(),
                                        temperatureCelsius = line.substring(t2 + 1, t3).toFloat(),
                                        voltageVolts = line.substring(t3 + 1, t4).toFloat(),
                                        currentMa = line.substring(t4 + 1, t5).toInt(),
                                        isCharging = isChargingStr == "1",
                                        chargeCounterMah = ccStr?.toIntOrNull(),
                                        screenOn = screenOn
                                    )
                                )
                            }
                        }
                    }
                }
            }.getOrNull()
            if (parsed != null) return parsed
        }

        val raw = prefs.getString(KEY_SAMPLES, null) ?: return emptyList()
        val migrated = runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        BatterySample(
                            timestampMillis = obj.getLong("t"),
                            level = obj.getInt("l"),
                            temperatureCelsius = obj.getDouble("temp").toFloat(),
                            voltageVolts = obj.getDouble("v").toFloat(),
                            currentMa = obj.getInt("ma"),
                            isCharging = obj.getBoolean("c"),
                            chargeCounterMah = if (obj.has("cc")) obj.getInt("cc") else null
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
        if (migrated.isNotEmpty()) {
            saveSamples(migrated)
            prefs.edit().remove(KEY_SAMPLES).apply()
        }
        return migrated
    }

    private fun saveSamples(samples: List<BatterySample>) {
        val sb = StringBuilder(samples.size * 42)
        for (sample in samples) {
            sb.append(sample.timestampMillis).append('\t')
                .append(sample.level).append('\t')
                .append(sample.temperatureCelsius).append('\t')
                .append(sample.voltageVolts).append('\t')
                .append(sample.currentMa).append('\t')
                .append(if (sample.isCharging) '1' else '0').append('\t')
            if (sample.chargeCounterMah != null) {
                sb.append(sample.chargeCounterMah)
            }
            sb.append('\t')
            when (sample.screenOn) {
                true -> sb.append('1')
                false -> sb.append('0')
                null -> Unit
            }
            sb.append('\n')
        }
        runCatching {
            val tmp = File(appContext.filesDir, "battery_samples.tsv.tmp")
            tmp.writeText(sb.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(samplesFile)) {
                samplesFile.writeText(sb.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    @Synchronized
    fun saveDailyUsageCache(summaries: List<AppUsageSummary>, allowedDateKeys: Set<String>) {
        val existing = loadDailyUsageCacheMap().toMutableMap()
        summaries.forEach { summary ->
            if (summary.dateKey.isNotBlank() && summary.apps.isNotEmpty()) {
                existing[summary.dateKey] = summary
            }
        }
        // Keep only the last 7 days
        val pruned = existing.filterKeys { it in allowedDateKeys }
        val root = JSONArray()
        pruned.values.forEach { s ->
            val appsArr = JSONArray()
            s.apps.forEach { app ->
                appsArr.put(
                    JSONObject().apply {
                        put("pkg", app.packageName)
                        put("name", app.appName)
                        put("fg", app.foregroundTimeMs)
                        put("bg", app.backgroundServiceTimeMs)
                        put("wk", app.wakeupCount)
                        put("rx", app.networkRxBytes)
                        put("tx", app.networkTxBytes)
                        put("sh", app.usageSharePercent.toDouble())
                        put("mah", app.estimatedDrainMah.toDouble())
                        put("pct", app.estimatedDrainPercent.toDouble())
                        put("last", app.lastTimeUsedMs)
                    }
                )
            }
            root.put(
                JSONObject().apply {
                    put("dk", s.dateKey)
                    put("dl", s.dayLabel)
                    put("fdl", s.fullDateLabel)
                    put("sot", s.totalScreenOnTimeMs)
                    put("tw", s.totalWakeups)
                    put("tn", s.totalNetworkBytes)
                    put("tmah", s.totalEstimatedDrainMah.toDouble())
                    put("tpct", s.totalEstimatedDrainPercent.toDouble())
                    put("apps", appsArr)
                }
            )
        }
        prefs.edit().putString(KEY_DAILY_USAGE_CACHE, root.toString()).apply()
    }

    fun loadDailyUsageCacheMap(): Map<String, AppUsageSummary> {
        val raw = prefs.getString(KEY_DAILY_USAGE_CACHE, null) ?: return emptyMap()
        return runCatching {
            val root = JSONArray(raw)
            buildMap {
                for (i in 0 until root.length()) {
                    val obj = root.getJSONObject(i)
                    val dateKey = obj.getString("dk")
                    val appsArr = obj.getJSONArray("apps")
                    val apps = buildList(appsArr.length()) {
                        for (j in 0 until appsArr.length()) {
                            val a = appsArr.getJSONObject(j)
                            add(
                                AppUsageItem(
                                    packageName = a.getString("pkg"),
                                    appName = a.getString("name"),
                                    icon = null,
                                    foregroundTimeMs = a.getLong("fg"),
                                    backgroundServiceTimeMs = a.getLong("bg"),
                                    wakeupCount = a.getInt("wk"),
                                    networkRxBytes = a.getLong("rx"),
                                    networkTxBytes = a.getLong("tx"),
                                    usageSharePercent = a.getDouble("sh").toFloat(),
                                    estimatedDrainMah = a.getDouble("mah").toFloat(),
                                    estimatedDrainPercent = a.getDouble("pct").toFloat(),
                                    lastTimeUsedMs = a.getLong("last")
                                )
                            )
                        }
                    }
                    put(
                        dateKey,
                        AppUsageSummary(
                            dateKey = dateKey,
                            dayLabel = obj.optString("dl", dateKey),
                            fullDateLabel = obj.optString("fdl", dateKey),
                            totalScreenOnTimeMs = obj.getLong("sot"),
                            totalWakeups = obj.getInt("tw"),
                            totalNetworkBytes = obj.getLong("tn"),
                            totalEstimatedDrainMah = obj.getDouble("tmah").toFloat(),
                            totalEstimatedDrainPercent = obj.optDouble("tpct", 0.0).toFloat(),
                            apps = apps
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val PREFS_NAME = "battery_panda_prefs"
        private const val KEY_SAMPLES = "battery_samples"
        private const val KEY_SESSION_CAPACITIES = "session_capacities"
        private const val KEY_LAST_HEALTH_SESSION_START_TS = "last_health_session_start_ts"
        private const val KEY_CUMULATIVE_DISCHARGED_PCT = "cumulative_discharged_pct"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_COLOR_PROFILE = "nothing_color_profile"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_MONITORING_ENABLED = "monitoring_enabled"
        private const val KEY_SAMPLING_INTERVAL = "sampling_interval"
        private const val KEY_START_ON_BOOT = "start_on_boot"
        private const val KEY_TEMP_UNIT = "temp_unit"
        private const val KEY_DESIGN_CAPACITY_OVERRIDE = "design_capacity_override"
        private const val KEY_HIGH_TEMP_ALERT = "high_temp_alert"
        private const val KEY_HIGH_TEMP_THRESHOLD = "high_temp_threshold"
        private const val KEY_CHARGE_ALARM_ENABLED = "charge_alarm_enabled"
        private const val KEY_CHARGE_ALARM_PERCENT = "charge_alarm_percent"
        private const val KEY_DUAL_CELL_BATTERY = "dual_cell_battery"
        private const val KEY_DAILY_USAGE_CACHE = "daily_usage_cache_7d"
        private const val MAX_SAMPLES = 2500
        private const val DISK_FLUSH_INTERVAL_MS = 300_000L

        @Volatile
        private var instance: BatteryHistoryStore? = null

        fun getInstance(context: Context): BatteryHistoryStore {
            return instance ?: synchronized(this) {
                instance ?: BatteryHistoryStore(context.applicationContext).also { instance = it }
            }
        }
    }
}
