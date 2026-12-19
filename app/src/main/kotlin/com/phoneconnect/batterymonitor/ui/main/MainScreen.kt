package com.phoneconnect.batterymonitor.ui.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import android.net.Uri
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
import androidx.compose.ui.text.style.TextAlign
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
                            onOpenSettings = { navigateToTab(2) },
                            onOpenUsage = { navigateToTab(1) }
                        )

                        1 -> BatteryUsageTab(
                            hasUsageAccess = uiState.hasUsageAccess,
                            isLoading = uiState.isLoadingUsage,
                            summary = uiState.usageSummary,
                            dailySummaries = uiState.dailyUsageSummaries,
                            selectedDayIndex = uiState.selectedUsageDayIndex,
                            monitoringActive = uiState.settings.monitoringEnabled,
                            onSelectDay = viewModel::selectUsageDay,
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
            NothingSectionHeader("BATTERY OVERVIEW")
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
            } ?: "Needs >=10% session (${snapshot.sessionCount} done)"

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
                        label = if (snapshot.isCharging) "LIVE CHARGE" else "LIVE DRAW",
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
                    NothingMetricTile(
                        icon = Icons.Rounded.Replay,
                        label = "BATTERY CYCLES",
                        value = snapshot.cycleCount?.let { "$it Cycles" } ?: "Not reported",
                        detail = "${snapshot.sessionCount} tracked sessions",
                        onClick = { activeDetailSection = StatsDetailSection.CYCLES_CAPACITY },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Real-time Battery Tips
        item {
            RealtimeSuggestionsCard(tips = tips)
        }

        // Live Trend Chart (clickable for details & recommendations)
        item {
            NothingCard(
                modifier = Modifier.clickable { activeDetailSection = StatsDetailSection.TREND }
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BATTERY LEVEL TREND",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (monitoringOn) "${samples.size} Points" else "Disabled",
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
                                text = "Enable ON (top-right) to record battery trend.",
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
    val tips = mutableListOf<RealtimeTip>()

    val aodEnabled = runCatching {
        Settings.Secure.getInt(context.contentResolver, "doze_always_on", 0) == 1
    }.getOrDefault(false)
    if (aodEnabled) {
        tips.add(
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
        tips.add(
            RealtimeTip(
                title = "High Manual Screen Brightness",
                description = "Your screen brightness is set high manually. Turning on Adaptive Brightness saves power indoors.",
                actionLabel = "Display Settings",
                onAction = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
                }
            )
        )
    }

    if (snapshot.temperatureCelsius >= 38f) {
        tips.add(
            RealtimeTip(
                title = "Battery is Running Warm",
                description = "Heat speeds up long-term battery wear. Remove thick cases while charging and avoid heavy gaming until it cools down."
            )
        )
    }

    if (snapshot.isCharging && snapshot.level >= 85) {
        tips.add(
            RealtimeTip(
                title = "Near Full Charge (${snapshot.level}%)",
                description = "Unplugging around 80%–90% for daily use reduces chemical stress and helps preserve battery capacity over time."
            )
        )
    } else if (!snapshot.isCharging && snapshot.level <= 20) {
        tips.add(
            RealtimeTip(
                title = "Low Battery (${snapshot.level}%)",
                description = "Consider turning on Battery Saver or plugging in soon—avoid letting lithium batteries drain to 0% regularly.",
                actionLabel = "Battery Saver",
                onAction = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
                }
            )
        )
    }

    val rate = snapshot.drainRatePercentPerHour
    if (!snapshot.isCharging && rate != null && rate >= 15f) {
        tips.add(
            RealtimeTip(
                title = "Higher-Than-Usual Drain (${String.format(Locale.US, "%.1f", rate)}%/hr)",
                description = "Something is using power quickly right now. Check the Usage tab to spot active or background apps.",
                actionLabel = "View Usage",
                onAction = onOpenUsage
            )
        )
    }

    if (tips.isEmpty()) {
        tips.add(
            RealtimeTip(
                title = "Battery Conditions Look Healthy",
                description = "Temperature and charge levels are in a healthy range. Use Dark Mode on OLED screens and limit background activity for unused apps."
            )
        )
    }

    return tips.take(3)
}

@Composable
private fun RealtimeSuggestionsCard(tips: List<RealtimeTip>) {
    val palette = LocalNothingPalette.current
    NothingCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    text = "BATTERY RECOMMENDATIONS",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            tips.forEach { tip ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevatedCard,
                    border = BorderStroke(1.dp, palette.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = tip.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tip.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        if (tip.actionLabel != null && tip.onAction != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = tip.onAction,
                                border = BorderStroke(1.dp, palette.hairlineBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = tip.actionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.accent
                                )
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
            rows = listOf(
                "CONDITION" to snapshot.healthLabel,
                "HEALTH SCORE" to (snapshot.healthPercent?.let { "$it%" } ?: "Calculating..."),
                "MEASURED CAPACITY" to (snapshot.estimatedFullCapacityMah?.let { "$it mAh" } ?: "Needs >=10% session"),
                "DESIGN CAPACITY" to "${snapshot.designCapacityMah} mAh",
                "CALIBRATION SESSIONS" to "${snapshot.sessionCount}"
            )
            recommendations = listOf(
                "Complete a 10%+ charge or discharge session with monitoring ON to refine your health score.",
                "Heat is the #1 cause of capacity loss—keep the phone cool during fast charging.",
                "Avoid leaving the phone at 100% or 0% for long periods."
            )
        }
        StatsDetailSection.LIVE_DRAW -> {
            title = "LIVE DRAW & CHARGE"
            summary = if (snapshot.isCharging) {
                "Positive power shows energy flowing into your battery from the ${snapshot.plugTypeLabel} source."
            } else {
                "Shows real-time electrical current and wattage being used by your phone."
            }
            rows = listOf(
                "POWER SOURCE" to snapshot.plugTypeLabel,
                "CURRENT" to currentText,
                "POWER" to powerText,
                "VOLTAGE" to voltageText,
                "DRAIN / CHARGE RATE" to (snapshot.drainRatePercentPerHour?.let {
                    String.format(Locale.US, "%.1f%%/hr", it)
                } ?: "Calculating...")
            )
            recommendations = listOf(
                "Lower screen brightness and refresh rate if live draw stays high while idle.",
                "If charging wattage is lower than expected, check for debris in the USB port or try another cable.",
                "Wireless charging generates more heat than wired AC charging—use wired charging when in a hurry."
            )
        }
        StatsDetailSection.TEMPERATURE -> {
            title = "TEMPERATURE & CHEMISTRY"
            summary = "Lithium-ion batteries perform best between 15°C and 35°C (59°F – 95°F)."
            rows = listOf(
                "CURRENT TEMPERATURE" to tempText,
                "SAFE RANGE" to "15°C – 35°C (59°F – 95°F)",
                "CHEMISTRY" to snapshot.technology
            )
            recommendations = listOf(
                "If temperature rises above 40°C (104°F), pause intensive apps and remove thick cases while charging.",
                "Never leave your phone in direct sunlight or a hot car.",
                "Very cold temperatures temporarily reduce battery voltage and runtime."
            )
        }
        StatsDetailSection.CYCLES_CAPACITY -> {
            title = "BATTERY CHARGE & DISCHARGE CYCLES"
            summary = "One charge cycle equals using 100% of your battery's capacity across one or more sessions (for example, 50% twice)."
            rows = listOf(
                "CHARGE CYCLES" to (snapshot.cycleCount?.let { "$it Cycles" } ?: "Not reported by device"),
                "TRACKED SESSIONS" to "${snapshot.sessionCount} (10%+ segments)",
                "REMAINING CHARGE" to (snapshot.chargeCounterMah?.let { "$it mAh" } ?: "Unavailable")
            )
            recommendations = listOf(
                "Shallow top-ups (e.g. 30% to 80%) cause less wear than full 0% to 100% cycles.",
                "If your device doesn't report cycle count, track health percentage over time instead.",
                "You can set a custom Design Capacity in Settings if your phone has a dual-cell battery."
            )
        }
        StatsDetailSection.TREND -> {
            title = "BATTERY LEVEL TREND"
            summary = "Tracks your battery percentage over recent recorded samples."
            val minLevel = samples.minOfOrNull { it.level }
            val maxLevel = samples.maxOfOrNull { it.level }
            rows = listOf(
                "RECORDED POINTS" to "${samples.size}",
                "LEVEL RANGE" to if (minLevel != null && maxLevel != null) "$minLevel% – $maxLevel%" else "No data yet",
                "SAMPLING INTERVAL" to "${settings.samplingIntervalSec}s"
            )
            recommendations = listOf(
                "Steep downward slopes indicate heavy screen, gaming, or background app activity.",
                "Check the Usage tab to see which apps contributed most to daily battery use.",
                "Adjust the sampling interval in Settings if you want finer or lighter logging."
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 560.dp)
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
                        .verticalScroll(rememberScrollState()),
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
                        } ?: "Pending"
                        val eta = snapshot.estimatedTimeRemaining ?: "Pending"
                        append("RATE: $rate\nETA: $eta")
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

            // 120dp Dot-Matrix + Inner Health Ring with Icon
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    NothingCard(
        modifier = modifier
            .heightIn(min = 122.dp)
            .clickable(onClick = onClick)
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
    dailySummaries: List<AppUsageSummary>,
    selectedDayIndex: Int,
    monitoringActive: Boolean,
    onSelectDay: (Int) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit
) {
    val palette = LocalNothingPalette.current
    val context = LocalContext.current
    var selectedAppForOptions by remember { mutableStateOf<AppUsageItem?>(null) }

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
                                text = "SCREEN-ON TIME (${summary.dayLabel.uppercase()})",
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
                        UsageSummaryStat("WAKE-UPS", "${summary.totalWakeups}")
                        UsageSummaryStat("DATA USED", formatBytes(summary.totalNetworkBytes))
                        UsageSummaryStat(
                            "EST. BATTERY",
                            if (monitoringActive) {
                                String.format(Locale.US, "~%.0f%%", summary.totalEstimatedDrainPercent)
                            } else {
                                "OFF"
                            }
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
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = palette.textMuted,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End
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
