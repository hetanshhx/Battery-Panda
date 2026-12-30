package com.phoneconnect.batterymonitor.data

import android.graphics.drawable.Drawable
import com.phoneconnect.batterymonitor.R

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class NothingColorProfile(
    val label: String,
    val darkAccentHex: Long,
    val lightAccentHex: Long,
    val aliasName: String
) {
    NOTHING_RED("Crimson Red", 0xFFD71921, 0xFFC81E28, "com.phoneconnect.batterymonitor.MainActivityNothingRed"),
    GLYPH_MONO("Frost White", 0xFFFFFFFF, 0xFF141418, "com.phoneconnect.batterymonitor.MainActivityGlyphMono"),
    PHOSPHOR_AMBER("Tangerine", 0xFFFF6D00, 0xFFE65100, "com.phoneconnect.batterymonitor.MainActivityPhosphorAmber"),
    SOLAR_YELLOW("Solar Gold", 0xFFFFD600, 0xFFC79A00, "com.phoneconnect.batterymonitor.MainActivitySolarYellow"),
    COBALT_BLUE("Deep Cobalt", 0xFF1E40AF, 0xFF1E3A8A, "com.phoneconnect.batterymonitor.MainActivityCobaltBlue"),
    CYBER_CYAN("Sky Pulse", 0xFF38BDF8, 0xFF0284C7, "com.phoneconnect.batterymonitor.MainActivityCyberCyan"),
    ELECTRIC_VIOLET("Neon Grape", 0xFFA855F7, 0xFF7E22CE, "com.phoneconnect.batterymonitor.MainActivityElectricViolet"),
    CORAL_PINK("Bubblegum", 0xFFEC4899, 0xFFDB2777, "com.phoneconnect.batterymonitor.MainActivityCoralPink"),
    MATRIX_GREEN("Mint Lime", 0xFF4ADE80, 0xFF16A34A, "com.phoneconnect.batterymonitor.MainActivityMatrixGreen"),
    TITANIUM_SLATE("Forest Pine", 0xFF15803D, 0xFF166534, "com.phoneconnect.batterymonitor.MainActivityTitaniumSlate"),
    MINT_PULSE("Ocean Teal", 0xFF14B8A6, 0xFF0F766E, "com.phoneconnect.batterymonitor.MainActivityMintPulse"),
    CRIMSON_ROSE("Sunset Coral", 0xFFFF6B57, 0xFFE04836, "com.phoneconnect.batterymonitor.MainActivityCrimsonRose");

    fun foregroundDrawableRes(): Int = when (this) {
        NOTHING_RED -> R.drawable.ic_launcher_foreground_nothing_red
        GLYPH_MONO -> R.drawable.ic_launcher_foreground_glyph_mono
        PHOSPHOR_AMBER -> R.drawable.ic_launcher_foreground_phosphor_amber
        MATRIX_GREEN -> R.drawable.ic_launcher_foreground_matrix_green
        COBALT_BLUE -> R.drawable.ic_launcher_foreground_cobalt_blue
        ELECTRIC_VIOLET -> R.drawable.ic_launcher_foreground_electric_violet
        CYBER_CYAN -> R.drawable.ic_launcher_foreground_cyber_cyan
        CORAL_PINK -> R.drawable.ic_launcher_foreground_coral_pink
        SOLAR_YELLOW -> R.drawable.ic_launcher_foreground_solar_yellow
        MINT_PULSE -> R.drawable.ic_launcher_foreground_mint_pulse
        CRIMSON_ROSE -> R.drawable.ic_launcher_foreground_crimson_rose
        TITANIUM_SLATE -> R.drawable.ic_launcher_foreground_titanium_slate
    }

    fun mipmapRes(): Int = when (this) {
        NOTHING_RED -> R.mipmap.ic_launcher_nothing_red
        GLYPH_MONO -> R.mipmap.ic_launcher_glyph_mono
        PHOSPHOR_AMBER -> R.mipmap.ic_launcher_phosphor_amber
        MATRIX_GREEN -> R.mipmap.ic_launcher_matrix_green
        COBALT_BLUE -> R.mipmap.ic_launcher_cobalt_blue
        ELECTRIC_VIOLET -> R.mipmap.ic_launcher_electric_violet
        CYBER_CYAN -> R.mipmap.ic_launcher_cyber_cyan
        CORAL_PINK -> R.mipmap.ic_launcher_coral_pink
        SOLAR_YELLOW -> R.mipmap.ic_launcher_solar_yellow
        MINT_PULSE -> R.mipmap.ic_launcher_mint_pulse
        CRIMSON_ROSE -> R.mipmap.ic_launcher_crimson_rose
        TITANIUM_SLATE -> R.mipmap.ic_launcher_titanium_slate
    }
}

