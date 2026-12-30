package com.phoneconnect.batterymonitor.data

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import java.util.Calendar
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
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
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
            // Blend smoothed CURRENT_AVERAGE with CURRENT_NOW when directionally consistent,
            // falling back immediately to CURRENT_NOW on plug/unplug transitions.
            val parsedMa = when {
                avgMa != 0 && nowMa != 0 && (avgMa > 0) == (nowMa > 0) ->
                    (avgMa * 0.7f + nowMa * 0.3f).roundToInt()
                avgMa != 0 && ((avgMa > 0) == isCharging || nowMa == 0) -> avgMa
                else -> nowMa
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
     *   falling back to the current contiguous charge session (ccMah-aware) + live current with >80% CV taper.
     * - Discharging: Blends the current contiguous discharge session (ccMah-aware) with a
     *   72-hour circadian (24h time-of-day) + screen-on/off usage pattern.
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
        val safeCapacity = capacityMah.coerceAtLeast(1000).toFloat()
        val instantRate = if (abs(liveCurrentMa) >= 20) {
            ((abs(liveCurrentMa).toFloat() / safeCapacity) * 100f)
                .takeIf { it >= 0.2f }
        } else {
            null
        }

        if (isCharging) {
            val currentSession = allSamples.takeLastWhile { it.isCharging }
            val sessionRate = computeSessionRatePercentPerHour(
                session = currentSession,
                isCharging = true,
                capacityMah = safeCapacity,
                minHours = 0.05f,
                validRange = 1f..250f
            )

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

        // Discharging: combine current contiguous session (ccMah-aware) + 72h circadian & screenOn pattern
        val currentSession = allSamples.takeLastWhile { !it.isCharging }
        val sessionRate = computeSessionRatePercentPerHour(
            session = currentSession,
            isCharging = false,
            capacityMah = safeCapacity,
            minHours = 0.08f,
            validRange = 0.2f..80f
        )

        val circadianEtaHours = estimateCircadianDischargeEtaHours(
            samples = allSamples,
            sinceMillis = now - 72L * 3_600_000L,
            nowMillis = now,
            remainingLevelPct = level.coerceAtLeast(0).toFloat(),
            capacityMah = safeCapacity,
            sessionRate = sessionRate,
            isScreenOnNow = powerManager.isInteractive
        )
        if (circadianEtaHours != null && circadianEtaHours > 0f) {
            val effectiveRate = if (level > 0) (level / circadianEtaHours) else (sessionRate ?: instantRate)
            return effectiveRate to formatEtaMinutes((circadianEtaHours * 60f).roundToInt())
        }

        val fallbackRate = when {
            sessionRate != null && instantRate != null -> (sessionRate * 0.65f + instantRate * 0.35f)
            sessionRate != null -> sessionRate
            else -> instantRate
        } ?: return null to null

        val etaHours = level.coerceAtLeast(0) / fallbackRate
        return fallbackRate to formatEtaMinutes((etaHours * 60f).roundToInt())
    }

    private fun computeSessionRatePercentPerHour(
        session: List<BatterySample>,
        isCharging: Boolean,
        capacityMah: Float,
        minHours: Float,
        validRange: ClosedFloatingPointRange<Float>
    ): Float? {
        if (session.size < 3) return null
        val first = session.first()
        val last = session.last()
        val elapsedHours = (last.timestampMillis - first.timestampMillis) / 3_600_000f
        if (elapsedHours < minHours) return null

        val firstCc = first.chargeCounterMah
        val lastCc = last.chargeCounterMah
        if (firstCc != null && lastCc != null && firstCc > 0 && lastCc > 0) {
            val deltaMah = if (isCharging) (lastCc - firstCc) else (firstCc - lastCc)
            if (deltaMah >= 10) {
                val observed = ((deltaMah / capacityMah) * 100f) / elapsedHours
                if (observed in validRange) return observed
            }
        }

        val deltaLevel = if (isCharging) (last.level - first.level) else (first.level - last.level)
        if (deltaLevel <= 0) return null
        val observed = deltaLevel / elapsedHours
        return observed.takeIf { it in validRange }
    }

    private fun estimateCircadianDischargeEtaHours(
        samples: List<BatterySample>,
        sinceMillis: Long,
        nowMillis: Long,
        remainingLevelPct: Float,
        capacityMah: Float,
        sessionRate: Float?,
        isScreenOnNow: Boolean
    ): Float? {
        if (samples.size < 6 || remainingLevelPct <= 0f) return null

        val hourlyPct = FloatArray(24)
        val hourlyHours = FloatArray(24)
        var totalPct = 0f
        var totalHours = 0f
        var activePct = 0f
        var activeHours = 0f
        var standbyPct = 0f
        var standbyHours = 0f
        val cal = Calendar.getInstance()

        for (i in 1 until samples.size) {
            val prev = samples[i - 1]
            val curr = samples[i]
            if (curr.timestampMillis < sinceMillis) continue
            if (prev.isCharging || curr.isCharging) continue
            val dtMs = curr.timestampMillis - prev.timestampMillis
            if (dtMs <= 0L || dtMs > 7_200_000L) continue
            val hours = dtMs / 3_600_000f

            val prevCc = prev.chargeCounterMah
            val currCc = curr.chargeCounterMah
            val dropPct = if (prevCc != null && currCc != null && prevCc > 0 && currCc > 0) {
                ((prevCc - currCc).coerceAtLeast(0) / capacityMah) * 100f
            } else {
                (prev.level - curr.level).coerceAtLeast(0).toFloat()
            }

            cal.timeInMillis = curr.timestampMillis
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            hourlyPct[hour] += dropPct
            hourlyHours[hour] += hours
            totalPct += dropPct
            totalHours += hours

            when (curr.screenOn) {
                true -> {
                    activePct += dropPct
                    activeHours += hours
                }
                false -> {
                    standbyPct += dropPct
                    standbyHours += hours
                }
                null -> Unit
            }
        }

        if (totalHours < 0.5f || totalPct < 1.5f) return null
        val globalRate = (totalPct / totalHours).coerceIn(0.3f, 60f)
        val activeRate = if (activeHours >= 0.3f && activePct > 0.5f) (activePct / activeHours).coerceIn(0.3f, 60f) else null
        val standbyRate = if (standbyHours >= 0.3f && standbyPct > 0.2f) (standbyPct / standbyHours).coerceIn(0.2f, 30f) else null

        cal.timeInMillis = nowMillis
        val startHour = cal.get(Calendar.HOUR_OF_DAY)
        var remaining = remainingLevelPct
        var elapsedHours = 0f

        for (step in 0 until 72) {
            val bucket = (startHour + step) % 24
            var bucketRate = if (hourlyHours[bucket] >= 0.3f) {
                (hourlyPct[bucket] / hourlyHours[bucket]).coerceIn(0.3f, 60f)
            } else {
                globalRate
            }

            if (step == 0) {
                val stateRate = if (isScreenOnNow) activeRate else standbyRate
                if (stateRate != null) {
                    bucketRate = bucketRate * 0.7f + stateRate * 0.3f
                }
            }

            val effRate = if (sessionRate != null) {
                val sessionWeight = if (step < 2) 0.55f else 0.25f
                sessionRate * sessionWeight + bucketRate * (1f - sessionWeight)
            } else {
                bucketRate
            }.coerceAtLeast(0.3f)

            if (remaining <= effRate) {
                elapsedHours += remaining / effRate
                return elapsedHours
            }
            remaining -= effRate
            elapsedHours += 1f
        }
        return elapsedHours
    }

    private fun formatEtaMinutes(rawMinutes: Int): String {
        val totalMinutes = rawMinutes.coerceIn(1, 99 * 60)
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }
}
