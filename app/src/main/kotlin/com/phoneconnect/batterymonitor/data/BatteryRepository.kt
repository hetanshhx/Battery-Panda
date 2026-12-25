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
                delay(10_000L)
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
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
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

        val isDualCell = historyStore.settings.value.dualCellBattery
        val dualCellMultiplier = if (isDualCell) 2 else 1
        val chargeCounterRaw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val chargeCounterMah = if (chargeCounterRaw != Int.MIN_VALUE && chargeCounterRaw > 0) {
            val baseMah = if (chargeCounterRaw > 50_000) chargeCounterRaw / 1000 else chargeCounterRaw
            baseMah * dualCellMultiplier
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
        val designMah = when {
            overrideMah > 500 -> overrideMah
            isDualCell && detectedDesignCapacityMah < 3200 -> detectedDesignCapacityMah * 2
            else -> detectedDesignCapacityMah
        }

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
            val avgRaw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            val nowRaw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            fun toMa(raw: Int): Int {
                if (raw == Int.MIN_VALUE || raw == 0) return 0
                val baseMa = if (abs(raw) > 10_000) raw / 1000 else raw
                return baseMa * dualCellMultiplier
            }
            val avgMa = toMa(avgRaw)
            val nowMa = toMa(nowRaw)
            // Prefer smoothed CURRENT_AVERAGE when non-zero and directionally consistent with CURRENT_NOW.
            val parsedMa = if (avgMa != 0 && (nowMa == 0 || (avgMa > 0) == (nowMa > 0))) {
                avgMa
            } else {
                nowMa
            }
            liveCurrentMa = parsedMa
            livePowerWatts = abs(parsedMa / 1000f) * voltageVolts
            val (rate, etaStr) = estimateDrainAndEta(
                level = level,
                isCharging = isCharging,
                status = status,
                liveCurrentMa = parsedMa,
                capacityMah = estimatedFullMah ?: designMah
            )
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

        return BatterySnapshot(
            level = level,
            isCharging = isCharging,
            statusLabel = statusLabel,
            plugTypeLabel = plugTypeLabel,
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
            trackedCycles = historyStore.trackedCycles,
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
     * Estimates charging/discharging rate and ETA using:
     * - Charging: Android fuel-gauge computeChargeTimeRemaining() (API 28+) when available,
     *   falling back to the current contiguous charge session + live current with >80% CV taper.
     * - Discharging: Blends the current contiguous discharge session with the user's recent
     *   72-hour discharge usage pattern and live current.
     */
    private fun estimateDrainAndEta(
        level: Int,
        isCharging: Boolean,
        status: Int,
        liveCurrentMa: Int,
        capacityMah: Int
    ): Pair<Float?, String?> {
        if (status == BatteryManager.BATTERY_STATUS_FULL || (isCharging && level >= 100)) {
            return 0f to "Full"
        }

        val allSamples = historyStore.samples.value
        val now = System.currentTimeMillis()
        val instantRate = if (abs(liveCurrentMa) >= 20) {
            ((abs(liveCurrentMa).toFloat() / capacityMah.coerceAtLeast(1000)) * 100f)
                .takeIf { it >= 0.2f }
        } else {
            null
        }

        if (isCharging) {
            // Contiguous current charging session rate
            val currentSession = allSamples.takeLastWhile { it.isCharging }
            var sessionRate: Float? = null
            if (currentSession.size >= 3) {
                val first = currentSession.first()
                val last = currentSession.last()
                val elapsedHours = (last.timestampMillis - first.timestampMillis) / 3_600_000f
                val deltaLevel = last.level - first.level
                if (elapsedHours >= 0.05f && deltaLevel > 0) {
                    val observed = deltaLevel / elapsedHours
                    if (observed in 1f..250f) sessionRate = observed
                }
            }

            // Prefer Android's fuel-gauge CC/CV-aware estimate on API 28+ when available
            val osChargeMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { batteryManager.computeChargeTimeRemaining() }.getOrDefault(-1L)
            } else {
                -1L
            }
            if (osChargeMs in 60_000L..86_400_000L) {
                val osHours = osChargeMs / 3_600_000f
                val remainingPct = (100 - level).coerceAtLeast(1)
                val resolvedRate = sessionRate ?: instantRate ?: (remainingPct / osHours)
                return resolvedRate to formatEtaMinutes((osChargeMs / 60_000.0).roundToInt())
            }

            val resolvedRate = when {
                sessionRate != null && instantRate != null -> (sessionRate * 0.65f + instantRate * 0.35f)
                sessionRate != null -> sessionRate
                else -> instantRate
            } ?: return null to null

            // Model lithium-ion CV taper above 80% (charging slows ~2.2x in the 80-100% stage)
            val fastPct = (80 - level).coerceAtLeast(0).toFloat()
            val taperPct = (100 - maxOf(level, 80)).coerceAtLeast(0).toFloat()
            val etaHours = (fastPct / resolvedRate) + ((taperPct * 2.2f) / resolvedRate)
            return resolvedRate to formatEtaMinutes((etaHours * 60f).roundToInt())
        }

        // Discharging: combine current contiguous session + 72h historical usage pattern + live current
        val currentSession = allSamples.takeLastWhile { !it.isCharging }
        var sessionRate: Float? = null
        if (currentSession.size >= 3) {
            val first = currentSession.first()
            val last = currentSession.last()
            val elapsedHours = (last.timestampMillis - first.timestampMillis) / 3_600_000f
            val deltaLevel = first.level - last.level
            if (elapsedHours >= 0.08f && deltaLevel > 0) {
                val observed = deltaLevel / elapsedHours
                if (observed in 0.2f..80f) sessionRate = observed
            }
        }

        val patternRate = computeHistoricalDischargeRate(allSamples, now - 72L * 3_600_000L)

        val resolvedRate = when {
            sessionRate != null && patternRate != null -> (sessionRate * 0.55f + patternRate * 0.45f)
            patternRate != null && instantRate != null -> (patternRate * 0.65f + instantRate * 0.35f)
            sessionRate != null -> sessionRate
            patternRate != null -> patternRate
            else -> instantRate
        } ?: return null to null

        val etaHours = level.coerceAtLeast(0) / resolvedRate
        return resolvedRate to formatEtaMinutes((etaHours * 60f).roundToInt())
    }

    private fun computeHistoricalDischargeRate(
        samples: List<BatterySample>,
        sinceMillis: Long
    ): Float? {
        if (samples.size < 6) return null
        var totalDrop = 0f
        var totalHours = 0f
        for (i in 1 until samples.size) {
            val prev = samples[i - 1]
            val curr = samples[i]
            if (curr.timestampMillis < sinceMillis) continue
            if (prev.isCharging || curr.isCharging) continue
            val dtMs = curr.timestampMillis - prev.timestampMillis
            // Ignore huge gaps (> 2h) where monitoring was paused/stopped
            if (dtMs <= 0L || dtMs > 7_200_000L) continue
            val drop = (prev.level - curr.level).coerceAtLeast(0)
            totalDrop += drop
            totalHours += dtMs / 3_600_000f
        }
        if (totalHours < 0.5f || totalDrop < 3f) return null
        val rate = totalDrop / totalHours
        return rate.takeIf { it in 0.3f..60f }
    }

    private fun formatEtaMinutes(rawMinutes: Int): String {
        val totalMinutes = rawMinutes.coerceIn(1, 99 * 60)
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }
}
