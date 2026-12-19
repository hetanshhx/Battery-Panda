package com.phoneconnect.batterymonitor.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phoneconnect.batterymonitor.data.AppSettings
import com.phoneconnect.batterymonitor.data.AppUsageItem
import com.phoneconnect.batterymonitor.data.AppUsageSummary
import com.phoneconnect.batterymonitor.data.BatterySample
import com.phoneconnect.batterymonitor.data.BatterySnapshot
import com.phoneconnect.batterymonitor.data.TemperatureUnit
import com.phoneconnect.batterymonitor.ui.theme.LocalNothingPalette
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainScreen(viewModel: MainScreenViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val palette = LocalNothingPalette.current

    var appEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        appEntered = true
    }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage == 1) {
            viewModel.refreshUsageStats()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshUsageStats()
    }

    var pendingOnboardingEnable by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (pendingOnboardingEnable) {
            pendingOnboardingEnable = false
            viewModel.completeOnboarding(enableMonitoring = true)
        } else {
            viewModel.setMonitoringEnabled(true)
        }
    }

    val requestEnableMonitoring: (Boolean) -> Unit = { fromOnboarding ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                if (fromOnboarding) viewModel.completeOnboarding(true) else viewModel.setMonitoringEnabled(true)
            } else {
                pendingOnboardingEnable = fromOnboarding
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            if (fromOnboarding) viewModel.completeOnboarding(true) else viewModel.setMonitoringEnabled(true)
        }
    }

    val onToggleMonitoring: (Boolean) -> Unit = { enabled ->
        if (enabled) {
            requestEnableMonitoring(false)
        } else {
            viewModel.setMonitoringEnabled(false)
        }
    }

    val navigateToTab: (Int) -> Unit = { target ->
        val clamped = target.coerceIn(0, 2)
        coroutineScope.launch {
            pagerState.animateScrollToPage(
                page = clamped,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    if (!uiState.settings.hasCompletedOnboarding) {
        FirstLaunchOnboardingDialog(
            iconRes = uiState.settings.colorProfile.foregroundDrawableRes(),
            hasUsageAccess = uiState.hasUsageAccess,
            onOpenUsageAccess = {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            },
            onEnableMonitoring = { requestEnableMonitoring(true) },
            onSkipMonitoring = { viewModel.completeOnboarding(enableMonitoring = false) }
        )
    }

    AnimatedVisibility(
        visible = appEntered,
        enter = fadeIn(animationSpec = tween(420)) +
            scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) +
            slideInVertically(
                initialOffsetY = { it / 14 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                NothingTopBar(
                    iconRes = uiState.settings.colorProfile.foregroundDrawableRes(),
                    monitoringActive = uiState.settings.monitoringEnabled,
                    onToggleMonitoring = onToggleMonitoring
                )

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.weight(1f)
                ) { page ->
                    when (page) {
                        0 -> OverallBatteryStatsTab(
                            snapshot = uiState.snapshot,
                            samples = uiState.samples,
                            settings = uiState.settings,
                            onOpenSettings = { navigateToTab(2) }
                        )

                        1 -> BatteryUsageTab(
                            hasUsageAccess = uiState.hasUsageAccess,
                            isLoading = uiState.isLoadingUsage,
                            summary = uiState.usageSummary,
                            monitoringActive = uiState.settings.monitoringEnabled,
                            onRequestPermission = {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            },
                            onRefresh = { viewModel.refreshUsageStats(force = true) }
                        )

                        2 -> SettingsTab(
                            settings = uiState.settings,
                            detectedDesignCapacityMah = uiState.snapshot.designCapacityMah,
                            sampleCount = uiState.samples.size,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetColorProfile = viewModel::setColorProfile,
                            onRestartForIcon = viewModel::applyLauncherIconAndRestart,
                            onToggleMonitoring = onToggleMonitoring,
                            onSetSamplingInterval = viewModel::setSamplingIntervalSec,
                            onSetStartOnBoot = viewModel::setStartOnBoot,
                            onSetTemperatureUnit = viewModel::setTemperatureUnit,
                            onSetDesignCapacityOverride = viewModel::setDesignCapacityOverride,
                            onSetHighTempAlert = viewModel::setHighTempAlertEnabled,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                }
            }

            NothingFloatingDock(
                selectedTab = pagerState.currentPage,
                isCharging = uiState.snapshot.isCharging,
                onSelectTab = navigateToTab,
                onSwipeDirection = { delta ->
                    navigateToTab(pagerState.currentPage + delta)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
private fun NothingTopBar(
    iconRes: Int,
    monitoringActive: Boolean,
    onToggleMonitoring: (Boolean) -> Unit
) {
    val palette = LocalNothingPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                border = BorderStroke(1.dp, palette.hairlineBorder),
                modifier = Modifier.size(38.dp)
            ) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = "Battery Panda",
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(1.25f)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "BATTERY PANDA",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = palette.textPrimary
                )
                Text(
                    text = if (monitoringActive) "TELEMETRY // LIVE" else "TELEMETRY // STANDBY",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.4.sp,
                    color = palette.textMuted
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = palette.card,
            border = BorderStroke(1.dp, if (monitoringActive) palette.accent else palette.hairlineBorder),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onToggleMonitoring(!monitoringActive) }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 3.dp, bottom = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (monitoringActive) palette.accent else palette.dotInactive)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (monitoringActive) "ON" else "OFF",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (monitoringActive) palette.textPrimary else palette.textMuted
                )
                Spacer(modifier = Modifier.width(4.dp))
                Switch(
                    checked = monitoringActive,
                    onCheckedChange = onToggleMonitoring,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent
                    ),
                    modifier = Modifier.scale(0.75f)
                )
            }
        }
    }
}

