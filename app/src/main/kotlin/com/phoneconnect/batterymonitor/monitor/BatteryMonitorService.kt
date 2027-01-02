package com.phoneconnect.batterymonitor.monitor

import android.app.ActivityManager
import android.app.AlarmManager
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
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.phoneconnect.batterymonitor.BuildConfig
import com.phoneconnect.batterymonitor.MainActivity
import com.phoneconnect.batterymonitor.data.BatteryHistoryStore
import com.phoneconnect.batterymonitor.data.BatteryRepository
import com.phoneconnect.batterymonitor.data.BatterySample
import com.phoneconnect.batterymonitor.data.BatterySnapshot
import com.phoneconnect.batterymonitor.diag.DevDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

class BatteryMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tickMutex = Mutex()
    private lateinit var historyStore: BatteryHistoryStore
    private lateinit var batteryRepository: BatteryRepository
    private var monitorJob: Job? = null
    private var receiverRegistered = false
    private var lastUpdateMillis = 0L
    private var lastNotifiedLevel = -1
    private var lastNotifiedCharging: Boolean? = null
    private var lastNotificationKey = ""
    private var alarmFiredForCurrentCharge = false
    private var lastAlarmTargetPercent = -1
    private var thermalWarningFired = false
    private lateinit var powerManager: PowerManager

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
                serviceScope.launch {
                    tickMutex.withLock {
                        recordAndUpdateNotification(intent)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        historyStore = BatteryHistoryStore.getInstance(applicationContext)
        batteryRepository = BatteryRepository(applicationContext, historyStore)
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            isRunning = false
            historyStore.setMonitoringEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_REPOST_NOTIFICATION) {
            if (!historyStore.settings.value.monitoringEnabled) {
                isRunning = false
                stopSelf()
                return START_NOT_STICKY
            }
            lastNotificationKey = ""
        }

        if (intent?.action == ACTION_REFRESH_INTERVAL) {
            if (!historyStore.settings.value.monitoringEnabled) {
                isRunning = false
                stopSelf()
                return START_NOT_STICKY
            }
            monitorJob?.cancel()
            startPollingLoop()
            return START_STICKY
        }

        isRunning = true
        historyStore.setMonitoringEnabled(true)
        getSystemService(NotificationManager::class.java).cancel(RESUME_NOTIFICATION_ID)
        if (BuildConfig.DEV_DIAGNOSTICS) {
            DevDiagnostics.logEvent(
                this,
                "SERVICE_LIFECYCLE",
                details = mapOf("event" to "onStartCommand", "action" to (intent?.action ?: "start"))
            )
        }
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
            startPollingLoop()
        }

        return START_STICKY
    }

    private fun startPollingLoop() {
        monitorJob = serviceScope.launch {
            while (isActive) {
                val intervalMs = historyStore.settings.value.samplingIntervalSec.coerceAtLeast(15) * 1000L
                delay(intervalMs)
                // Only poll when screen is on; when screen is off, ACTION_BATTERY_CHANGED
                // delivers all level/charging/temperature changes with zero polling wakeups.
                if (powerManager.isInteractive) {
                    tickMutex.withLock {
                        recordAndUpdateNotification(null)
                    }
                }
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        historyStore.flushSamplesNow()
        if (historyStore.settings.value.monitoringEnabled) {
            if (BuildConfig.DEV_DIAGNOSTICS) {
                DevDiagnostics.logEvent(
                    this,
                    "SERVICE_LIFECYCLE",
                    details = mapOf("event" to "onTaskRemoved_restart_scheduled")
                )
                DevDiagnostics.flushNow(this)
            }
            val restartIntent = Intent(applicationContext, ServiceRestartReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                applicationContext,
                99,
                restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 1_000L,
                pendingIntent
            )
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isRunning = false
        monitorJob?.cancel()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(batteryReceiver) }
            receiverRegistered = false
        }
        historyStore.flushSamplesNow()
        if (historyStore.settings.value.monitoringEnabled) {
            showResumeNotification(applicationContext)
        }
        if (BuildConfig.DEV_DIAGNOSTICS) {
            DevDiagnostics.logEvent(this, "SERVICE_LIFECYCLE", details = mapOf("event" to "onDestroy"))
            DevDiagnostics.flushNow(this)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun recordAndUpdateNotification(intent: Intent?) {
        val tickStart = SystemClock.elapsedRealtime()
        val prevUpdateMs = lastUpdateMillis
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
                chargeCounterMah = snapshot.chargeCounterMah,
                screenOn = powerManager.isInteractive
            )
        )
        val manager = getSystemService(NotificationManager::class.java)
        val notification = buildNotification(snapshot)
        val tempKey = String.format(Locale.US, "%.1f", snapshot.temperatureCelsius)
        val wattsKey = snapshot.powerWatts?.let { String.format(Locale.US, "%.1f", it) } ?: ""
        val rateKey = snapshot.drainRatePercentPerHour?.let { String.format(Locale.US, "%.1f", it) } ?: ""
        val voltKey = String.format(Locale.US, "%.2f", snapshot.voltageVolts)
        val key = "${snapshot.level}|${snapshot.isCharging}|${snapshot.estimatedTimeRemaining}|${snapshot.currentMa}|$tempKey|$wattsKey|$rateKey|$voltKey|${snapshot.plugTypeLabel}"
        if (key != lastNotificationKey) {
            lastNotificationKey = key
            manager.notify(NOTIFICATION_ID, notification)
        }
        checkChargeAlarm(manager, snapshot)
        checkThermalWarning(manager, snapshot)
        com.phoneconnect.batterymonitor.widget.BatteryWidgetUpdater.updateAll(this)
        if (BuildConfig.DEV_DIAGNOSTICS) {
            val gapSec = if (prevUpdateMs > 0L) ((snapshot.timestampMillis - prevUpdateMs) / 1000L) else 0L
            DevDiagnostics.logEvent(
                this,
                "SERVICE_TICK",
                durationMs = SystemClock.elapsedRealtime() - tickStart,
                details = mapOf(
                    "lvl" to snapshot.level,
                    "chg" to snapshot.isCharging,
                    "ma" to snapshot.currentMa,
                    "ccMah" to snapshot.chargeCounterMah,
                    "volt" to String.format(Locale.US, "%.2f", snapshot.voltageVolts),
                    "temp" to String.format(Locale.US, "%.1f", snapshot.temperatureCelsius),
                    "gapSec" to gapSec,
                    "dualCell" to historyStore.settings.value.dualCellBattery,
                    "screenOn" to powerManager.isInteractive,
                    "trigger" to if (intent == null) "poll" else "broadcast"
                )
            )
        }
    }

    private fun checkThermalWarning(manager: NotificationManager, snapshot: BatterySnapshot) {
        val currentSettings = historyStore.settings.value
        if (!currentSettings.highTempAlertEnabled) {
            thermalWarningFired = false
            return
        }

        val threshold = currentSettings.highTempThresholdCelsius
        if (snapshot.temperatureCelsius < threshold - 2f) {
            thermalWarningFired = false
            return
        }

        if (snapshot.temperatureCelsius >= threshold && !thermalWarningFired) {
            thermalWarningFired = true
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                this,
                3,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val activeProfile = currentSettings.colorProfile
            val tempLabel = if (currentSettings.temperatureUnit == com.phoneconnect.batterymonitor.data.TemperatureUnit.FAHRENHEIT) {
                String.format(Locale.US, "%.1f°F", (snapshot.temperatureCelsius * 9f / 5f) + 32f)
            } else {
                String.format(Locale.US, "%.1f°C", snapshot.temperatureCelsius)
            }
            val thermalNotification = NotificationCompat.Builder(this, THERMAL_CHANNEL_ID)
                .setSmallIcon(activeProfile.foregroundDrawableRes())
                .setColor(activeProfile.darkAccentHex.toInt())
                .setContentTitle("High battery temperature ($tempLabel)")
                .setContentText("Pause heavy apps or unplug to let your battery cool down.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .build()
            manager.notify(THERMAL_NOTIFICATION_ID, thermalNotification)
        }
    }

    private fun checkChargeAlarm(manager: NotificationManager, snapshot: BatterySnapshot) {
        val currentSettings = historyStore.settings.value
        if (currentSettings.chargeAlarmPercent != lastAlarmTargetPercent) {
            lastAlarmTargetPercent = currentSettings.chargeAlarmPercent
            alarmFiredForCurrentCharge = false
        }

        if (!currentSettings.chargeAlarmEnabled || !snapshot.isCharging) {
            alarmFiredForCurrentCharge = false
            return
        }

        if (snapshot.level < currentSettings.chargeAlarmPercent - 2) {
            alarmFiredForCurrentCharge = false
            return
        }

        if (snapshot.level >= currentSettings.chargeAlarmPercent && !alarmFiredForCurrentCharge) {
            alarmFiredForCurrentCharge = true
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                this,
                2,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val activeProfile = currentSettings.colorProfile
            val alarmNotification = NotificationCompat.Builder(this, ALARM_CHANNEL_ID)
                .setSmallIcon(activeProfile.foregroundDrawableRes())
                .setColor(activeProfile.darkAccentHex.toInt())
                .setContentTitle("Battery reached ${snapshot.level}%")
                .setContentText("Charge limit (${currentSettings.chargeAlarmPercent}%) reached — unplug to help preserve battery health.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .build()
            manager.notify(ALARM_NOTIFICATION_ID, alarmNotification)
        }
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

        val repostIntent = Intent(this, BatteryMonitorService::class.java).apply {
            action = ACTION_REPOST_NOTIFICATION
        }
        val repostPendingIntent = PendingIntent.getService(
            this,
            4,
            repostIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val currentSettings = historyStore.settings.value
        val activeProfile = currentSettings.colorProfile
        val tempText = if (currentSettings.temperatureUnit == com.phoneconnect.batterymonitor.data.TemperatureUnit.FAHRENHEIT) {
            String.format(Locale.US, "%.1f°F", (snapshot.temperatureCelsius * 9f / 5f) + 32f)
        } else {
            String.format(Locale.US, "%.1f°C", snapshot.temperatureCelsius)
        }
        val currentText = if (snapshot.currentMa != null && snapshot.currentMa != 0) "${snapshot.currentMa}mA" else "--mA"
        val powerText = snapshot.powerWatts?.takeIf { it > 0.05f }?.let {
            String.format(Locale.US, " (%.1fW)", it)
        } ?: ""
        val rateText = snapshot.drainRatePercentPerHour?.let {
            String.format(Locale.US, "%.1f%%/hr", it)
        } ?: "--"
        val voltageText = String.format(Locale.US, "%.2fV", snapshot.voltageVolts)
        val stateLabel = if (snapshot.isCharging) "Charging" else "Discharging"
        val timeLabel = if (snapshot.isCharging) "Time to Full" else "Time Left"
        val timeText = snapshot.estimatedTimeRemaining ?: "--"
        val title = "${snapshot.level}% • $stateLabel"
        val content = "$timeLabel: $timeText • Rate: $rateText"

        val expandedStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(title)
            .addLine("$timeLabel: $timeText • Rate: $rateText")
            .addLine("Draw: $currentText$powerText • $voltageText")
            .addLine("Temperature: $tempText")

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(activeProfile.foregroundDrawableRes())
            .setColor(activeProfile.darkAccentHex.toInt())
            .setSubText("● LIVE")
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(expandedStyle)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setDeleteIntent(repostPendingIntent)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Stop", stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Battery Live Monitoring",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows live battery level, time remaining & draw while Live Monitoring is active"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)

        val alarmChannel = NotificationChannel(
            ALARM_CHANNEL_ID,
            "Charge Level Alarm",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Reminds you when your battery reaches your chosen charge limit"
            enableVibration(true)
        }
        manager.createNotificationChannel(alarmChannel)

        val thermalChannel = NotificationChannel(
            THERMAL_CHANNEL_ID,
            "Thermal Warning",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts you when battery temperature rises above the safe threshold"
            enableVibration(true)
        }
        manager.createNotificationChannel(thermalChannel)

        val resumeChannel = NotificationChannel(
            RESUME_CHANNEL_ID,
            "Monitoring Status",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifies if Android pauses Live Monitoring so you can tap to resume"
        }
        manager.createNotificationChannel(resumeChannel)
    }

    companion object {
        const val CHANNEL_ID = "battery_monitor_channel"
        const val ALARM_CHANNEL_ID = "charge_alarm_channel"
        const val THERMAL_CHANNEL_ID = "thermal_warning_channel"
        const val RESUME_CHANNEL_ID = "resume_monitoring_channel"
        const val NOTIFICATION_ID = 1001
        const val ALARM_NOTIFICATION_ID = 1002
        const val THERMAL_NOTIFICATION_ID = 1003
        const val RESUME_NOTIFICATION_ID = 1004
        const val ACTION_STOP = "com.phoneconnect.batterymonitor.action.STOP_MONITOR"
        const val ACTION_REPOST_NOTIFICATION = "com.phoneconnect.batterymonitor.action.REPOST_NOTIFICATION"
        const val ACTION_REFRESH_INTERVAL = "com.phoneconnect.batterymonitor.action.REFRESH_INTERVAL"
        const val EXTRA_RESUME_MONITORING = "extra_resume_monitoring"
        private const val SAMPLE_INTERVAL_MS = 60_000L

        @Volatile
        var isRunning: Boolean = false
            private set

        fun isServiceActive(context: Context): Boolean {
            if (isRunning) return true
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            @Suppress("DEPRECATION")
            return am.getRunningServices(50).any {
                it.service.className == BatteryMonitorService::class.java.name
            }
        }

        fun start(context: Context): Boolean {
            val intent = Intent(context, BatteryMonitorService::class.java)
            return try {
                context.startForegroundService(intent)
                true
            } catch (t: Throwable) {
                if (BuildConfig.DEV_DIAGNOSTICS) {
                    DevDiagnostics.logEvent(
                        context,
                        "SERVICE_LIFECYCLE",
                        details = mapOf("event" to "start_blocked", "error" to (t.javaClass.simpleName))
                    )
                }
                showResumeNotification(context)
                false
            }
        }

        private fun showResumeNotification(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                RESUME_CHANNEL_ID,
                "Monitoring Status",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)

            val resumeIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_RESUME_MONITORING, true)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                RESUME_NOTIFICATION_ID,
                resumeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val startServiceIntent = Intent(context, BatteryMonitorService::class.java)
            val startPendingIntent = PendingIntent.getForegroundService(
                context,
                RESUME_NOTIFICATION_ID + 1,
                startServiceIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val profile = BatteryHistoryStore.getInstance(context).settings.value.colorProfile
            val notification = NotificationCompat.Builder(context, RESUME_CHANNEL_ID)
                .setSmallIcon(profile.foregroundDrawableRes())
                .setColor(profile.darkAccentHex.toInt())
                .setContentTitle("Live Monitoring Stopped")
                .setContentText("Tap Start to resume Live Monitoring")
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .addAction(0, "Start", startPendingIntent)
                .build()
            runCatching { manager.notify(RESUME_NOTIFICATION_ID, notification) }
        }

        fun refreshInterval(context: Context) {
            if (!isServiceActive(context)) {
                start(context)
                return
            }
            val intent = Intent(context, BatteryMonitorService::class.java).apply {
                action = ACTION_REFRESH_INTERVAL
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BatteryMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
