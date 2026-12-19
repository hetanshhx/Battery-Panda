package com.phoneconnect.batterymonitor

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.phoneconnect.batterymonitor.ui.main.MainScreen
import com.phoneconnect.batterymonitor.ui.main.MainScreenViewModel

@Composable
fun MainNavigation() {
    val vm: MainScreenViewModel = viewModel()
    MainScreen(viewModel = vm)
}