@Composable
private fun NothingFloatingDock(
    selectedTab: Int,
    isCharging: Boolean,
    onSelectTab: (Int) -> Unit,
    onSwipeDirection: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    val tabs = listOf(
        Triple(0, "STATS", if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull),
        Triple(1, "USAGE", Icons.Rounded.Apps),
        Triple(2, "SETTINGS", Icons.Rounded.Settings)
    )
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = palette.card.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, palette.hairlineBorder),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(selectedTab) {
                detectHorizontalDragGestures(
                    onDragStart = { accumulatedDrag = 0f },
                    onDragEnd = {
                        if (accumulatedDrag > 48f) {
                            onSwipeDirection(-1)
                        } else if (accumulatedDrag < -48f) {
                            onSwipeDirection(1)
                        }
                        accumulatedDrag = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        accumulatedDrag += dragAmount
                    }
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (index, label, icon) ->
                val isSelected = selectedTab == index
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) palette.accent else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_bg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) palette.onAccent else palette.textMuted,
                    animationSpec = tween(180),
                    label = "dock_fg"
                )
                val itemScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.03f else 0.97f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "dock_scale"
                )

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = bgColor,
                    modifier = Modifier
                        .weight(1f)
                        .scale(itemScale)
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { onSelectTab(index) }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.5.sp,
                            color = fgColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverallBatteryStatsTab(
    snapshot: BatterySnapshot,
    samples: List<BatterySample>,
    settings: AppSettings,
    onOpenSettings: () -> Unit
) {
    val palette = LocalNothingPalette.current
    val monitoringOn = snapshot.liveMonitoringActive

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NothingSectionHeader("OVERALL BATTERY STATS")
        }

        item {
            NothingDotMatrixHeroCard(snapshot = snapshot)
        }

        if (!monitoringOn) {
            item {
                NothingCard(
                    modifier = Modifier.clickable(onClick = onOpenSettings)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "LIVE MONITORING DISABLED",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Toggle ON in the top-right corner to enable live draw, ETA, trend & session tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Matrix Grid
        item {
            val tempText = formatTemperature(snapshot.temperatureCelsius, settings.temperatureUnit)
            val highTemp = settings.highTempAlertEnabled &&
                snapshot.temperatureCelsius >= settings.highTempThresholdCelsius

            val healthValue = snapshot.healthPercent?.let { "$it%" } ?: "PENDING"
            val healthDetail = snapshot.estimatedFullCapacityMah?.let {
                "$it / ${snapshot.designCapacityMah} mAh"
            } ?: "Needs >=10% session (${snapshot.sessionCount} done)"

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NothingMetricTile(
                        icon = Icons.Rounded.HealthAndSafety,
                        label = "HEALTH",
                        value = healthValue,
                        detail = healthDetail,
                        accentHighlight = !snapshot.isHealthy,
                        dimmed = snapshot.healthPercent == null,
                        modifier = Modifier.weight(1f)
                    )
                    NothingMetricTile(
                        icon = Icons.Rounded.Bolt,
                        label = "LIVE DRAW",
                        value = if (monitoringOn && snapshot.currentMa != null) {
                            "${snapshot.currentMa} mA"
                        } else {
                            "OFF"
                        },
                        detail = if (monitoringOn && snapshot.powerWatts != null) {
                            val watts = String.format(Locale.US, "%.1f W", snapshot.powerWatts)
                            if (snapshot.chargingProtocol != null) "$watts • ${snapshot.chargingProtocol}" else watts
                        } else {
                            snapshot.chargingProtocol ?: "Monitoring disabled"
                        },
                        dimmed = !monitoringOn,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NothingMetricTile(
                        icon = Icons.Rounded.Thermostat,
                        label = if (highTemp) "THERMAL !" else "THERMAL",
                        value = tempText,
                        detail = String.format(Locale.US, "%.2f V • %s", snapshot.voltageVolts, snapshot.technology),
                        accentHighlight = highTemp,
                        modifier = Modifier.weight(1f)
                    )
                    NothingMetricTile(
                        icon = Icons.Rounded.Replay,
                        label = "CYCLES & CAP",
                        value = snapshot.cycleCount?.let { "$it CYC" } ?: "N/A",
                        detail = snapshot.chargeCounterMah?.let { "$it mAh remaining" } ?: "Design: ${snapshot.designCapacityMah} mAh",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Live Trend Chart
        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE DISCHARGE TREND",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (monitoringOn) "${samples.size} PTS" else "DISABLED",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = if (monitoringOn) palette.accent else palette.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    if (!monitoringOn) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Enable ON (top-right) to record live trend.",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted
                            )
                        }
                    } else {
                        BatteryChart(
                            samples = samples,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NothingDotMatrixHeroCard(snapshot: BatterySnapshot) {
    val palette = LocalNothingPalette.current
    val animatedLevel by animateFloatAsState(
        targetValue = snapshot.level / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "dot_ring_level"
    )
    val animatedHealth by animateFloatAsState(
        targetValue = (snapshot.healthPercent ?: 0) / 100f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "dot_ring_health"
    )

    NothingCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${snapshot.statusLabel} // ${snapshot.chargingProtocol ?: snapshot.plugTypeLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${snapshot.level}%",
                    style = MaterialTheme.typography.displayLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                val etaLine = if (snapshot.liveMonitoringActive) {
                    val rate = snapshot.drainRatePercentPerHour?.let {
                        String.format(Locale.US, "%.1f%%/HR", it)
                    } ?: "PENDING"
                    val eta = snapshot.estimatedTimeRemaining ?: "PENDING"
                    "RATE: $rate\nETA: $eta"
                } else {
                    "LIVE ETA & RATE: OFF"
                }
                Text(
                    text = etaLine,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp,
                    color = palette.textMuted
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 120dp Dot-Matrix + Inner Health Ring with Icon (no "CALC HEALTH" text)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(120.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val totalDots = 28
                    val radius = size.minDimension / 2f - 6.dp.toPx()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val activeDots = (animatedLevel * totalDots).toInt()

                    for (i in 0 until totalDots) {
                        val angleRad = Math.toRadians((-90.0 + (360.0 / totalDots) * i))
                        val x = center.x + (radius * cos(angleRad)).toFloat()
                        val y = center.y + (radius * sin(angleRad)).toFloat()
                        val isActive = i < activeDots
                        drawCircle(
                            color = if (isActive) palette.accent else palette.dotInactive,
                            radius = if (isActive) 3.dp.toPx() else 2.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }

                    val innerRadius = radius - 14.dp.toPx()
                    drawArc(
                        color = palette.dotInactive,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                        size = Size(innerRadius * 2, innerRadius * 2),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    if (snapshot.healthPercent != null) {
                        drawArc(
                            color = palette.textPrimary,
                            startAngle = -90f,
                            sweepAngle = animatedHealth * 360f,
                            useCenter = false,
                            topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                            size = Size(innerRadius * 2, innerRadius * 2),
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                if (snapshot.healthPercent != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = "Health",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${snapshot.healthPercent}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.HealthAndSafety,
                        contentDescription = "Battery Health Pending",
                        tint = palette.textMuted,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NothingMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String,
    accentHighlight: Boolean = false,
    dimmed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    NothingCard(modifier = modifier.heightIn(min = 118.dp)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                    color = if (accentHighlight) palette.accent else palette.textMuted
                )
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (accentHighlight) palette.accent else if (dimmed) palette.dotInactive else palette.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (dimmed) palette.textMuted else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BatteryUsageTab(
    hasUsageAccess: Boolean,
    isLoading: Boolean,
    summary: AppUsageSummary,
    monitoringActive: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit
) {
    val palette = LocalNothingPalette.current

    if (!hasUsageAccess) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            NothingCard {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "USAGE ACCESS REQUIRED",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Grant Usage Access in Android Settings to inspect 24h Screen-On Time, app wakeups, and per-app network usage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        )
                    ) {
                        Text("GRANT ACCESS", fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NothingSectionHeader("BATTERY USAGE // 24H TELEMETRY")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "SCREEN-ON TIME",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.6.sp,
                                color = palette.textMuted
                            )
                            Text(
                                text = formatDuration(summary.totalScreenOnTimeMs),
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = palette.accent)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        UsageSummaryStat("WAKEUPS", "${summary.totalWakeups}")
                        UsageSummaryStat("NETWORK", formatBytes(summary.totalNetworkBytes))
                        UsageSummaryStat(
                            "EST. DRAIN",
                            if (monitoringActive) "${summary.totalEstimatedDrainMah.toInt()} mAh" else "OFF"
                        )
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
        } else if (summary.apps.isEmpty()) {
            item {
                Text(
                    text = "No foreground app activity recorded in the last 24 hours.",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            items(summary.apps, key = { it.packageName }) { item ->
                NothingAppUsageRow(item = item, showLiveDrain = monitoringActive)
            }
        }
    }
}

@Composable
private fun UsageSummaryStat(label: String, value: String) {
    val palette = LocalNothingPalette.current
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = palette.textMuted
        )
    }
}

@Composable
private fun NothingAppUsageRow(item: AppUsageItem, showLiveDrain: Boolean) {
    val palette = LocalNothingPalette.current
    var expanded by remember { mutableStateOf(false) }

    NothingCard(
        modifier = Modifier
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DrawableIcon(
                    drawable = item.icon,
                    contentDescription = item.appName,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.appName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatDuration(item.foregroundTimeMs),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (item.usageSharePercent / 100f).coerceIn(0f, 1f) },
                        color = palette.accent,
                        trackColor = palette.dotInactive,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sub = if (showLiveDrain) {
                            "${item.wakeupCount} wakeups • ${formatBytes(item.totalNetworkBytes)} • ~${item.estimatedDrainMah.toInt()} mAh"
                        } else {
                            "${item.wakeupCount} wakeups • ${formatBytes(item.totalNetworkBytes)}"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Details",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevatedCard,
                    border = BorderStroke(1.dp, palette.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        DetailRow("WAKEUPS / LAUNCHES", "${item.wakeupCount}")
                        DetailRow("NETWORK RX (DOWN)", formatBytes(item.networkRxBytes))
                        DetailRow("NETWORK TX (UP)", formatBytes(item.networkTxBytes))
                        DetailRow("BG SERVICE TIME", formatDuration(item.backgroundServiceTimeMs))
                        DetailRow("SCREEN SHARE", String.format(Locale.US, "%.1f%%", item.usageSharePercent))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val palette = LocalNothingPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = palette.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun FirstLaunchOnboardingDialog(
    iconRes: Int,
    hasUsageAccess: Boolean,
    onOpenUsageAccess: () -> Unit,
    onEnableMonitoring: () -> Unit,
    onSkipMonitoring: () -> Unit
) {
    val palette = LocalNothingPalette.current
    Dialog(onDismissRequest = onSkipMonitoring) {
        NothingCard {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 540.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Image(
                            painter = painterResource(id = iconRes),
                            contentDescription = "Battery Panda",
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(1.25f)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "BATTERY PANDA SETUP",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "REQUIRED CONFIGURATION",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = palette.accent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SetupStepCard(
                        step = "01",
                        title = "BACKGROUND MONITORING",
                        description = "Collects live current (mA), wattage, and charge/discharge sessions. Health % stays PENDING until a >=10% session is recorded.",
                        actionLabel = null,
                        completed = false,
                        onAction = {}
                    )
                    SetupStepCard(
                        step = "02",
                        title = "USAGE ACCESS PERMISSION",
                        description = "Required for 24h Screen-On Time, app wakeups & per-app network stats.",
                        actionLabel = if (hasUsageAccess) "GRANTED" else "OPEN SETTINGS",
                        completed = hasUsageAccess,
                        onAction = onOpenUsageAccess
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onEnableMonitoring,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ENABLE MONITORING & START", fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSkipMonitoring,
                    border = BorderStroke(1.dp, palette.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("KEEP MONITORING OFF", fontFamily = FontFamily.Monospace, color = palette.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun SetupStepCard(
    step: String,
    title: String,
    description: String,
    actionLabel: String?,
    completed: Boolean,
    onAction: () -> Unit
) {
    val palette = LocalNothingPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.elevatedCard,
        border = BorderStroke(1.dp, palette.hairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$step // $title",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                if (completed) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Done",
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            if (actionLabel != null && !completed) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onAction,
                    border = BorderStroke(1.dp, palette.accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = palette.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawableIcon(
    drawable: Drawable?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(drawable) {
        drawable?.let { d ->
            val w = d.intrinsicWidth.coerceIn(1, 96)
            val h = d.intrinsicHeight.coerceIn(1, 96)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            d.setBounds(0, 0, canvas.width, canvas.height)
            d.draw(canvas)
            bmp.asImageBitmap()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(LocalNothingPalette.current.elevatedCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Apps, contentDescription = contentDescription)
        }
    }
}

@Composable
private fun BatteryChart(
    samples: List<BatterySample>,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    val lineColor = palette.accent
    val gridColor = palette.hairlineBorder

    if (samples.size < 2) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "PENDING — Collecting trend samples.",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = palette.textMuted
            )
        }
        return
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = height * frac
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val stepX = width / (samples.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { index, sample ->
            val x = index * stepX
            val y = height - (sample.level.coerceIn(0, 100) / 100f) * height
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(width, height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.25f),
                    Color.Transparent
                )
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun formatTemperature(celsius: Float, unit: TemperatureUnit): String {
    return when (unit) {
        TemperatureUnit.CELSIUS -> String.format(Locale.US, "%.1f°C", celsius)
        TemperatureUnit.FAHRENHEIT -> String.format(Locale.US, "%.1f°F", (celsius * 9f / 5f) + 32f)
    }
}

private fun formatDuration(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
