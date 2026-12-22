package com.phoneconnect.batterymonitor.ui.main

import android.Manifest
import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.opengl.GLES20
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phoneconnect.batterymonitor.R
import com.phoneconnect.batterymonitor.data.AppSettings
import com.phoneconnect.batterymonitor.data.AppUsageItem
import com.phoneconnect.batterymonitor.data.AppUsageSummary
import com.phoneconnect.batterymonitor.data.BatterySample
import com.phoneconnect.batterymonitor.data.BatterySnapshot
import com.phoneconnect.batterymonitor.data.TemperatureUnit
import com.phoneconnect.batterymonitor.data.ThemeMode
import com.phoneconnect.batterymonitor.ui.theme.LocalNothingPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext

@Composable
fun MainScreen(viewModel: MainScreenViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val palette = LocalNothingPalette.current

    var appEntered by remember { mutableStateOf(false) }
    var showPandaFactsDialog by remember { mutableStateOf(false) }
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
        val clamped = target.coerceIn(0, 3)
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

    if (showPandaFactsDialog) {
        PandaFactsEasterEggDialog(onDismiss = { showPandaFactsDialog = false })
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
                    onToggleMonitoring = onToggleMonitoring,
                    onPandaClick = { showPandaFactsDialog = true }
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
                            onOpenSettings = { navigateToTab(3) },
                            onOpenUsage = { navigateToTab(1) }
                        )

                        1 -> BatteryUsageTab(
                            hasUsageAccess = uiState.hasUsageAccess,
                            isLoading = uiState.isLoadingUsage,
                            summary = uiState.usageSummary,
                            dailySummaries = uiState.dailyUsageSummaries,
                            selectedDayIndex = uiState.selectedUsageDayIndex,
                            samples = uiState.samples,
                            monitoringActive = uiState.settings.monitoringEnabled,
                            onSelectDay = viewModel::selectUsageDay,
                            onRequestPermission = {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            },
                            onRefresh = { viewModel.refreshUsageStats(force = true) }
                        )

                        2 -> DeviceSpecsTab(
                            snapshot = uiState.snapshot,
                            settings = uiState.settings
                        )

                        3 -> SettingsTab(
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
                            onSetChargeAlarmEnabled = viewModel::setChargeAlarmEnabled,
                            onSetChargeAlarmPercent = viewModel::setChargeAlarmPercent,
                            onSetDualCellBattery = viewModel::setDualCellBattery,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                }
            }

            NothingFloatingDock(
                selectedTab = pagerState.currentPage,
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
    onToggleMonitoring: (Boolean) -> Unit,
    onPandaClick: () -> Unit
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
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPandaClick)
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
                    color = if (monitoringActive) palette.textPrimary else palette.textMuted,
                    modifier = Modifier.width(26.dp)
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
    onSelectTab: (Int) -> Unit,
    onSwipeDirection: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    val tabs = listOf(
        Triple(0, "GENERAL", Icons.Rounded.BatteryFull),
        Triple(1, "USAGE", Icons.Rounded.Apps),
        Triple(2, "DEVICE", Icons.Rounded.PhoneAndroid),
        Triple(3, "SETTINGS", Icons.Rounded.Settings)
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
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (index, label, icon) ->
                val isSelected = selectedTab == index
                val bgColor = if (isSelected) palette.accent else Color.Transparent
                val fgColor = if (isSelected) palette.onAccent else palette.textMuted

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = bgColor,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { onSelectTab(index) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.4.sp,
                            color = fgColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

private enum class StatsDetailSection {
    OVERVIEW,
    HEALTH,
    LIVE_DRAW,
    TEMPERATURE,
    CYCLES_CAPACITY,
    TREND
}

private data class RealtimeTip(
    val title: String,
    val description: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

@Composable
private fun OverallBatteryStatsTab(
    snapshot: BatterySnapshot,
    samples: List<BatterySample>,
    settings: AppSettings,
    onOpenSettings: () -> Unit,
    onOpenUsage: () -> Unit
) {
    val palette = LocalNothingPalette.current
    val context = LocalContext.current
    val monitoringOn = snapshot.liveMonitoringActive
    var activeDetailSection by remember { mutableStateOf<StatsDetailSection?>(null) }

    val tips = remember(snapshot, settings, context) {
        buildRealtimeBatteryTips(
            context = context,
            snapshot = snapshot,
            settings = settings,
            onOpenUsage = onOpenUsage
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NothingSectionHeader("BATTERY // OVERVIEW")
        }

        item {
            NothingDotMatrixHeroCard(
                snapshot = snapshot,
                onClick = { activeDetailSection = StatsDetailSection.OVERVIEW }
            )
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
                                text = "Turn ON in the top-right corner for live power draw, estimated time remaining, and charging trend.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Matrix Grid (all tiles clickable for details & recommendations)
        item {
            val tempText = formatTemperature(snapshot.temperatureCelsius, settings.temperatureUnit)
            val highTemp = settings.highTempAlertEnabled &&
                snapshot.temperatureCelsius >= settings.highTempThresholdCelsius

            val healthValue = snapshot.healthPercent?.let { "$it%" } ?: "Pending"
            val healthDetail = snapshot.estimatedFullCapacityMah?.let {
                "$it / ${snapshot.designCapacityMah} mAh"
            } ?: "Needs a 10%+ session (${snapshot.sessionCount} done)"

            val livePowerDetail = buildString {
                if (monitoringOn && snapshot.powerWatts != null) {
                    append(String.format(Locale.US, "%.1f W", snapshot.powerWatts))
                } else {
                    append("Tap for details")
                }
                if (snapshot.isCharging) {
                    append(" • ")
                    append(String.format(Locale.US, "%.2f V", snapshot.voltageVolts))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NothingMetricTile(
                        icon = Icons.Rounded.HealthAndSafety,
                        label = "BATTERY HEALTH",
                        value = healthValue,
                        detail = healthDetail,
                        accentHighlight = !snapshot.isHealthy,
                        dimmed = snapshot.healthPercent == null,
                        onClick = { activeDetailSection = StatsDetailSection.HEALTH },
                        modifier = Modifier.weight(1f)
                    )
                    NothingMetricTile(
                        icon = Icons.Rounded.Bolt,
                        label = if (snapshot.isCharging) "CHARGING" else "DISCHARGING",
                        value = if (monitoringOn && snapshot.currentMa != null) {
                            "${snapshot.currentMa} mA"
                        } else {
                            "OFF"
                        },
                        detail = livePowerDetail,
                        dimmed = !monitoringOn,
                        onClick = { activeDetailSection = StatsDetailSection.LIVE_DRAW },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NothingMetricTile(
                        icon = Icons.Rounded.Thermostat,
                        label = if (highTemp) "TEMPERATURE !" else "TEMPERATURE",
                        value = tempText,
                        detail = String.format(Locale.US, "%.2f V • %s", snapshot.voltageVolts, snapshot.technology),
                        accentHighlight = highTemp,
                        onClick = { activeDetailSection = StatsDetailSection.TEMPERATURE },
                        modifier = Modifier.weight(1f)
                    )
                    val combinedCycles = (snapshot.cycleCount?.takeIf { it > 0 } ?: 0).toFloat() + snapshot.trackedCycles
                    NothingMetricTile(
                        icon = Icons.Rounded.Replay,
                        label = "BATTERY CYCLES",
                        value = String.format(Locale.US, "%.2f Cycles", combinedCycles),
                        detail = "${snapshot.sessionCount} tracked sessions",
                        onClick = { activeDetailSection = StatsDetailSection.CYCLES_CAPACITY },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Real-time Recommendations
        item {
            RealtimeSuggestionsCard(tips = tips)
        }

        // Session Telemetry Log (live sensor log distinct from daily Usage overview)
        item {
            val recentSamples = remember(samples) { samples.takeLast(60) }
            NothingCard(
                modifier = Modifier.clickable { activeDetailSection = StatsDetailSection.TREND }
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SESSION TELEMETRY LOG",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (monitoringOn) {
                                    "Last ${recentSamples.size} logs • ${settings.samplingIntervalSec}s interval"
                                } else {
                                    "Monitoring off"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (monitoringOn) "${samples.size} Total" else "Disabled",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            softWrap = false,
                            color = if (monitoringOn) palette.accent else palette.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (!monitoringOn) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(90.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Enable ON (top-right) to record live telemetry logs.",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted
                            )
                        }
                    } else {
                        BatteryChart(
                            samples = recentSamples,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(135.dp)
                        )
                    }
                }
            }
        }
    }

    activeDetailSection?.let { section ->
        StatsDetailDialog(
            section = section,
            snapshot = snapshot,
            samples = samples,
            settings = settings,
            onDismiss = { activeDetailSection = null }
        )
    }
}

private fun buildRealtimeBatteryTips(
    context: Context,
    snapshot: BatterySnapshot,
    settings: AppSettings,
    onOpenUsage: () -> Unit
): List<RealtimeTip> {
    val urgentTips = mutableListOf<RealtimeTip>()
    val contextualTips = mutableListOf<RealtimeTip>()
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val isPowerSave = powerManager?.isPowerSaveMode == true

    if (snapshot.temperatureCelsius >= 37f) {
        urgentTips.add(
            RealtimeTip(
                title = "Battery Is Running Warm",
                description = "Heat accelerates long-term battery wear. Remove thick cases while charging and avoid heavy gaming until it cools down."
            )
        )
    }

    if (!snapshot.isCharging && snapshot.level <= 20 && !isPowerSave) {
        urgentTips.add(
            RealtimeTip(
                title = "Low Battery (${snapshot.level}%)",
                description = "Turn on Battery Saver or plug in soon—avoid letting lithium-ion batteries drain to 0% regularly.",
                actionLabel = "Battery Saver",
                onAction = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
                }
            )
        )
    }

    val aodEnabled = runCatching {
        Settings.Secure.getInt(context.contentResolver, "doze_always_on", 0) == 1
    }.getOrDefault(false)
    if (aodEnabled) {
        contextualTips.add(
            RealtimeTip(
                title = "Always-On Display is ON",
                description = "Keeping the screen awake on standby uses extra battery all day. Turning it off can noticeably extend standby time.",
                actionLabel = "Display Settings",
                onAction = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
                }
            )
        )
    }

    val manualHighBrightness = runCatching {
        val mode = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        )
        val brightness = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            128
        )
        mode == Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL && brightness > 185
    }.getOrDefault(false)
    if (manualHighBrightness) {
        contextualTips.add(
            RealtimeTip(
                title = "High Manual Screen Brightness",
                description = "Manual brightness is set high. Enabling Adaptive Brightness helps save power indoors.",
                actionLabel = "Display Settings",
                onAction = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
                }
            )
        )
    }

    val longScreenTimeout = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000) > 60_000
    }.getOrDefault(false)
    if (longScreenTimeout) {
        contextualTips.add(
            RealtimeTip(
                title = "Long Screen Timeout",
                description = "Your screen stays on for over a minute when idle. Setting screen timeout to 30s–1m avoids wasted display drain.",
                actionLabel = "Display Settings",
                onAction = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
                }
            )
        )
    }

    if (snapshot.isCharging && snapshot.level >= 85) {
        contextualTips.add(
            RealtimeTip(
                title = "Near Full Charge (${snapshot.level}%)",
                description = "Unplugging around 80%–90% for daily use reduces chemical stress and helps preserve battery capacity over time."
            )
        )
    }

    val rate = snapshot.drainRatePercentPerHour
    if (!snapshot.isCharging && rate != null && rate >= 15f) {
        contextualTips.add(
            RealtimeTip(
                title = "Higher-Than-Usual Drain (${String.format(Locale.US, "%.1f", rate)}%/hr)",
                description = "Active foreground or background tasks are drawing power quickly. Check the Usage tab to spot top consumers.",
                actionLabel = "View Usage",
                onAction = onOpenUsage
            )
        )
    }

    if (settings.themeMode == ThemeMode.LIGHT) {
        contextualTips.add(
            RealtimeTip(
                title = "Try Dark Mode for OLED Savings",
                description = "On AMOLED/OLED screens, dark backgrounds use less display power than bright white interfaces."
            )
        )
    }

    val generalPool = listOf(
        RealtimeTip(
            title = "Keep Charge Between 20% and 80%",
            description = "Partial charge cycles put much less chemical stress on lithium-ion cells than frequent 0% to 100% cycles."
        ),
        RealtimeTip(
            title = "Limit Background Activity on Unused Apps",
            description = "Apps that refresh or sync silently in the background add standby drain. Check the Usage tab to restrict them.",
            actionLabel = "View Usage",
            onAction = onOpenUsage
        ),
        RealtimeTip(
            title = "Avoid Heat While Fast Charging",
            description = "Charging on soft surfaces (like beds or pillows) traps heat. Place your phone on a cool, flat surface while charging."
        ),
        RealtimeTip(
            title = "Turn Off Unused Radios",
            description = "Disabling Hotspot, Nearby Share, or Location scanning when not needed reduces background wake-ups."
        ),
        RealtimeTip(
            title = "Switch to Wi-Fi Over Weak Cellular",
            description = "A weak 5G/LTE signal forces the modem to boost power. Using Wi-Fi indoors noticeably lowers idle drain."
        ),
        RealtimeTip(
            title = "Lower Refresh Rate for Extra Hours",
            description = "If you don't need 120Hz all day, switching to 60Hz or adaptive refresh can add meaningful screen-on time.",
            actionLabel = "Display Settings",
            onAction = {
                runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
            }
        )
    )

    val seed = (System.currentTimeMillis() / 3_600_000L)
    val rng = Random(seed)
    val rotatedPool = (contextualTips + generalPool).shuffled(rng)
    return (urgentTips + rotatedPool).distinctBy { it.title }
}

