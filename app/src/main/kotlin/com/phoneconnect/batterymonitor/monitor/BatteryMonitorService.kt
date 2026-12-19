package com.phoneconnect.batterymonitor.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.phoneconnect.batterymonitor.MainActivity
import com.phoneconnect.batterymonitor.R
import com.phoneconnect.batterymonitor.data.BatteryHistoryStore
import com.phoneconnect.batterymonitor.data.BatteryRepository
import com.phoneconnect.batterymonitor.data.BatterySample
import com.phoneconnect.batterymonitor.data.BatterySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class BatteryMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var historyStore: BatteryHistoryStore
    private lateinit var batteryRepository: BatteryRepository
    private var monitorJob: Job? = null
    private var receiverRegistered = false
    private var lastUpdateMillis = 0L
    private var lastNotifiedLevel = -1
    private var lastNotifiedCharging: Boolean? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val now = System.currentTimeMillis()
            val minIntervalMs = historyStore.settings.value.samplingIntervalSec.coerceAtLeast(15) * 1000L
            val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val status = intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                status == android.os.BatteryManager.BATTERY_STATUS_FULL

            if (level != lastNotifiedLevel ||
                isCharging != lastNotifiedCharging ||
                now - lastUpdateMillis >= minIntervalMs
            ) {
                recordAndUpdateNotification(intent)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        historyStore = BatteryHistoryStore(applicationContext)
        batteryRepository = BatteryRepository(applicationContext, historyStore)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            historyStore.setMonitoringEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }

        historyStore.setMonitoringEnabled(true)
        val initialSnapshot = batteryRepository.readSnapshot()
        val notification = buildNotification(initialSnapshot)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!receiverRegistered) {
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            receiverRegistered = true
        }

        if (monitorJob?.isActive != true) {
            monitorJob = serviceScope.launch {
                while (isActive) {
                    recordAndUpdateNotification(null)
                    val intervalMs = historyStore.settings.value.samplingIntervalSec.coerceAtLeast(15) * 1000L
                    delay(intervalMs)
                }
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(batteryReceiver) }
            receiverRegistered = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun recordAndUpdateNotification(intent: Intent?) {
        val snapshot = batteryRepository.readSnapshot(intent, monitoringEnabled = true)
        lastUpdateMillis = snapshot.timestampMillis
        lastNotifiedLevel = snapshot.level
        lastNotifiedCharging = snapshot.isCharging
        historyStore.addSample(
            BatterySample(
                timestampMillis = snapshot.timestampMillis,
                level = snapshot.level,
                temperatureCelsius = snapshot.temperatureCelsius,
                voltageVolts = snapshot.voltageVolts,
                currentMa = snapshot.currentMa ?: 0,
                isCharging = snapshot.isCharging,
                chargeCounterMah = snapshot.chargeCounterMah
            )
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(snapshot))
    }

    private fun buildNotification(snapshot: BatterySnapshot): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BatteryMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeProfile = historyStore.settings.value.colorProfile
        val tempText = String.format(Locale.US, "%.1f°C", snapshot.temperatureCelsius)
        val currentText = if (snapshot.currentMa != null && snapshot.currentMa != 0) "${snapshot.currentMa} mA" else "-- mA"
        val healthText = snapshot.healthPercent?.let { "$it% (${snapshot.healthLabel})" } ?: "Pending"
        val plugOrProtocol = snapshot.chargingProtocol ?: snapshot.plugTypeLabel
        val title = "${snapshot.level}% • ${snapshot.statusLabel} ($plugOrProtocol)"
        val content = "Health: $healthText • $tempText • $currentText"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(activeProfile.foregroundDrawableRes())
            .setColor(activeProfile.darkAccentHex.toInt())
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Stop", stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Battery Background Monitor",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows live battery level, temperature, and current while monitoring"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "battery_monitor_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.phoneconnect.batterymonitor.action.STOP_MONITOR"
        private const val SAMPLE_INTERVAL_MS = 60_000L

        fun start(context: Context) {
            val intent = Intent(context, BatteryMonitorService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BatteryMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
