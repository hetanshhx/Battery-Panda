package com.phoneconnect.batterymonitor.ui.main

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.phoneconnect.batterymonitor.data.AppSettings
import com.phoneconnect.batterymonitor.data.AppUsageRepository
import com.phoneconnect.batterymonitor.data.AppUsageSummary
import com.phoneconnect.batterymonitor.data.BatteryHistoryStore
import com.phoneconnect.batterymonitor.data.BatteryRepository
import com.phoneconnect.batterymonitor.data.BatterySample
import com.phoneconnect.batterymonitor.data.BatterySnapshot
import com.phoneconnect.batterymonitor.data.NothingColorProfile
import com.phoneconnect.batterymonitor.data.TemperatureUnit
import com.phoneconnect.batterymonitor.data.ThemeMode
import com.phoneconnect.batterymonitor.monitor.BatteryMonitorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BatteryUiState(
    val snapshot: BatterySnapshot = BatterySnapshot(),
    val samples: List<BatterySample> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val hasUsageAccess: Boolean = false,
    val usageSummary: AppUsageSummary = AppUsageSummary(),
    val isLoadingUsage: Boolean = false
)

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {

    val historyStore = BatteryHistoryStore(application)
    private val batteryRepository = BatteryRepository(application, historyStore)
    private val appUsageRepository = AppUsageRepository(application)

    private val hasUsageAccess = MutableStateFlow(appUsageRepository.hasUsageAccessPermission())
    private val usageSummary = MutableStateFlow(AppUsageSummary())
    private val isLoadingUsage = MutableStateFlow(false)
    private var lastUsageRefreshMillis = 0L

    val uiState: StateFlow<BatteryUiState> = combine(
        batteryRepository.observeBatterySnapshot(),
        historyStore.samples,
        historyStore.settings,
        hasUsageAccess,
        usageSummary,
        isLoadingUsage
    ) { values ->
        val snapshot = values[0] as BatterySnapshot
        @Suppress("UNCHECKED_CAST")
        val samples = values[1] as List<BatterySample>
        val settings = values[2] as AppSettings
        val usageAccess = values[3] as Boolean
        val summary = values[4] as AppUsageSummary
        val loading = values[5] as Boolean

        BatteryUiState(
            snapshot = snapshot,
            samples = samples,
            settings = settings,
            hasUsageAccess = usageAccess,
            usageSummary = summary,
            isLoadingUsage = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BatteryUiState(
            snapshot = batteryRepository.readSnapshot(),
            samples = historyStore.samples.value,
            settings = historyStore.settings.value,
            hasUsageAccess = appUsageRepository.hasUsageAccessPermission()
        )
    )

    init {
        if (historyStore.settings.value.monitoringEnabled) {
            val initial = batteryRepository.readSnapshot(monitoringEnabled = true)
            historyStore.addSample(
                BatterySample(
                    timestampMillis = initial.timestampMillis,
                    level = initial.level,
                    temperatureCelsius = initial.temperatureCelsius,
                    voltageVolts = initial.voltageVolts,
                    currentMa = initial.currentMa ?: 0,
                    isCharging = initial.isCharging,
                    chargeCounterMah = initial.chargeCounterMah
                )
            )
        }
        refreshUsageStats()
    }

    fun completeOnboarding(enableMonitoring: Boolean) {
        historyStore.completeOnboarding(enableMonitoring)
        val app = getApplication<Application>()
        if (enableMonitoring) {
            BatteryMonitorService.start(app)
        } else {
            BatteryMonitorService.stop(app)
        }
    }

    fun setThemeMode(mode: ThemeMode) = historyStore.setThemeMode(mode)

    fun setColorProfile(profile: NothingColorProfile) {
        historyStore.updateSettings { it.copy(colorProfile = profile) }
    }

    fun applyLauncherIconAndRestart(profile: NothingColorProfile) {
        val app = getApplication<Application>()
        val pm = app.packageManager
        NothingColorProfile.entries.forEach { entry ->
            val state = if (entry == profile) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                pm.setComponentEnabledSetting(
                    ComponentName(app, entry.aliasName),
                    state,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
        val restartIntent = Intent().apply {
            component = ComponentName(app, profile.aliasName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        runCatching { app.startActivity(restartIntent) }
    }

    fun setSamplingIntervalSec(seconds: Int) {
        historyStore.updateSettings { it.copy(samplingIntervalSec = seconds) }
        if (historyStore.settings.value.monitoringEnabled) {
            val app = getApplication<Application>()
            BatteryMonitorService.stop(app)
            BatteryMonitorService.start(app)
        }
    }

    fun setStartOnBoot(enabled: Boolean) = historyStore.updateSettings {
        it.copy(startOnBoot = enabled)
    }

    fun setTemperatureUnit(unit: TemperatureUnit) = historyStore.updateSettings {
        it.copy(temperatureUnit = unit)
    }

    fun setDesignCapacityOverride(mah: Int) = historyStore.updateSettings {
        it.copy(designCapacityOverrideMah = mah)
    }

    fun setHighTempAlertEnabled(enabled: Boolean) = historyStore.updateSettings {
        it.copy(highTempAlertEnabled = enabled)
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        historyStore.setMonitoringEnabled(enabled)
        if (enabled) {
            BatteryMonitorService.start(app)
        } else {
            BatteryMonitorService.stop(app)
        }
    }

    fun refreshUsageStats(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force &&
            usageSummary.value.apps.isNotEmpty() &&
            now - lastUsageRefreshMillis < 30_000L
        ) {
            return
        }
        viewModelScope.launch {
            val granted = appUsageRepository.hasUsageAccessPermission()
            hasUsageAccess.value = granted
            if (!granted) {
                usageSummary.value = AppUsageSummary()
                return@launch
            }
            isLoadingUsage.value = true
            val snapshot = uiState.value.snapshot
            val capacityMah = (snapshot.estimatedFullCapacityMah ?: snapshot.designCapacityMah).toFloat()
            val drainRatePerHour = snapshot.drainRatePercentPerHour ?: 8.5f
            val hourlyDrainMah = (drainRatePerHour / 100f) * capacityMah

            usageSummary.value = appUsageRepository.loadUsageSummary(
                hoursBack = 24,
                estimatedHourlyDrainMah = hourlyDrainMah.coerceIn(150f, 1200f),
                estimatedBatteryCapacityMah = capacityMah.coerceIn(2000f, 10000f)
            )
            lastUsageRefreshMillis = System.currentTimeMillis()
            isLoadingUsage.value = false
        }
    }

    fun clearHistory() {
        historyStore.clearSamples()
    }
}
