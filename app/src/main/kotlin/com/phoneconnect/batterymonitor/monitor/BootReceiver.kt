package com.phoneconnect.batterymonitor.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.phoneconnect.batterymonitor.data.BatteryHistoryStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val settings = BatteryHistoryStore.getInstance(context).settings.value
            if (settings.monitoringEnabled && settings.startOnBoot) {
                runCatching { BatteryMonitorService.start(context) }
            }
        }
    }
}