@Composable
private fun RealtimeSuggestionsCard(tips: List<RealtimeTip>) {
    val palette = LocalNothingPalette.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tips.size.coerceAtLeast(1) })

    LaunchedEffect(tips.size, pagerState.isScrollInProgress) {
        if (tips.size > 1 && !pagerState.isScrollInProgress) {
            while (true) {
                delay(6_000L)
                val nextPage = (pagerState.currentPage + 1) % tips.size
                pagerState.animateScrollToPage(
                    page = nextPage,
                    animationSpec = tween(durationMillis = 480)
                )
            }
        }
    }

    NothingCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "REAL-TIME RECOMMENDATIONS",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (tips.isNotEmpty()) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${tips.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = palette.accent
                    )
                }
            }

            if (tips.isNotEmpty()) {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val currentTip = tips[page]
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = currentTip.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = currentTip.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (currentTip.actionLabel != null && currentTip.onAction != null) {
                                OutlinedButton(
                                    onClick = currentTip.onAction,
                                    border = BorderStroke(1.dp, palette.hairlineBorder),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = currentTip.actionLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = palette.accent
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.height(1.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsDetailDialog(
    section: StatsDetailSection,
    snapshot: BatterySnapshot,
    samples: List<BatterySample>,
    settings: AppSettings,
    onDismiss: () -> Unit
) {
    val palette = LocalNothingPalette.current
    val tempText = formatTemperature(snapshot.temperatureCelsius, settings.temperatureUnit)
    val voltageText = String.format(Locale.US, "%.2f V", snapshot.voltageVolts)
    val powerText = snapshot.powerWatts?.let { String.format(Locale.US, "%.1f W", it) } ?: "Not active"
    val currentText = snapshot.currentMa?.let { "$it mA" } ?: "Not active"

    val title: String
    val summary: String
    val rows: List<Pair<String, String>>
    val recommendations: List<String>
    var accuracyNote: String? = null

    when (section) {
        StatsDetailSection.OVERVIEW -> {
            title = "CHARGING & BATTERY STATUS"
            summary = if (snapshot.isCharging) {
                "Your phone is currently charging via ${snapshot.plugTypeLabel}."
            } else {
                "Your phone is running on battery power."
            }
            rows = buildList {
                add("STATUS" to snapshot.statusLabel)
                add("POWER SOURCE" to snapshot.plugTypeLabel)
                add("BATTERY LEVEL" to "${snapshot.level}%")
                add("VOLTAGE" to voltageText)
                snapshot.estimatedTimeRemaining?.let { add("ESTIMATED TIME" to it) }
            }
            recommendations = listOf(
                "For daily use, keeping charge between 20% and 80% reduces long-term battery aging.",
                "Avoid heavy gaming or video calls while charging to keep battery heat low.",
                "Use a certified charger and cable to maintain stable voltage."
            )
        }
        StatsDetailSection.HEALTH -> {
            title = "BATTERY HEALTH & CAPACITY"
            summary = "Compares your battery's measured usable capacity against its original factory design capacity."
            accuracyNote = "Battery Health % is estimated from your logged 10%+ charge or discharge sessions. Early readings may fluctuate until 3–5 sessions are recorded; enable Dual-Cell (2x) in Settings if health reads ~50% on fast-charging phones."
            rows = listOf(
                "CONDITION" to snapshot.healthLabel,
                "HEALTH SCORE" to (snapshot.healthPercent?.let { "$it%" } ?: "Calculating..."),
                "MEASURED CAPACITY" to (snapshot.estimatedFullCapacityMah?.let { "$it mAh" } ?: "Needs a 10%+ session"),
                "DESIGN CAPACITY" to "${snapshot.designCapacityMah} mAh",
                "CALIBRATION SESSIONS" to "${snapshot.sessionCount}"
            )
            recommendations = if (snapshot.healthPercent == null) {
                listOf(
                    "Keep Live Monitoring ON for at least one 10%+ charge or discharge session to calculate health.",
                    "Avoid letting the battery sit at 100% or 0% for long periods.",
                    "Keep the phone cool while charging—heat is the main cause of capacity wear."
                )
            } else {
                listOf(
                    "Charging between 20% and 80% helps slow down natural capacity degradation.",
                    "Use a cool, flat surface while fast charging to protect battery longevity.",
                    "Recalibrate naturally by letting a 10%+ session complete every few weeks."
                )
            }
        }
        StatsDetailSection.LIVE_DRAW -> {
            title = "CHARGING & DISCHARGING"
            accuracyNote = "Rate and ETA are estimated from recent logged samples and live current; brief power spikes or screen-on/off transitions can cause short-term fluctuations."
            summary = if (snapshot.isCharging) {
                "Shows real-time electrical power flowing into your battery from the ${snapshot.plugTypeLabel} source."
            } else {
                "Shows real-time electrical current and wattage being used by your phone."
            }
            val rateLabel = if (snapshot.isCharging) "CHARGING RATE" else "DISCHARGE RATE"
            val timeLabel = if (snapshot.isCharging) "TIME TO FULL" else "EST. TIME LEFT"
            rows = listOf(
                "POWER SOURCE" to snapshot.plugTypeLabel,
                "CURRENT" to currentText,
                "POWER" to powerText,
                "VOLTAGE" to voltageText,
                rateLabel to (snapshot.drainRatePercentPerHour?.let {
                    String.format(Locale.US, "%.1f%%/hr", it)
                } ?: if (snapshot.liveMonitoringActive) "Standby" else "Monitoring off"),
                timeLabel to (snapshot.estimatedTimeRemaining ?: if (snapshot.liveMonitoringActive) "Standby" else "Monitoring off")
            )
            recommendations = if (snapshot.isCharging) {
                listOf(
                    "Charging slows down naturally above 80% to protect the battery from excess heat.",
                    "If charging wattage is lower than expected, try a certified cable or check the port for lint.",
                    "Wired AC charging runs cooler and faster than wireless charging."
                )
            } else {
                listOf(
                    "Lowering screen brightness and switching off 5G when signal is weak reduces active draw.",
                    "If idle draw stays high, inspect background apps in the Usage tab.",
                    "Enabling Battery Saver below 20% limits background sync and extends remaining runtime."
                )
            }
        }
        StatsDetailSection.TEMPERATURE -> {
            title = "TEMPERATURE & CHEMISTRY"
            summary = "Lithium-ion batteries perform best between 15°C and 35°C (59°F – 95°F)."
            accuracyNote = "Battery temperature is read from your device's internal thermistor sensor. Readings can run slightly warmer during fast charging or heavy CPU/GPU load and may lag ambient air temperature by a few minutes."
            rows = listOf(
                "CURRENT TEMPERATURE" to tempText,
                "SAFE RANGE" to "15°C – 35°C (59°F – 95°F)",
                "BATTERY CHEMISTRY" to snapshot.technology
            )
            recommendations = listOf(
                "If temperature rises above 40°C (104°F), pause intensive apps and remove thick cases while charging.",
                "Never leave your phone in direct sunlight or inside a parked car.",
                "Very cold weather temporarily lowers battery voltage—warm the phone naturally before fast charging."
            )
        }
        StatsDetailSection.CYCLES_CAPACITY -> {
            title = "BATTERY CHARGE & DISCHARGE CYCLES"
            summary = "Combines Android's hardware cycle counter (when available) with cycles tracked from Battery Panda's logs."
            accuracyNote = "App-tracked cycles are calculated from discharge % recorded while Background Monitor is active. Only logged discharge segments are counted."
            val hwCycles = snapshot.cycleCount?.takeIf { it > 0 } ?: 0
            val combinedCycles = hwCycles.toFloat() + snapshot.trackedCycles
            rows = listOf(
                "COMBINED CYCLES" to String.format(Locale.US, "%.2f Cycles", combinedCycles),
                "HARDWARE CYCLES (ANDROID)" to (if (hwCycles > 0) "$hwCycles Cycles" else "Not reported / 0"),
                "APP-TRACKED CYCLES" to String.format(Locale.US, "%.2f Cycles", snapshot.trackedCycles),
                "TRACKED SESSIONS" to "${snapshot.sessionCount} (10%+ sessions)",
                "REMAINING CHARGE" to (snapshot.chargeCounterMah?.let { "$it mAh" } ?: "Unavailable")
            )
            recommendations = listOf(
                "Shallow top-ups (e.g., 30% to 80%) cause less wear than full 0% to 100% cycles.",
                "Combined cycles include hardware cycles plus discharge cycles recorded by Battery Panda.",
                "You can set a custom Design Capacity in Settings if your phone uses a dual-cell battery."
            )
        }
        StatsDetailSection.TREND -> {
            title = "SESSION TELEMETRY LOG"
            summary = "Shows live sensor readings recorded during your recent monitoring sessions."
            val minLevel = samples.minOfOrNull { it.level }
            val maxLevel = samples.maxOfOrNull { it.level }
            rows = listOf(
                "TOTAL LOGGED SAMPLES" to "${samples.size}",
                "LOGGED LEVEL RANGE" to if (minLevel != null && maxLevel != null) "$minLevel% – $maxLevel%" else "No data yet",
                "SAMPLING INTERVAL" to "${settings.samplingIntervalSec}s",
                "LATEST VOLTAGE" to voltageText,
                "LATEST TEMPERATURE" to tempText
            )
            recommendations = listOf(
                "Steep downward slopes indicate heavy screen, gaming, or background app activity.",
                "Check the Usage tab for a full day-by-day breakdown of app battery share.",
                "Adjust the sampling interval in Settings if you want finer or lighter logging."
            )
        }
    }

    val scrollState = rememberScrollState()
    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 640.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .drawWithContent {
                            drawContent()
                            if (scrollState.maxValue > 0) {
                                val viewportH = size.height
                                val totalH = viewportH + scrollState.maxValue.toFloat()
                                val thumbH = (viewportH * (viewportH / totalH)).coerceIn(28.dp.toPx(), viewportH * 0.65f)
                                val fraction = scrollState.value.toFloat() / scrollState.maxValue.toFloat()
                                val thumbY = fraction * (viewportH - thumbH)
                                val pillW = 3.dp.toPx()
                                val x = size.width - pillW
                                drawRoundRect(
                                    color = palette.dotInactive.copy(alpha = 0.5f),
                                    topLeft = Offset(x, 0f),
                                    size = Size(pillW, viewportH),
                                    cornerRadius = CornerRadius(pillW / 2f)
                                )
                                drawRoundRect(
                                    color = palette.accent,
                                    topLeft = Offset(x, thumbY),
                                    size = Size(pillW, thumbH),
                                    cornerRadius = CornerRadius(pillW / 2f)
                                )
                            }
                        }
                        .padding(end = if (scrollState.maxValue > 0) 10.dp else 0.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rows.forEach { (k, v) -> DetailRow(k, v) }
                        }
                    }

                    Text(
                        text = "RECOMMENDATIONS",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )

                    recommendations.forEach { rec ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.elevatedCard,
                            border = BorderStroke(1.dp, palette.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "• $rec",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    accuracyNote?.let { note ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.elevatedCard,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "ACCURACY NOTE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("CLOSE", fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
private fun NothingDotMatrixHeroCard(
    snapshot: BatterySnapshot,
    onClick: () -> Unit
) {
    val palette = LocalNothingPalette.current

    NothingCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${snapshot.statusLabel} // ${snapshot.plugTypeLabel}",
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
                val etaLine = buildString {
                    if (snapshot.isCharging) {
                        append(String.format(Locale.US, "VOLTAGE: %.2f V", snapshot.voltageVolts))
                        snapshot.powerWatts?.takeIf { snapshot.liveMonitoringActive }?.let {
                            append(String.format(Locale.US, " • %.1f W", it))
                        }
                        append("\n")
                    }
                    if (snapshot.liveMonitoringActive) {
                        val rate = snapshot.drainRatePercentPerHour?.let {
                            String.format(Locale.US, "%.1f%%/hr", it)
                        } ?: "Standby"
                        val eta = snapshot.estimatedTimeRemaining ?: "Standby"
                        val rateLabel = if (snapshot.isCharging) "CHARGING RATE" else "DISCHARGE RATE"
                        val etaLabel = if (snapshot.isCharging) "TIME TO FULL" else "TIME LEFT"
                        append("$rateLabel: $rate\n$etaLabel: $eta")
                    } else {
                        append("Tap for charging & battery details")
                    }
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

            // Nothing OS Dot-Matrix Animated Battery Display
            NothingDotMatrixBatteryWidget(
                level = snapshot.level,
                isCharging = snapshot.isCharging,
                accentColor = palette.accent,
                inactiveColor = palette.dotInactive,
                borderColor = palette.textPrimary.copy(alpha = 0.65f),
                modifier = Modifier.size(width = 86.dp, height = 118.dp)
            )
        }
    }
}

@Composable
private fun NothingDotMatrixBatteryWidget(
    level: Int,
    isCharging: Boolean,
    accentColor: Color,
    inactiveColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    val chargeGreen = Color(0xFF22C55E)
    val activeColor = if (isCharging) chargeGreen else accentColor

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Top terminal cap
        val capW = w * 0.36f
        val capH = h * 0.065f
        val bodyTop = capH + 3.dp.toPx()
        val bodyH = h - bodyTop

        drawRoundRect(
            color = borderColor,
            topLeft = Offset((w - capW) / 2f, 0f),
            size = Size(capW, capH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Outer Nothing-style capsule frame
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(0f, bodyTop),
            size = Size(w, bodyH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx(), 16.dp.toPx()),
            style = Stroke(width = 2.2.dp.toPx())
        )

        // 4x6 bold dot-matrix grid inside the battery body
        val cols = 4
        val rows = 6
        val padX = 10.dp.toPx()
        val padY = 10.dp.toPx()
        val gridW = w - padX * 2
        val gridH = bodyH - padY * 2
        val cellW = gridW / cols
        val cellH = gridH / rows
        val dotRadius = 4.3.dp.toPx()

        val litRows = ((level.coerceIn(0, 100) / 100f) * rows)
            .toInt()
            .coerceIn(if (level > 0) 1 else 0, rows)

        for (r in 0 until rows) {
            val rowFromBottom = rows - 1 - r
            val isLit = rowFromBottom < litRows
            val dotColor = if (isLit) activeColor else inactiveColor
            val cy = bodyTop + padY + (r + 0.5f) * cellH
            for (c in 0 until cols) {
                val cx = padX + (c + 0.5f) * cellW
                drawCircle(
                    color = dotColor,
                    radius = dotRadius,
                    center = Offset(cx, cy)
                )
            }
        }

        // Crisp geometric lightning bolt overlay when charging
        if (isCharging) {
            val cx = w / 2f
            val cy = bodyTop + bodyH / 2f
            val bolt = Path().apply {
                moveTo(cx + 3.dp.toPx(), cy - 16.dp.toPx())
                lineTo(cx - 10.dp.toPx(), cy + 2.dp.toPx())
                lineTo(cx - 1.dp.toPx(), cy + 2.dp.toPx())
                lineTo(cx - 4.dp.toPx(), cy + 16.dp.toPx())
                lineTo(cx + 10.dp.toPx(), cy - 2.dp.toPx())
                lineTo(cx + 1.dp.toPx(), cy - 2.dp.toPx())
                close()
            }
            drawPath(
                path = bolt,
                color = Color.Black.copy(alpha = 0.45f),
                style = Stroke(width = 3.2.dp.toPx())
            )
            drawPath(path = bolt, color = Color.White)
        }
    }
}

@Composable
private fun PandaFactsEasterEggDialog(onDismiss: () -> Unit) {
    val palette = LocalNothingPalette.current
    val dailyItems = remember {
        val allFacts = listOf(
            "Giant pandas spend around 10 to 16 hours a day munching on bamboo—eating up to 12–38 kg daily.",
            "Despite being classified as carnivores, 99% of a giant panda's diet consists of bamboo.",
            "Pandas have a 'pseudo-thumb'—an enlarged wrist bone that helps them grip bamboo stalks tightly.",
            "Newborn panda cubs are tiny: about the size of a stick of butter (roughly 100 grams), 1/900th their mother's weight.",
            "Giant pandas do not hibernate like other bears; instead, they move to lower, warmer elevations in winter.",
            "A group of pandas is playfully called an 'embarrassment' of pandas.",
            "Giant pandas are great climbers and can also swim comfortably.",
            "Unlike many bears, giant pandas have vertical slit pupils—similar to domestic cats—helping them see in dim forests.",
            "Panda cubs are born completely pink, blind, and hairless, developing their iconic black-and-white markings after a few weeks.",
            "Wild giant pandas live exclusively in the misty bamboo forests of central China's mountain ranges.",
            "Pandas have 42 teeth with extra-large molars and strong jaw muscles built specifically for crushing tough bamboo.",
            "Every giant panda's facial markings are slightly unique, almost like a natural fingerprint.",
            "Giant pandas can peel and eat a bamboo shoot in under 40 seconds.",
            "A giant panda's thick, wooly coat keeps it warm in damp, snowy mountain forests.",
            "Giant pandas communicate through 11 distinct vocalizations, including bleats, honks, and barks.",
            "Because bamboo is low in nutrients, pandas rest for several hours between meals to conserve energy."
        )
        val allPhotos = listOf(
            R.drawable.panda_photo_1,
            R.drawable.panda_photo_2,
            R.drawable.panda_photo_3,
            R.drawable.panda_photo_4
        )
        val cal = Calendar.getInstance()
        val daySeed = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
        val rng = Random(daySeed)
        val todaysFacts = allFacts.shuffled(rng).take(4)
        val todaysPhotos = allPhotos.shuffled(rng)
        todaysFacts.zip(todaysPhotos)
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { dailyItems.size })

    LaunchedEffect(dailyItems.size, pagerState.isScrollInProgress) {
        if (dailyItems.size > 1 && !pagerState.isScrollInProgress) {
            while (true) {
                delay(6_000L)
                val nextPage = (pagerState.currentPage + 1) % dailyItems.size
                pagerState.animateScrollToPage(
                    page = nextPage,
                    animationSpec = tween(durationMillis = 480)
                )
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PANDA FACTS",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${pagerState.currentPage + 1} / ${dailyItems.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = palette.accent
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))

                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val (fact, photoRes) = dailyItems[page]
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Image(
                                painter = painterResource(id = photoRes),
                                contentDescription = "Giant Panda",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                            )
                            Text(
                                text = fact,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("CLOSE", fontFamily = FontFamily.Monospace)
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
    valueMaxLines: Int = 1,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    NothingCard(
        modifier = modifier
            .heightIn(min = 122.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) {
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
                style = if (valueMaxLines > 1) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (dimmed) palette.textMuted else palette.textPrimary,
                maxLines = valueMaxLines,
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
    dailySummaries: List<AppUsageSummary>,
    selectedDayIndex: Int,
    samples: List<BatterySample>,
    monitoringActive: Boolean,
    onSelectDay: (Int) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit
) {
    val palette = LocalNothingPalette.current
    val context = LocalContext.current
    var selectedAppForOptions by remember { mutableStateOf<AppUsageItem?>(null) }
    var overviewExpanded by remember { mutableStateOf(false) }
    var timelineFilter by remember { mutableStateOf(0) } // 0 = All, 1 = Charging, 2 = Discharging

    val daySamples = remember(samples, summary.dateKey) {
        if (summary.dateKey.isBlank()) {
            samples
        } else {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            samples.filter { fmt.format(Date(it.timestampMillis)) == summary.dateKey }
        }
    }
    val (dayChargedPct, dayDischargedPct) = remember(daySamples) {
        var charged = 0
        var discharged = 0
        for (i in 1 until daySamples.size) {
            val diff = daySamples[i].level - daySamples[i - 1].level
            if (diff > 0) charged += diff else if (diff < 0) discharged += -diff
        }
        charged to discharged
    }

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
                        text = "Grant Usage Access in Android Settings to view daily Screen-On Time, app battery estimates, and data usage for the last 7 days.",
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
            val headerSuffix = if (summary.fullDateLabel.isNotBlank()) " // ${summary.fullDateLabel.uppercase()}" else ""
            NothingSectionHeader("DAILY BATTERY USAGE$headerSuffix")
        }

        if (dailySummaries.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(dailySummaries) { index, day ->
                        FilterChip(
                            selected = selectedDayIndex == index,
                            onClick = { onSelectDay(index) },
                            label = {
                                Text(
                                    text = day.dayLabel,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            )
                        )
                    }
                }
            }
        }

        // Merged Daily Overview Card (collapsed by default; dropdown arrow reveals interactive graph & details)
        item {
            val filteredSamples = remember(daySamples, timelineFilter) {
                when (timelineFilter) {
                    1 -> daySamples.filter { it.isCharging }
                    2 -> daySamples.filter { !it.isCharging }
                    else -> daySamples
                }
            }
            var inspectedSample by remember(filteredSamples) {
                mutableStateOf(filteredSamples.lastOrNull())
            }
            val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
            val totalBgTimeMs = remember(summary.apps) {
                summary.apps.sumOf { it.backgroundServiceTimeMs }
            }
            val totalRxBytes = remember(summary.apps) {
                summary.apps.sumOf { it.networkRxBytes }
            }
            val totalTxBytes = remember(summary.apps) {
                summary.apps.sumOf { it.networkTxBytes }
            }
            val minLevel = daySamples.minOfOrNull { it.level }
            val maxLevel = daySamples.maxOfOrNull { it.level }

            NothingCard(
                modifier = Modifier
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    .clickable { overviewExpanded = !overviewExpanded }
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (monitoringActive) {
                                    "BATTERY USAGE (${summary.dayLabel.uppercase()})"
                                } else {
                                    "SCREEN-ON (${summary.dayLabel.uppercase()})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.6.sp,
                                color = palette.textMuted
                            )
                            Text(
                                text = if (monitoringActive) {
                                    String.format(Locale.US, "~%.0f%% Est. Used", summary.totalEstimatedDrainPercent)
                                } else {
                                    formatDuration(summary.totalScreenOnTimeMs)
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = palette.accent)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (monitoringActive) Arrangement.SpaceBetween else Arrangement.spacedBy(32.dp)
                    ) {
                        if (monitoringActive) {
                            UsageSummaryStat("SCREEN-ON", formatDuration(summary.totalScreenOnTimeMs))
                        }
                        UsageSummaryStat("WAKE-UPS", "${summary.totalWakeups}")
                        UsageSummaryStat("DATA USED", formatBytes(summary.totalNetworkBytes))
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (daySamples.size >= 2) {
                                "+$dayChargedPct% charged • -$dayDischargedPct% used"
                            } else {
                                "Tap for detailed timeline & breakdown"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = if (daySamples.size >= 2) palette.accent else palette.textMuted
                        )
                        Icon(
                            imageVector = if (overviewExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (overviewExpanded) "Collapse details" else "Expand details",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (overviewExpanded) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("All", "Charging", "Discharging").forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = timelineFilter == idx,
                                    onClick = { timelineFilter = idx },
                                    label = {
                                        Text(
                                            text = label,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = palette.onAccent
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        val chartEmptyMsg = when {
                            selectedDayIndex > 0 -> "No battery samples recorded for this day."
                            timelineFilter == 1 -> "No charging samples recorded yet today."
                            timelineFilter == 2 -> "No discharging samples recorded yet today."
                            !monitoringActive -> "Turn on Background Monitor to record today's timeline."
                            else -> "Collecting samples — check back in a few minutes."
                        }
                        BatteryChart(
                            samples = filteredSamples,
                            interactive = true,
                            emptyMessage = chartEmptyMsg,
                            onSelectSample = { inspectedSample = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        )

                        inspectedSample?.let { sample ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.elevatedCard,
                                border = BorderStroke(1.dp, palette.hairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "POINT AT ${timeFmt.format(Date(sample.timestampMillis))} • Tap or drag graph",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = palette.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    DetailRow(
                                        "LEVEL & STATE",
                                        "${sample.level}% (${if (sample.isCharging) "Charging" else "Discharging"})"
                                    )
                                    DetailRow(
                                        "CURRENT & VOLTAGE",
                                        "${sample.currentMa} mA • ${String.format(Locale.US, "%.2f V", sample.voltageVolts)}"
                                    )
                                    DetailRow(
                                        "TEMPERATURE",
                                        String.format(Locale.US, "%.1f°C", sample.temperatureCelsius)
                                    )
                                }
                            }
                        }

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
                                DetailRow("SCREEN-ON TIME", formatDuration(summary.totalScreenOnTimeMs))
                                DetailRow("BACKGROUND ACTIVITY", formatDuration(totalBgTimeMs))
                                DetailRow("WAKE-UPS", "${summary.totalWakeups}")
                                DetailRow("DATA DOWNLOADED", formatBytes(totalRxBytes))
                                DetailRow("DATA UPLOADED", formatBytes(totalTxBytes))
                                DetailRow(
                                    "EST. BATTERY USED",
                                    if (monitoringActive) {
                                        String.format(
                                            Locale.US,
                                            "~%.1f%% (~%d mAh)",
                                            summary.totalEstimatedDrainPercent,
                                            summary.totalEstimatedDrainMah.toInt()
                                        )
                                    } else {
                                        "Monitoring off"
                                    }
                                )
                                DetailRow("TOTAL CHARGED", "+$dayChargedPct%")
                                DetailRow("TOTAL DISCHARGED", "-$dayDischargedPct%")
                                if (minLevel != null && maxLevel != null) {
                                    DetailRow("BATTERY RANGE", "$minLevel% – $maxLevel%")
                                }
                            }
                        }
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
                    text = "No app activity recorded for ${summary.dayLabel.lowercase()}.",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            items(summary.apps, key = { "${summary.dateKey}_${it.packageName}" }) { item ->
                NothingAppUsageRow(
                    item = item,
                    showLiveDrain = monitoringActive,
                    onOpenBatteryOptions = { selectedAppForOptions = item }
                )
            }
        }
    }

    selectedAppForOptions?.let { appItem ->
        AppBatteryOptionsDialog(
            item = appItem,
            onOpenAppSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", appItem.packageName, null)
                )
                runCatching { context.startActivity(intent) }
            },
            onDismiss = { selectedAppForOptions = null }
        )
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
private fun NothingAppUsageRow(
    item: AppUsageItem,
    showLiveDrain: Boolean,
    onOpenBatteryOptions: () -> Unit
) {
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
                        val pctText = String.format(Locale.US, "%.1f%%", item.estimatedDrainPercent)
                        Text(
                            text = if (showLiveDrain) {
                                "${formatDuration(item.foregroundTimeMs)} • ~$pctText"
                            } else {
                                formatDuration(item.foregroundTimeMs)
                            },
                            style = MaterialTheme.typography.labelMedium,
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
                            "${item.wakeupCount} wake-ups • ${formatBytes(item.totalNetworkBytes)} • ~${item.estimatedDrainMah.toInt()} mAh"
                        } else {
                            "${item.wakeupCount} wake-ups • ${formatBytes(item.totalNetworkBytes)} • ${String.format(Locale.US, "%.0f%%", item.usageSharePercent)} screen"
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
                        DetailRow("WAKE-UPS", "${item.wakeupCount}")
                        DetailRow("DATA DOWNLOADED", formatBytes(item.networkRxBytes))
                        DetailRow("DATA UPLOADED", formatBytes(item.networkTxBytes))
                        DetailRow("BACKGROUND ACTIVITY", formatDuration(item.backgroundServiceTimeMs))
                        DetailRow("SCREEN TIME SHARE", String.format(Locale.US, "%.1f%%", item.usageSharePercent))
                        DetailRow(
                            "EST. BATTERY USED",
                            String.format(Locale.US, "~%.1f%% (~%d mAh)", item.estimatedDrainPercent, item.estimatedDrainMah.toInt())
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenBatteryOptions,
                    border = BorderStroke(1.dp, palette.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "BATTERY OPTIONS & TIPS",
                        fontFamily = FontFamily.Monospace,
                        color = palette.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun AppBatteryOptionsDialog(
    item: AppUsageItem,
    onOpenAppSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNothingPalette.current
    val tips = buildList {
        if (item.backgroundServiceTimeMs >= 10 * 60_000L) {
            add("This app ran in the background for ${formatDuration(item.backgroundServiceTimeMs)}. Open App Settings → Battery and set it to Restricted to stop unnecessary background drain.")
        } else {
            add("In App Settings → Battery, choose 'Optimized' or 'Restricted' if you don't need instant background notifications from ${item.appName}.")
        }
        if (item.totalNetworkBytes >= 50L * 1024L * 1024L) {
            add("High data activity (${formatBytes(item.totalNetworkBytes)}) keeps the Wi-Fi/cellular radio active. Disabling background data can save power.")
        }
        if (item.foregroundTimeMs >= 45 * 60_000L) {
            add("High screen time (${formatDuration(item.foregroundTimeMs)}). Enabling dark theme inside ${item.appName} or lowering video/refresh quality helps reduce screen power.")
        }
        if (item.wakeupCount >= 20) {
            add("Opened ${item.wakeupCount} times. Turning off non-essential notifications reduces screen wakeups.")
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 560.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DrawableIcon(
                        drawable = item.icon,
                        contentDescription = item.appName,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = item.appName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${formatDuration(item.foregroundTimeMs)} screen • ~${String.format(Locale.US, "%.1f", item.estimatedDrainPercent)}% battery",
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "WAYS TO SAVE BATTERY",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = palette.textMuted
                    )
                    tips.forEach { tip ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.elevatedCard,
                            border = BorderStroke(1.dp, palette.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "• $tip",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onOpenAppSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("OPEN APP BATTERY SETTINGS", fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, palette.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("CLOSE", fontFamily = FontFamily.Monospace, color = palette.textPrimary)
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
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = palette.textMuted,
            maxLines = 1,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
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
                    SetupStepCard(
                        step = "03",
                        title = "ALERTS & DUAL-CELL BATTERIES",
                        description = "Charge Alarm (90%) and Thermal Warning (42°C) are ON by default. If your phone uses a 2-cell fast-charging battery and readings look halved, enable Dual-Cell Battery in Settings.",
                        actionLabel = null,
                        completed = false,
                        onAction = {}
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
private fun DeviceSpecsTab(
    snapshot: BatterySnapshot,
    settings: AppSettings
) {
    val palette = LocalNothingPalette.current
    val context = LocalContext.current

    val hardware = remember(context, snapshot.designCapacityMah, snapshot.technology) {
        val brand = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val friendlyModel = com.phoneconnect.batterymonitor.data.DeviceCatalog.lookupModelName(context, brand, Build.MODEL)
        val dualCellHint = com.phoneconnect.batterymonitor.data.DeviceCatalog.lookupDualCellHint(Build.MODEL, friendlyModel)
        val deviceNickname = runCatching {
            Settings.Global.getString(context.contentResolver, "device_name")
        }.getOrNull()?.takeIf { it.isNotBlank() }

        val rawSoc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != "unknown" } ?: Build.HARDWARE
        } else {
            Build.HARDWARE
        }
        val cores = Runtime.getRuntime().availableProcessors()
        val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"
        val gpuName = readGpuRenderer()

        val ramInfo = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            val usableGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
            val availGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)
            val usedGb = (usableGb - availGb).coerceAtLeast(0.0)
            val fraction = (usedGb / usableGb.coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f)
            val advertised = readAdvertisedRamGb(context)
            listOf(
                "$advertised (${String.format(Locale.US, "%.1f GB usable", usableGb)})",
                String.format(Locale.US, "%.1f / %.1f GB active", usedGb, usableGb),
                String.format(Locale.US, "%.1f GB free", availGb),
                fraction.toString()
            )
        }.getOrDefault(listOf("Unavailable", "Unavailable", "", "0"))

        val displayPair = runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val metrics = context.resources.displayMetrics
            val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.currentWindowMetrics.bounds
                bounds.width() to bounds.height()
            } else {
                metrics.widthPixels to metrics.heightPixels
            }
            @Suppress("DEPRECATION")
            val refreshHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display.refreshRate.toInt()
            } else {
                wm.defaultDisplay?.refreshRate?.toInt() ?: 60
            }
            "${w}×${h}" to "${refreshHz} Hz"
        }.getOrDefault("Unavailable" to "")

        val storageInfo = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val usableGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
            val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
            val usedGb = (usableGb - freeGb).coerceAtLeast(0.0)
            val fraction = (usedGb / usableGb.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
            val advertised = readAdvertisedStorageLabel(context, stat.totalBytes)
            listOf(
                "$advertised (${String.format(Locale.US, "%.0f GB usable", usableGb)})",
                String.format(Locale.US, "%.0f / %.0f GB", usedGb, usableGb),
                String.format(Locale.US, "%.0f GB free", freeGb),
                fraction.toString()
            )
        }.getOrDefault(listOf("Unavailable", "Unavailable", "", "0"))

        val securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Build.VERSION.SECURITY_PATCH.isNotBlank()) {
            Build.VERSION.SECURITY_PATCH
        } else {
            "N/A"
        }

        object {
            val model = friendlyModel
            val nickname = deviceNickname
            val modelCode = Build.MODEL
            val osLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
            val patch = securityPatch
            val soc = com.phoneconnect.batterymonitor.data.DeviceCatalog.lookupSocName(context, rawSoc)
            val cpuSub = "$cores Cores • $arch"
            val dualCellHintText = dualCellHint?.note
            val gpu = gpuName
            val ramSpec = ramInfo[0]
            val ramUsed = ramInfo[1]
            val ramFree = ramInfo[2]
            val ramFraction = ramInfo[3].toFloatOrNull() ?: 0f
            val display = displayPair.first
            val displaySub = displayPair.second
            val storageSpec = storageInfo[0]
            val storageUsed = storageInfo[1]
            val storageFree = storageInfo[2]
            val storageFraction = storageInfo[3].toFloatOrNull() ?: 0f
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NothingSectionHeader("DEVICE // IDENTITY")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = hardware.nickname?.uppercase() ?: hardware.modelCode,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = palette.accent
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = hardware.model,
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.elevatedCard,
                            border = BorderStroke(1.dp, palette.hairlineBorder)
                        ) {
                            Text(
                                text = hardware.modelCode,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    DetailRow("OS VERSION", hardware.osLabel)
                    Spacer(modifier = Modifier.height(6.dp))
                    DetailRow("SECURITY PATCH", hardware.patch)
                }
            }
        }

        item {
            NothingSectionHeader("HARDWARE // MATRIX")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NothingMetricTile(
                        icon = Icons.Rounded.Bolt,
                        label = "PROCESSOR",
                        value = hardware.soc.removePrefix("Qualcomm ").removePrefix("Samsung "),
                        detail = hardware.cpuSub,
                        valueMaxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    NothingMetricTile(
                        icon = Icons.Rounded.Tune,
                        label = "GRAPHICS",
                        value = hardware.gpu,
                        detail = "OpenGL ES",
                        valueMaxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NothingMetricTile(
                        icon = Icons.Rounded.PhoneAndroid,
                        label = "DISPLAY",
                        value = hardware.display,
                        detail = hardware.displaySub,
                        valueMaxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    NothingMetricTile(
                        icon = Icons.Rounded.BatteryFull,
                        label = "BATTERY",
                        value = "${snapshot.designCapacityMah} mAh",
                        detail = if (settings.dualCellBattery) "${snapshot.technology} • Dual-Cell" else snapshot.technology,
                        valueMaxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            NothingSectionHeader("STORAGE // MEMORY")
        }

        item {
            NothingCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "INTERNAL STORAGE",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted
                        )
                        Text(
                            text = hardware.storageFree,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = palette.accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { hardware.storageFraction },
                        color = palette.accent,
                        trackColor = palette.dotInactive,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    DetailRow("CAPACITY", hardware.storageSpec)
                    DetailRow("USED", hardware.storageUsed)
                    HorizontalDivider(
                        color = palette.hairlineBorder,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MEMORY (RAM)",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted
                        )
                        Text(
                            text = hardware.ramFree,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = palette.accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { hardware.ramFraction },
                        color = palette.accent,
                        trackColor = palette.dotInactive,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    DetailRow("CAPACITY", hardware.ramSpec)
                    DetailRow("ACTIVE", hardware.ramUsed)
                }
            }
        }

        item {
            NothingCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ACCURACY NOTE",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )
                    Text(
                        text = buildString {
                            append("In order to maintain Battery Panda's 100% offline policy with zero internet permissions, hardware specs are read live from Android system APIs and device/chip codes are translated using a bundled offline catalog. Newly released devices not yet in the offline catalog fall back to their raw system model or chip code.")
                            if (hardware.dualCellHintText != null && !settings.dualCellBattery) {
                                append("\n\nTip: ${hardware.dualCellHintText} Enable Dual-Cell (2x) in Settings if battery capacity reads ~50%.")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}

private fun readAdvertisedRamGb(context: Context): String {
    return runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val rawGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        // Kernel MemTotal excludes hardware-reserved memory, so pick the smallest tier >= usable RAM.
        val advertisedGb = listOf(2, 3, 4, 6, 8, 12, 16, 18, 24, 32).firstOrNull {
            it >= rawGb
        } ?: rawGb.toInt().coerceAtLeast(1)
        "$advertisedGb GB"
    }.getOrDefault("Unavailable")
}

private fun readAdvertisedStorageLabel(context: Context, fallbackDataTotalBytes: Long): String {
    return runCatching {
        val rawTotalBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
                ssm.getTotalBytes(StorageManager.UUID_DEFAULT)
            }.getOrDefault(fallbackDataTotalBytes)
        } else {
            fallbackDataTotalBytes
        }.coerceAtLeast(fallbackDataTotalBytes)
        val binaryGiB = rawTotalBytes / (1024.0 * 1024.0 * 1024.0)
        val tierGb = listOf(16, 32, 64, 128, 256, 512, 1024, 2048).firstOrNull {
            it >= binaryGiB * 0.96
        } ?: binaryGiB.toInt().coerceAtLeast(16)
        when (tierGb) {
            1024 -> "1 TB"
            2048 -> "2 TB"
            else -> "$tierGb GB"
        }
    }.getOrDefault("Unavailable")
}

private fun readDisplaySummary(context: Context): String {
    return runCatching {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = context.resources.displayMetrics
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            metrics.widthPixels to metrics.heightPixels
        }
        @Suppress("DEPRECATION")
        val refreshHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display.refreshRate.toInt()
        } else {
            wm.defaultDisplay?.refreshRate?.toInt() ?: 60
        }
        "${w}x${h} • ${refreshHz} Hz"
    }.getOrDefault("Unavailable")
}

private fun readGpuRenderer(): String {
    return runCatching {
        val egl = EGLContext.getEGL() as EGL10
        val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        egl.eglInitialize(display, version)
        val configSpec = intArrayOf(
            EGL10.EGL_RENDERABLE_TYPE, 4,
            EGL10.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        egl.eglChooseConfig(display, configSpec, configs, 1, numConfig)
        val config = configs[0] ?: return@runCatching "Unknown"
        val contextAttribs = intArrayOf(0x3098, 2, EGL10.EGL_NONE)
        val eglContext = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, contextAttribs)
        val surfaceAttribs = intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE)
        val surface = egl.eglCreatePbufferSurface(display, config, surfaceAttribs)
        egl.eglMakeCurrent(display, surface, surface, eglContext)
        val renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() } ?: "Unknown"
        egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
        egl.eglDestroySurface(display, surface)
        egl.eglDestroyContext(display, eglContext)
        egl.eglTerminate(display)
        renderer
    }.getOrDefault("Unknown")
}

private fun friendlyModelName(brand: String, model: String): String {
    val upper = model.uppercase(Locale.US)
    val known = when {
        upper.startsWith("SM-S911") -> "Samsung Galaxy S23"
        upper.startsWith("SM-S916") -> "Samsung Galaxy S23+"
        upper.startsWith("SM-S918") -> "Samsung Galaxy S23 Ultra"
        upper.startsWith("SM-S921") -> "Samsung Galaxy S24"
        upper.startsWith("SM-S926") -> "Samsung Galaxy S24+"
        upper.startsWith("SM-S928") -> "Samsung Galaxy S24 Ultra"
        upper.startsWith("SM-S931") -> "Samsung Galaxy S25"
        upper.startsWith("SM-S936") -> "Samsung Galaxy S25+"
        upper.startsWith("SM-S938") -> "Samsung Galaxy S25 Ultra"
        upper.startsWith("SM-S901") -> "Samsung Galaxy S22"
        upper.startsWith("SM-S906") -> "Samsung Galaxy S22+"
        upper.startsWith("SM-S908") -> "Samsung Galaxy S22 Ultra"
        else -> null
    }
    return when {
        known != null -> known
        model.startsWith(brand, ignoreCase = true) -> model
        else -> "$brand $model"
    }
}

private fun friendlySocName(rawSoc: String): String {
    val code = rawSoc.uppercase(Locale.US)
    return when {
        code.contains("SM8750") -> "Qualcomm Snapdragon 8 Elite"
        code.contains("SM8650") -> "Qualcomm Snapdragon 8 Gen 3"
        code.contains("SM8635") -> "Qualcomm Snapdragon 8s Gen 3"
        code.contains("SM8550") -> "Qualcomm Snapdragon 8 Gen 2"
        code.contains("SM8475") -> "Qualcomm Snapdragon 8+ Gen 1"
        code.contains("SM8450") -> "Qualcomm Snapdragon 8 Gen 1"
        code.contains("SM8350") -> "Qualcomm Snapdragon 888"
        code.contains("SM8250") -> "Qualcomm Snapdragon 865"
        code.contains("SM7675") -> "Qualcomm Snapdragon 7+ Gen 3"
        code.contains("SM7635") -> "Qualcomm Snapdragon 7s Gen 3"
        code.contains("SM7550") -> "Qualcomm Snapdragon 7 Gen 3"
        code.contains("SM7475") -> "Qualcomm Snapdragon 7+ Gen 2"
        code.contains("SM6450") -> "Qualcomm Snapdragon 6 Gen 1"
        code.contains("MT6991") -> "MediaTek Dimensity 9400"
        code.contains("MT6989") -> "MediaTek Dimensity 9300"
        code.contains("MT6985") -> "MediaTek Dimensity 9200"
        code.contains("MT6897") -> "MediaTek Dimensity 8300"
        code.contains("MT6895") -> "MediaTek Dimensity 8100"
        code.contains("MT6877") -> "MediaTek Dimensity 1080"
        code.contains("S5E9945") -> "Samsung Exynos 2400"
        code.contains("S5E9935") -> "Samsung Exynos 2300"
        code.contains("S5E9925") -> "Samsung Exynos 2200"
        code.contains("S5E8845") -> "Samsung Exynos 1480"
        code.contains("S5E8835") -> "Samsung Exynos 1380"
        code.contains("GS101") -> "Google Tensor"
        code.contains("GS201") -> "Google Tensor G2"
        code.contains("ZUMA PRO") -> "Google Tensor G4"
        code.contains("ZUMA") -> "Google Tensor G3"
        else -> rawSoc
    }
}

@Composable
private fun BatteryChart(
    samples: List<BatterySample>,
    interactive: Boolean = false,
    emptyMessage: String = "Collecting samples — check back in a few minutes.",
    onSelectSample: ((BatterySample) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    val dischargeColor = Color(0xFFEF4444)
    val chargeColor = Color(0xFF22C55E)
    val gridColor = palette.hairlineBorder
    var selectedIndex by remember(samples) { mutableStateOf<Int?>(null) }

    if (samples.size < 2) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = palette.textMuted,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val firstSample = samples.first()
    val midSample = samples[samples.size / 2]
    val lastSample = samples.last()
    val delta = lastSample.level - firstSample.level
    val deltaSign = if (delta > 0) "+" else ""

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${firstSample.level}% -> ${lastSample.level}% ($deltaSign$delta%)",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dischargeColor)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Used",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(chargeColor)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Charged",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("100%", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted)
                Text("50%", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted)
                Text("0%", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted)
            }

            Spacer(modifier = Modifier.width(6.dp))

            val interactionModifier = if (interactive) {
                Modifier
                    .pointerInput(samples) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width.coerceAtLeast(1)) * (samples.size - 1))
                                .toInt()
                                .coerceIn(0, samples.lastIndex)
                            selectedIndex = idx
                            onSelectSample?.invoke(samples[idx])
                        }
                    }
                    .pointerInput(samples) {
                        detectHorizontalDragGestures { change, _ ->
                            val idx = ((change.position.x / size.width.coerceAtLeast(1)) * (samples.size - 1))
                                .toInt()
                                .coerceIn(0, samples.lastIndex)
                            selectedIndex = idx
                            onSelectSample?.invoke(samples[idx])
                        }
                    }
            } else {
                Modifier
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
                    .then(interactionModifier)
            ) {
                val width = size.width
                val height = size.height

                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = height * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val stepX = width / (samples.size - 1).coerceAtLeast(1)
                val fillPath = Path()

                samples.forEachIndexed { index, sample ->
                    val x = index * stepX
                    val y = height - (sample.level.coerceIn(0, 100) / 100f) * height
                    if (index == 0) {
                        fillPath.moveTo(x, height)
                        fillPath.lineTo(x, y)
                    } else {
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(width, height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            dischargeColor.copy(alpha = 0.20f),
                            Color.Transparent
                        )
                    )
                )

                for (i in 1 until samples.size) {
                    val prev = samples[i - 1]
                    val curr = samples[i]
                    val x1 = (i - 1) * stepX
                    val y1 = height - (prev.level.coerceIn(0, 100) / 100f) * height
                    val x2 = i * stepX
                    val y2 = height - (curr.level.coerceIn(0, 100) / 100f) * height
                    val segColor = if (curr.isCharging) chargeColor else dischargeColor
                    drawLine(
                        color = segColor,
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                selectedIndex?.takeIf { it in samples.indices }?.let { idx ->
                    val sel = samples[idx]
                    val sx = idx * stepX
                    val sy = height - (sel.level.coerceIn(0, 100) / 100f) * height
                    val dotColor = if (sel.isCharging) chargeColor else dischargeColor
                    drawLine(
                        color = palette.textMuted.copy(alpha = 0.5f),
                        start = Offset(sx, 0f),
                        end = Offset(sx, height),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(
                        color = dotColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(sx, sy)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 30.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = timeFmt.format(Date(firstSample.timestampMillis)),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.textMuted
            )
            Text(
                text = timeFmt.format(Date(midSample.timestampMillis)),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.textMuted
            )
            Text(
                text = timeFmt.format(Date(lastSample.timestampMillis)),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.textMuted
            )
        }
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
