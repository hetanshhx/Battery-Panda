package com.phoneconnect.batterymonitor

import android.app.ActivityManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.phoneconnect.batterymonitor.data.ThemeMode
import com.phoneconnect.batterymonitor.ui.main.MainScreen
import com.phoneconnect.batterymonitor.ui.main.MainScreenViewModel
import com.phoneconnect.batterymonitor.ui.theme.BatteryMonitorTheme
import com.phoneconnect.batterymonitor.ui.theme.LocalNothingPalette

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainScreenViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        mainViewModel.syncMonitoringStateWithService()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleResumeIntent(intent)
    }

    private fun handleResumeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(
                com.phoneconnect.batterymonitor.monitor.BatteryMonitorService.EXTRA_RESUME_MONITORING,
                false
            ) == true
        ) {
            intent.removeExtra(com.phoneconnect.batterymonitor.monitor.BatteryMonitorService.EXTRA_RESUME_MONITORING)
            mainViewModel.setMonitoringEnabled(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleResumeIntent(intent)

        setContent {
            val viewModel = mainViewModel
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val isDark = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { isDark },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { isDark }
                )
            }

            LaunchedEffect(uiState.settings.colorProfile) {
                val iconRes = uiState.settings.colorProfile.mipmapRes()
                val taskDescription = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ActivityManager.TaskDescription.Builder()
                        .setLabel("Battery Panda")
                        .setIcon(iconRes)
                        .build()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    @Suppress("DEPRECATION")
                    ActivityManager.TaskDescription("Battery Panda", iconRes)
                } else {
                    null
                }
                if (taskDescription != null) {
                    setTaskDescription(taskDescription)
                }
            }

            BatteryMonitorTheme(
                darkTheme = isDark,
                colorProfile = uiState.settings.colorProfile
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = LocalNothingPalette.current.canvas
                ) {
                    MainScreen(viewModel = viewModel)
                }
            }
        }
    }
}
