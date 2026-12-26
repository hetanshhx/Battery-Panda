package com.phoneconnect.batterymonitor.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.phoneconnect.batterymonitor.data.BatteryHistoryStore

class ServiceRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val settings = BatteryHistoryStore.getInstance(context).settings.value
        if (settings.monitoringEnabled && !BatteryMonitorService.isServiceActive(context)) {
            BatteryMonitorService.start(context)
        }
    }
}
