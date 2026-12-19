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
    NOTHING_RED("Nothing Red", 0xFFD71921, 0xFFD71921, "com.phoneconnect.batterymonitor.MainActivityNothingRed"),
    GLYPH_MONO("Glyph Mono", 0xFFFFFFFF, 0xFF141418, "com.phoneconnect.batterymonitor.MainActivityGlyphMono"),
    PHOSPHOR_AMBER("Amber", 0xFFFF9F0A, 0xFFD97706, "com.phoneconnect.batterymonitor.MainActivityPhosphorAmber"),
    MATRIX_GREEN("Matrix", 0xFF00D166, 0xFF0F9D58, "com.phoneconnect.batterymonitor.MainActivityMatrixGreen"),
    COBALT_BLUE("Cobalt", 0xFF3B82F6, 0xFF1D4ED8, "com.phoneconnect.batterymonitor.MainActivityCobaltBlue"),
    ELECTRIC_VIOLET("Violet", 0xFF9D4EDD, 0xFF7E22CE, "com.phoneconnect.batterymonitor.MainActivityElectricViolet"),
    CYBER_CYAN("Cyan", 0xFF06B6D4, 0xFF0891B2, "com.phoneconnect.batterymonitor.MainActivityCyberCyan"),
    CORAL_PINK("Coral", 0xFFFF4D6D, 0xFFE11D48, "com.phoneconnect.batterymonitor.MainActivityCoralPink"),
    SOLAR_YELLOW("Solar", 0xFFFACC15, 0xFFCA8A04, "com.phoneconnect.batterymonitor.MainActivitySolarYellow"),
    MINT_PULSE("Mint", 0xFF2DD4BF, 0xFF0D9488, "com.phoneconnect.batterymonitor.MainActivityMintPulse"),
    CRIMSON_ROSE("Crimson", 0xFFF43F5E, 0xFFBE123C, "com.phoneconnect.batterymonitor.MainActivityCrimsonRose"),
    TITANIUM_SLATE("Slate", 0xFF94A3B8, 0xFF475569, "com.phoneconnect.batterymonitor.MainActivityTitaniumSlate");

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
    val highTempThresholdCelsius: Float = 43f
)

data class BatterySnapshot(
    val level: Int = 0,
    val isCharging: Boolean = false,
    val statusLabel: String = "UNKNOWN",
    val plugTypeLabel: String = "BATTERY",
    val chargingProtocol: String? = null,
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
    val chargeCounterMah: Int? = null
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
    val totalScreenOnTimeMs: Long = 0L,
    val totalWakeups: Int = 0,
    val totalNetworkBytes: Long = 0L,
    val totalEstimatedDrainMah: Float = 0f,
    val apps: List<AppUsageItem> = emptyList()
)