enum class TemperatureUnit(val label: String, val symbol: String) {
    CELSIUS("Celsius (°C)", "°C"),
    FAHRENHEIT("Fahrenheit (°F)", "°F")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val colorProfile: NothingColorProfile = NothingColorProfile.NOTHING_RED,
    val hasCompletedOnboarding: Boolean = false,
    val monitoringEnabled: Boolean = false,
    val samplingIntervalSec: Int = 60,
    val startOnBoot: Boolean = true,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val designCapacityOverrideMah: Int = 0, // 0 = AUTO, >0 = CUSTOM
    val highTempAlertEnabled: Boolean = true,
    val highTempThresholdCelsius: Float = 42f,
    val chargeAlarmEnabled: Boolean = true,
    val chargeAlarmPercent: Int = 90,
    val dualCellBattery: Boolean = false
)

data class BatterySnapshot(
    val level: Int = 0,
    val isCharging: Boolean = false,
    val statusLabel: String = "UNKNOWN",
    val plugTypeLabel: String = "BATTERY",
    val healthLabel: String = "GOOD",
    val isHealthy: Boolean = true,
    val healthPercent: Int? = null, // null = CALCULATING...
    val designCapacityMah: Int = 4500,
    val estimatedFullCapacityMah: Int? = null, // null = CALCULATING...
    val sessionCount: Int = 0,
    val temperatureCelsius: Float = 0f,
    val voltageVolts: Float = 0f,
    val technology: String = "Li-ion",
    val currentMa: Int? = null,
    val powerWatts: Float? = null,
    val chargeCounterMah: Int? = null,
    val cycleCount: Int? = null,
    val trackedCycles: Float = 0f,
    val drainRatePercentPerHour: Float? = null,
    val estimatedTimeRemaining: String? = null,
    val liveMonitoringActive: Boolean = false,
    val dataSourceLabel: String = "TELEMETRY // STANDBY",
    val timestampMillis: Long = System.currentTimeMillis()
)

data class BatterySample(
    val timestampMillis: Long,
    val level: Int,
    val temperatureCelsius: Float,
    val voltageVolts: Float,
    val currentMa: Int,
    val isCharging: Boolean,
    val chargeCounterMah: Int? = null,
    val screenOn: Boolean? = null
)

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val foregroundTimeMs: Long,
    val backgroundServiceTimeMs: Long,
    val wakeupCount: Int,
    val networkRxBytes: Long,
    val networkTxBytes: Long,
    val usageSharePercent: Float,
    val estimatedDrainMah: Float,
    val estimatedDrainPercent: Float,
    val lastTimeUsedMs: Long
) {
    val totalNetworkBytes: Long get() = networkRxBytes + networkTxBytes
}

data class AppUsageSummary(
    val dateKey: String = "",
    val dayLabel: String = "Today",
    val fullDateLabel: String = "",
    val totalScreenOnTimeMs: Long = 0L,
    val totalWakeups: Int = 0,
    val totalNetworkBytes: Long = 0L,
    val totalEstimatedDrainMah: Float = 0f,
    val totalEstimatedDrainPercent: Float = 0f,
    val apps: List<AppUsageItem> = emptyList()
)
