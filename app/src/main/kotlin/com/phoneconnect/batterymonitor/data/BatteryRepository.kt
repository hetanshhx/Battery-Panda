package com.phoneconnect.batterymonitor.data

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class BatteryRepository(
    private val context: Context,
    private val historyStore: BatteryHistoryStore
) {
    private val appContext = context.applicationContext
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val detectedDesignCapacityMah: Int by lazy { detectDesignCapacityMah() }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeBatterySnapshot(): Flow<BatterySnapshot> {
        return historyStore.settings.flatMapLatest { settings ->
            if (!settings.monitoringEnabled) {
                flowOf(readSnapshot(intent = null, monitoringEnabled = false))
            } else {
                observeLiveStream()
            }
        }
    }

    private fun observeLiveStream(): Flow<BatterySnapshot> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(readSnapshot(intent, monitoringEnabled = true))
            }
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val initialIntent = appContext.registerReceiver(receiver, filter)
        trySend(readSnapshot(initialIntent, monitoringEnabled = true))

        val ticker = launch {
            while (isActive) {
                delay(5_000L)
                val sticky = appContext.registerReceiver(null, filter)
                trySend(readSnapshot(sticky, monitoringEnabled = true))
            }
        }

        awaitClose {
            ticker.cancel()
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    fun readSnapshot(
        intent: Intent? = null,
        monitoringEnabled: Boolean = historyStore.settings.value.monitoringEnabled
    ): BatterySnapshot {
        val batteryIntent = intent ?: appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        val levelRaw = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scaleRaw = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val level = if (levelRaw >= 0 && scaleRaw > 0) {
            ((levelRaw * 100f) / scaleRaw).roundToInt().coerceIn(0, 100)
        } else {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        }

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "CHARGING"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "DISCHARGING"
            BatteryManager.BATTERY_STATUS_FULL -> "FULL"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "IDLE"
            else -> "UNKNOWN"
        }

        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val plugTypeLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC FAST"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "WIRELESS"
            BatteryManager.BATTERY_PLUGGED_DOCK -> "DOCK"
            else -> "BATTERY"
        }

        val health = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val (healthLabel, isHealthy) = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "GOOD" to true
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "OVERHEAT" to false
            BatteryManager.BATTERY_HEALTH_DEAD -> "DEAD" to false
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "OVER VOLT" to false
            BatteryManager.BATTERY_HEALTH_COLD -> "COLD" to false
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "FAILURE" to false
            else -> "UNKNOWN" to true
        }

        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempCelsius = tempTenths / 10f

        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val voltageVolts = if (voltageMv > 100) voltageMv / 1000f else voltageMv.toFloat()

        val technology = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.takeIf { it.isNotBlank() } ?: "Li-ion"

        val chargeCounterRaw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val chargeCounterMah = if (chargeCounterRaw != Int.MIN_VALUE && chargeCounterRaw > 0) {
            if (chargeCounterRaw > 50_000) chargeCounterRaw / 1000 else chargeCounterRaw
        } else {
            null
        }

        val cycleCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val rawCycle = batteryIntent?.getIntExtra("android.os.extra.CYCLE_COUNT", -1) ?: -1
            if (rawCycle >= 0) rawCycle else null
        } else {
            null
        }

        val overrideMah = historyStore.settings.value.designCapacityOverrideMah
        val designMah = if (overrideMah > 500) overrideMah else detectedDesignCapacityMah

        // AccuBattery-style: only report health % once >= 1 full >=10% session has been logged
        val estimatedFullMah = historyStore.estimateAccuBatteryCapacityMah()
        val healthPercent = estimatedFullMah?.let { full ->
            ((full * 100f) / designMah.coerceAtLeast(1000)).roundToInt().coerceIn(1, 100)
        }

        val liveCurrentMa: Int?
        val livePowerWatts: Float?
        val drainRate: Float?
        val eta: String?

        if (monitoringEnabled) {
            val currentRaw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            val parsedMa = if (currentRaw != Int.MIN_VALUE) {
                if (abs(currentRaw) > 10_000) currentRaw / 1000 else currentRaw
            } else {
                0
            }
            liveCurrentMa = parsedMa
            livePowerWatts = abs(parsedMa / 1000f) * voltageVolts
            val (rate, etaStr) = estimateDrainAndEta(level, isCharging)
            drainRate = rate
            eta = etaStr
        } else {
            liveCurrentMa = null
            livePowerWatts = null
            drainRate = null
            eta = null
        }

        val sourceLabel = if (monitoringEnabled) {
            "TELEMETRY // LIVE"
        } else {
            "TELEMETRY // STANDBY"
        }

        val chargingProtocol = if (isCharging) {
            detectChargingProtocol(plugged, livePowerWatts, voltageVolts)
        } else {
            null
        }

        return BatterySnapshot(
            level = level,
            isCharging = isCharging,
            statusLabel = statusLabel,
            plugTypeLabel = plugTypeLabel,
            chargingProtocol = chargingProtocol,
            healthLabel = healthLabel,
            isHealthy = isHealthy,
            healthPercent = healthPercent,
            designCapacityMah = designMah,
            estimatedFullCapacityMah = estimatedFullMah,
            sessionCount = historyStore.sessionCapacities.value.size,
            temperatureCelsius = tempCelsius,
            voltageVolts = voltageVolts,
            technology = technology,
            currentMa = liveCurrentMa,
            powerWatts = livePowerWatts,
            chargeCounterMah = chargeCounterMah,
            cycleCount = cycleCount,
            drainRatePercentPerHour = drainRate,
            estimatedTimeRemaining = eta,
            liveMonitoringActive = monitoringEnabled,
            dataSourceLabel = sourceLabel,
            timestampMillis = System.currentTimeMillis()
        )
    }

    @SuppressLint("PrivateApi")
    private fun detectDesignCapacityMah(): Int {
        return runCatching {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val ctor = powerProfileClass.getConstructor(Context::class.java)
            val instance = ctor.newInstance(appContext)
            val method = powerProfileClass.getMethod("getBatteryCapacity")
            val capacity = (method.invoke(instance) as Double).roundToInt()
            if (capacity in 1000..15000) capacity else 4500
        }.getOrDefault(4500)
    }

    /**
     * Requires >= 4 samples spanning >= 3 minutes with >= 1% delta; otherwise returns null (CALCULATING...).
     */
    private fun estimateDrainAndEta(
        level: Int,
        isCharging: Boolean
    ): Pair<Float?, String?> {
        val recent = historyStore.samples.value.filter { it.isCharging == isCharging }.takeLast(30)
        if (recent.size < 4) return null to null

        val first = recent.first()
        val last = recent.last()
        val elapsedHours = (last.timestampMillis - first.timestampMillis) / 3_600_000f
        if (elapsedHours < 0.05f) return null to null

        val deltaLevel = if (isCharging) (last.level - first.level) else (first.level - last.level)
        if (deltaLevel <= 0) return null to null

        val ratePerHour = deltaLevel / elapsedHours
        if (ratePerHour < 0.2f) return null to null

        val etaHours = if (isCharging) (100 - level) / ratePerHour else level / ratePerHour
        val totalMinutes = (etaHours * 60).roundToInt().coerceIn(1, 99 * 60)
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        val etaText = if (h > 0) "${h}h ${m}m" else "${m}m"

        return ratePerHour to etaText
    }

    private fun detectChargingProtocol(
        plugged: Int,
        powerWatts: Float?,
        voltageVolts: Float
    ): String {
        val watts = powerWatts ?: 0f
        return when (plugged) {
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> {
                if (watts >= 10f) "Fast Wireless Qi" else "Wireless Qi"
            }
            BatteryManager.BATTERY_PLUGGED_USB -> {
                if (watts >= 7.5f) "USB Fast" else "USB-C / PC"
            }
            BatteryManager.BATTERY_PLUGGED_AC -> when {
                watts >= 22f || voltageVolts >= 8.5f -> "Super Fast PD / PPS"
                watts >= 12f -> "Fast Charge (PD/QC)"
                watts > 0.5f -> "Standard AC"
                else -> "AC Adapter"
            }
            BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
            else -> "Charging"
        }
    }
}
