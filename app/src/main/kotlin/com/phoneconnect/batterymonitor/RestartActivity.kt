package com.phoneconnect.batterymonitor

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.phoneconnect.batterymonitor.data.NothingColorProfile

/**
 * Runs in an isolated `:relaunch` process and task so toggling the active launcher
 * `<activity-alias>` does not tear down the newly launched activity.
 */
class RestartActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val targetAlias = intent.getStringExtra(EXTRA_TARGET_ALIAS)
            ?: NothingColorProfile.NOTHING_RED.aliasName

        val pm = packageManager
        // Enable the target alias first before disabling the previously active alias.
        runCatching {
            val targetComponent = ComponentName(this, targetAlias)
            if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
        NothingColorProfile.entries
            .filter { it.aliasName != targetAlias }
            .forEach { entry ->
                runCatching {
                    val component = ComponentName(this, entry.aliasName)
                    val currentState = pm.getComponentEnabledSetting(component)
                    val isCurrentlyActive = currentState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                        (entry == NothingColorProfile.NOTHING_RED &&
                            currentState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
                    if (isCurrentlyActive) {
                        pm.setComponentEnabledSetting(
                            component,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }

        // Wait for PackageManager/ActivityTaskManager to finish component-change cleanup
        // before launching the new MainActivity task.
        Handler(Looper.getMainLooper()).postDelayed({
            val relaunchIntent = Intent.makeRestartActivityTask(ComponentName(this, targetAlias))
            val launched = runCatching { startActivity(relaunchIntent) }.isSuccess
            if (!launched) {
                val fallbackIntent = Intent.makeRestartActivityTask(
                    ComponentName(this, MainActivity::class.java)
                )
                runCatching { startActivity(fallbackIntent) }
            }
            finish()
        }, RELAUNCH_DELAY_MS)
    }

    companion object {
        const val EXTRA_TARGET_ALIAS = "extra_target_alias"
        private const val RELAUNCH_DELAY_MS = 1000L
    }
}
