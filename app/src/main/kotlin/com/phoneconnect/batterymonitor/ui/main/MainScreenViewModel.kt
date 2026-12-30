package com.phoneconnect.batterymonitor.ui.main

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.phoneconnect.batterymonitor.BuildConfig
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
import com.phoneconnect.batterymonitor.diag.DevDiagnostics
import com.phoneconnect.batterymonitor.monitor.BatteryMonitorService
import kotlinx.coroutines.Job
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
    val dailyUsageSummaries: List<AppUsageSummary> = emptyList(),
    val selectedUsageDayIndex: Int = 0,
    val isLoadingUsage: Boolean = false
)

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {

    val historyStore = BatteryHistoryStore.getInstance(application)
    private val batteryRepository = BatteryRepository(application, historyStore)
    private val appUsageRepository = AppUsageRepository(application)

    private val hasUsageAccess = MutableStateFlow(appUsageRepository.hasUsageAccessPermission())
    private val dailyUsageSummaries = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    private val selectedUsageDayIndex = MutableStateFlow(0)
    private val isLoadingUsage = MutableStateFlow(false)
    private var lastUsageRefreshMillis = 0L
    private var usageRefreshJob: Job? = null

    val uiState: StateFlow<BatteryUiState> = combine(
        batteryRepository.observeBatterySnapshot(),
        historyStore.samples,
        historyStore.settings,
        hasUsageAccess,
        dailyUsageSummaries,
        selectedUsageDayIndex,
        isLoadingUsage
    ) { values ->
        val snapshot = values[0] as BatterySnapshot
        @Suppress("UNCHECKED_CAST")
        val samples = values[1] as List<BatterySample>
        val settings = values[2] as AppSettings
        val usageAccess = values[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val dailyList = values[4] as List<AppUsageSummary>
        val dayIdx = (values[5] as Int).coerceIn(0, (dailyList.size - 1).coerceAtLeast(0))
        val loading = values[6] as Boolean
        val selectedSummary = dailyList.getOrNull(dayIdx) ?: AppUsageSummary()

        BatteryUiState(
            snapshot = snapshot,
            samples = samples,
            settings = settings,
            hasUsageAccess = usageAccess,
            usageSummary = selectedSummary,
            dailyUsageSummaries = dailyList,
            selectedUsageDayIndex = dayIdx,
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
        syncMonitoringStateWithService()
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
                    chargeCounterMah = initial.chargeCounterMah,
                    screenOn = true
                )
            )
        }
        refreshUsageStats()
    }

    fun syncMonitoringStateWithService() {
        val app = getApplication<Application>()
        if (historyStore.settings.value.monitoringEnabled &&
            !BatteryMonitorService.isServiceActive(app)
        ) {
            val started = BatteryMonitorService.start(app)
            if (BuildConfig.DEV_DIAGNOSTICS) {
                DevDiagnostics.logEvent(
                    app,
                    "SERVICE_LIFECYCLE",
                    details = mapOf("event" to if (started) "auto_started_on_launch" else "auto_start_failed")
                )
            }
        }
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
        val restartIntent = Intent(app, com.phoneconnect.batterymonitor.RestartActivity::class.java).apply {
            putExtra(com.phoneconnect.batterymonitor.RestartActivity.EXTRA_TARGET_ALIAS, profile.aliasName)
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

    fun setChargeAlarmEnabled(enabled: Boolean) = historyStore.updateSettings {
        it.copy(chargeAlarmEnabled = enabled)
    }

    fun setChargeAlarmPercent(percent: Int) = historyStore.updateSettings {
        it.copy(chargeAlarmPercent = percent.coerceIn(80, 100))
    }

    fun setDualCellBattery(enabled: Boolean) = historyStore.updateSettings {
        it.copy(dualCellBattery = enabled)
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

    fun selectUsageDay(index: Int) {
        selectedUsageDayIndex.value = index.coerceIn(0, 6)
    }

    fun refreshUsageStats(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force &&
            dailyUsageSummaries.value.isNotEmpty() &&
            now - lastUsageRefreshMillis < 30_000L
        ) {
            return
        }
        if (!force && usageRefreshJob?.isActive == true) {
            return
        }
        if (force) {
            usageRefreshJob?.cancel()
        }
        usageRefreshJob = viewModelScope.launch {
            val granted = appUsageRepository.hasUsageAccessPermission()
            hasUsageAccess.value = granted
            if (!granted) {
                dailyUsageSummaries.value = emptyList()
                return@launch
            }
            isLoadingUsage.value = true
            val snapshot = uiState.value.snapshot
            val capacityMah = (snapshot.estimatedFullCapacityMah ?: snapshot.designCapacityMah).toFloat()
            // Use a stable active-screen drain baseline rather than instantaneous live drain rate
            // so per-app percentages stay consistent across refreshes and app restarts.
            val stableActiveDrainPctPerHour = 8.5f
            val hourlyDrainMah = (stableActiveDrainPctPerHour / 100f) * capacityMah

            dailyUsageSummaries.value = appUsageRepository.loadLast7DaysUsage(
                estimatedHourlyDrainMah = hourlyDrainMah.coerceIn(220f, 650f),
                estimatedBatteryCapacityMah = capacityMah.coerceIn(2000f, 10000f),
                historyStore = historyStore
            )
            lastUsageRefreshMillis = System.currentTimeMillis()
            isLoadingUsage.value = false
        }
    }

    fun clearHistory() {
        historyStore.clearSamples()
    }
}
