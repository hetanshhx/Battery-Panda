package com.phoneconnect.batterymonitor.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

class BatteryHistoryStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _samples = MutableStateFlow(loadSamples())
    val samples: StateFlow<List<BatterySample>> = _samples.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _sessionCapacities = MutableStateFlow(loadSessionCapacities())
    val sessionCapacities: StateFlow<List<Int>> = _sessionCapacities.asStateFlow()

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
        saveSamples(trimmed)
        _samples.value = trimmed

        // AccuBattery-style session calculation: when a contiguous charging/discharging segment
        // spans >= 10% level change with valid chargeCounterMah, record a session capacity estimate.
        evaluateLatestSession(trimmed)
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
            if (sessions.lastOrNull() != estimatedFullMah) {
                sessions.add(estimatedFullMah)
                val trimmed = sessions.takeLast(20)
                saveSessionCapacities(trimmed)
                _sessionCapacities.value = trimmed
            }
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
        prefs.edit()
            .remove(KEY_SAMPLES)
            .remove(KEY_SESSION_CAPACITIES)
            .apply()
        _samples.value = emptyList()
        _sessionCapacities.value = emptyList()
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
            highTempThresholdCelsius = prefs.getFloat(KEY_HIGH_TEMP_THRESHOLD, 43f)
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
        val raw = prefs.getString(KEY_SAMPLES, null) ?: return emptyList()
        return runCatching {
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
    }

    private fun saveSamples(samples: List<BatterySample>) {
        val array = JSONArray()
        for (sample in samples) {
            val obj = JSONObject().apply {
                put("t", sample.timestampMillis)
                put("l", sample.level)
                put("temp", sample.temperatureCelsius.toDouble())
                put("v", sample.voltageVolts.toDouble())
                put("ma", sample.currentMa)
                put("c", sample.isCharging)
                sample.chargeCounterMah?.let { put("cc", it) }
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_SAMPLES, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "battery_panda_prefs"
        private const val KEY_SAMPLES = "battery_samples"
        private const val KEY_SESSION_CAPACITIES = "session_capacities"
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
        private const val MAX_SAMPLES = 720
    }
}
