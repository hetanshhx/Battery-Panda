package com.phoneconnect.batterymonitor.ui.main

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.phoneconnect.batterymonitor.data.AppSettings
import com.phoneconnect.batterymonitor.data.NothingColorProfile
import com.phoneconnect.batterymonitor.data.TemperatureUnit
import com.phoneconnect.batterymonitor.data.ThemeMode
import com.phoneconnect.batterymonitor.ui.theme.LocalNothingPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTab(
    settings: AppSettings,
    detectedDesignCapacityMah: Int,
    sampleCount: Int,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetColorProfile: (NothingColorProfile) -> Unit,
    onRestartForIcon: (NothingColorProfile) -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onSetSamplingInterval: (Int) -> Unit,
    onSetStartOnBoot: (Boolean) -> Unit,
    onSetTemperatureUnit: (TemperatureUnit) -> Unit,
    onSetDesignCapacityOverride: (Int) -> Unit,
    onSetHighTempAlert: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    var showAboutDialog by remember { mutableStateOf(false) }
    var pendingRestartProfile by remember { mutableStateOf<NothingColorProfile?>(null) }
    val context = LocalContext.current
    val appVersion = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
    }

    var isCustomCapacityMode by remember(settings.designCapacityOverrideMah) {
        mutableStateOf(settings.designCapacityOverrideMah > 0)
    }
    var customCapacityText by remember(settings.designCapacityOverrideMah) {
        mutableStateOf(
            if (settings.designCapacityOverrideMah > 0) {
                settings.designCapacityOverrideMah.toString()
            } else {
                detectedDesignCapacityMah.toString()
            }
        )
    }

    if (showAboutDialog) {
        MethodologyAboutDialog(
            appVersion = appVersion,
            onDismiss = { showAboutDialog = false }
        )
    }

    pendingRestartProfile?.let { targetProfile ->
        IconRestartDialog(
            profileLabel = targetProfile.label,
            onRestartNow = {
                pendingRestartProfile = null
                onRestartForIcon(targetProfile)
            },
            onLater = {
                pendingRestartProfile = null
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NothingSectionHeader("APPEARANCE // COLOUR PROFILE")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "THEME MODE",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSetThemeMode(mode) },
                                label = {
                                    Text(
                                        text = mode.label.uppercase(),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (mode) {
                                            ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent,
                                    selectedLeadingIconColor = palette.onAccent
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "COLOUR PROFILE // ${settings.colorProfile.label.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                    Text(
                        text = "Updates UI accent & app launcher icon",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        NothingColorProfile.entries.chunked(6).forEach { rowProfiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                rowProfiles.forEach { profile ->
                                    val isSelected = settings.colorProfile == profile
                                    val swatchColor = Color(
                                        if (palette.isDark) profile.darkAccentHex else profile.lightAccentHex
                                    )
                                    val borderColor by animateColorAsState(
                                        targetValue = if (isSelected) palette.textPrimary else palette.hairlineBorder,
                                        label = "profile_border"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                            .border(if (isSelected) 2.5.dp else 1.dp, borderColor, CircleShape)
                                            .clickable {
                                                if (settings.colorProfile != profile) {
                                                    onSetColorProfile(profile)
                                                    pendingRestartProfile = profile
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = profile.label,
                                                tint = if (palette.isDark && profile == NothingColorProfile.GLYPH_MONO) {
                                                    Color.Black
                                                } else {
                                                    Color.White
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            NothingSectionHeader("BACKGROUND MONITORING")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    NothingSwitchRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Background Monitor",
                        subtitle = if (settings.monitoringEnabled) {
                            "Active • Tracks live current, wattage, ETA & sessions"
                        } else {
                            "Disabled • Live monitoring stats are paused"
                        },
                        checked = settings.monitoringEnabled,
                        onCheckedChange = onToggleMonitoring
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    NothingSwitchRow(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Start on Boot",
                        subtitle = "Resume monitoring automatically after reboot",
                        checked = settings.startOnBoot,
                        onCheckedChange = onSetStartOnBoot
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SAMPLING INTERVAL",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30 to "30S", 60 to "1M", 300 to "5M", 900 to "15M").forEach { (sec, label) ->
                            FilterChip(
                                selected = settings.samplingIntervalSec == sec,
                                onClick = { onSetSamplingInterval(sec) },
                                label = { Text(label, fontFamily = FontFamily.Monospace) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                )
                            )
                        }
                    }
                }
            }
        }

        item {
            NothingSectionHeader("BATTERY & CAPACITY")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Thermostat,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "TEMPERATURE UNIT",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TemperatureUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = settings.temperatureUnit == unit,
                                onClick = { onSetTemperatureUnit(unit) },
                                label = { Text(unit.label, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BatterySaver,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "DESIGN CAPACITY",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted
                            )
                            Text(
                                text = if (settings.designCapacityOverrideMah > 0) {
                                    "Custom: ${settings.designCapacityOverrideMah} mAh"
                                } else {
                                    "Auto-detected: $detectedDesignCapacityMah mAh"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isCustomCapacityMode,
                            onClick = {
                                isCustomCapacityMode = false
                                onSetDesignCapacityOverride(0)
                            },
                            label = { Text("AUTO", fontFamily = FontFamily.Monospace) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = isCustomCapacityMode,
                            onClick = { isCustomCapacityMode = true },
                            label = { Text("CUSTOM", fontFamily = FontFamily.Monospace) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AnimatedVisibility(visible = isCustomCapacityMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customCapacityText,
                                onValueChange = { input ->
                                    customCapacityText = input.filter { it.isDigit() }.take(5)
                                },
                                label = { Text("Capacity (mAh)", fontFamily = FontFamily.Monospace) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val parsed = customCapacityText.toIntOrNull()
                                    if (parsed != null && parsed in 500..20000) {
                                        onSetDesignCapacityOverride(parsed)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                )
                            ) {
                                Text("APPLY", fontFamily = FontFamily.Monospace)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    NothingSwitchRow(
                        icon = Icons.Rounded.Thermostat,
                        title = "Thermal Warning",
                        subtitle = "Flag temperature above 42°C / 107°F",
                        checked = settings.highTempAlertEnabled,
                        onCheckedChange = onSetHighTempAlert
                    )
                }
            }
        }

        item {
            NothingSectionHeader("DATA & ABOUT")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MONITORING LOGS",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted
                            )
                            Text(
                                text = "$sampleCount samples stored",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        OutlinedButton(
                            onClick = onClearHistory,
                            border = BorderStroke(1.dp, palette.hairlineBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CLEAR", fontFamily = FontFamily.Monospace)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/hetanshhx/Battery-Panda/releases/latest")
                                )
                                runCatching { context.startActivity(intent) }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = palette.accent
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CHECK FOR UPDATES",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "v$appVersion • Opens GitHub Releases in browser",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Open in browser",
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showAboutDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = palette.accent
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "ABOUT BATTERY PANDA",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Details",
                                tint = palette.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconRestartDialog(
    profileLabel: String,
    onRestartNow: () -> Unit,
    onLater: () -> Unit
) {
    val palette = LocalNothingPalette.current
    Dialog(onDismissRequest = onLater) {
        NothingCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "UPDATE APP ICON?",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${profileLabel.uppercase()} COLOUR PROFILE APPLIED",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "The app theme and in-app icons are updated. Updating the home screen launcher icon requires restarting the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onRestartNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("RESTART NOW", fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onLater,
                    border = BorderStroke(1.dp, palette.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("LATER", fontFamily = FontFamily.Monospace, color = palette.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun MethodologyAboutDialog(
    appVersion: String,
    onDismiss: () -> Unit
) {
    val palette = LocalNothingPalette.current
    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 540.dp)
            ) {
                Text(
                    text = "BATTERY PANDA",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "VERSION $appVersion  •  AUTHOR: HETANSH",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MethodologyBlock(
                        title = "1. BATTERY HEALTH %",
                        body = "Battery Panda measures real charge/discharge sessions. Once a contiguous session spans >= 10% battery level with valid charge-counter readings, it calculates Estimated Full Capacity = (Delta mAh / Delta %) × 100, then compares it to your Design Capacity. Until then, status remains PENDING."
                    )
                    MethodologyBlock(
                        title = "2. LIVE DRAW, POWER & ETA",
                        body = "Active when Background Monitoring is ON. Samples BATTERY_PROPERTY_CURRENT_NOW (mA) and EXTRA_VOLTAGE (V) every 2s in foreground and at your chosen interval in the background. Power = |Current(A)| × Voltage(V). Drain rate (%/hr) and ETA require >= 4 samples over >= 3 minutes."
                    )
                    MethodologyBlock(
                        title = "3. SCREEN-ON TIME & APP WAKEUPS",
                        body = "Queries UsageStatsManager.queryEvents() over the last 24h. Screen-On Time pairs SCREEN_INTERACTIVE and SCREEN_NON_INTERACTIVE events. Wakeups count ACTIVITY_RESUMED transitions per app."
                    )
                    MethodologyBlock(
                        title = "4. NETWORK & PER-APP DRAIN",
                        body = "Uses NetworkStatsManager.querySummary() across Wi-Fi and Mobile transports mapped by app UID. Per-app drain estimates weight foreground usage hours against your observed hourly mAh drain."
                    )
                    MethodologyBlock(
                        title = "5. LOCAL LOGGING",
                        body = "BatteryMonitorService runs as a specialUse foreground service, storing up to 720 timestamped samples locally on-device. No data leaves your phone."
                    )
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
private fun MethodologyBlock(title: String, body: String) {
    val palette = LocalNothingPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.elevatedCard,
        border = BorderStroke(1.dp, palette.hairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
    }
}

@Composable
fun NothingSectionHeader(title: String) {
    val palette = LocalNothingPalette.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 1.sp,
        color = palette.textMuted,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
fun NothingCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalNothingPalette.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.card,
        contentColor = palette.textPrimary,
        border = BorderStroke(1.dp, palette.hairlineBorder),
        modifier = modifier.fillMaxWidth(),
        content = content
    )
}

@Composable
private fun NothingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalNothingPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            )
        )
    }
}
