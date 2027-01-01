package com.phoneconnect.batterymonitor.ui.main

import android.content.Intent
import android.net.Uri
import com.phoneconnect.batterymonitor.BuildConfig
import com.phoneconnect.batterymonitor.diag.DevDiagnostics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    onSetChargeAlarmEnabled: (Boolean) -> Unit,
    onSetChargeAlarmPercent: (Int) -> Unit,
    onSetDualCellBattery: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNothingPalette.current
    var showAboutDialog by remember { mutableStateOf(false) }
    var showMethodologyDialog by remember { mutableStateOf(false) }
    var showDevDiagnosticsDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var pendingRestartProfile by remember { mutableStateOf<NothingColorProfile?>(null) }
    val context = LocalContext.current
    val logsSizeLabel = remember(context, sampleCount) {
        val bytes = runCatching {
            java.io.File(context.filesDir, "battery_samples.tsv").length()
        }.getOrDefault(0L)
        when {
            bytes >= 1_048_576L -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_048_576f)
            bytes >= 1_024L -> "${bytes / 1_024L} KB"
            else -> "$bytes B"
        }
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NothingSectionHeader("APPEARANCE // THEME & COLOUR")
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
                                    val borderColor = if (isSelected) palette.textPrimary else palette.hairlineBorder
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
            NothingSectionHeader("MONITORING // SAMPLING")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    NothingSwitchRow(
                        icon = Icons.Rounded.Sensors,
                        title = "Live Monitoring",
                        subtitle = if (settings.monitoringEnabled) {
                            "ON • Live draw, wattage, time left & sessions are tracked"
                        } else {
                            "OFF • Live draw, wattage, time left & sessions are not tracked"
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(30 to "30S", 60 to "1M", 180 to "3M", 300 to "5M", 900 to "15M").forEach { (sec, label) ->
                            FilterChip(
                                selected = settings.samplingIntervalSec == sec,
                                onClick = { onSetSamplingInterval(sec) },
                                label = {
                                    Text(
                                        text = label,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item {
            NothingSectionHeader("ALERTS // NOTIFICATIONS")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    NothingSwitchRow(
                        icon = Icons.Rounded.BatteryAlert,
                        title = "Charge Level Alarm",
                        subtitle = if (settings.chargeAlarmEnabled) {
                            if (settings.monitoringEnabled) {
                                "Notify when battery reaches ${settings.chargeAlarmPercent}% while charging"
                            } else {
                                "Target ${settings.chargeAlarmPercent}% • Turn on Live Monitoring to alert"
                            }
                        } else {
                            "Remind you when battery reaches a chosen charge limit"
                        },
                        checked = settings.chargeAlarmEnabled,
                        onCheckedChange = onSetChargeAlarmEnabled
                    )

                    AnimatedVisibility(visible = settings.chargeAlarmEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "TARGET CHARGE LEVEL",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(80, 85, 90, 95, 100).forEach { pct ->
                                    FilterChip(
                                        selected = settings.chargeAlarmPercent == pct,
                                        onClick = { onSetChargeAlarmPercent(pct) },
                                        label = {
                                            Text(
                                                text = "$pct%",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.accent,
                                            selectedLabelColor = palette.onAccent
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    val thresholdText = when (settings.temperatureUnit) {
                        TemperatureUnit.CELSIUS -> String.format(java.util.Locale.US, "%.0f°C", settings.highTempThresholdCelsius)
                        TemperatureUnit.FAHRENHEIT -> String.format(java.util.Locale.US, "%.1f°F", (settings.highTempThresholdCelsius * 9f / 5f) + 32f)
                    }
                    NothingSwitchRow(
                        icon = Icons.Rounded.Thermostat,
                        title = "Thermal Warning",
                        subtitle = if (settings.highTempAlertEnabled) {
                            if (settings.monitoringEnabled) {
                                "Notify & flag when battery reaches $thresholdText"
                            } else {
                                "Flag above $thresholdText • Turn on Live Monitoring for alerts"
                            }
                        } else {
                            "Alert when battery temperature rises too high"
                        },
                        checked = settings.highTempAlertEnabled,
                        onCheckedChange = onSetHighTempAlert
                    )
                }
            }
        }

        item {
            NothingSectionHeader("BATTERY // CAPACITY & UNITS")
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
                        val parsedCapacity = customCapacityText.toIntOrNull()
                        val isAlreadyApplied = settings.designCapacityOverrideMah > 0 &&
                            parsedCapacity == settings.designCapacityOverrideMah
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
                                    if (parsedCapacity != null && parsedCapacity in 500..20000) {
                                        onSetDesignCapacityOverride(parsedCapacity)
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAlreadyApplied) palette.elevatedCard else palette.accent,
                                    contentColor = if (isAlreadyApplied) palette.textPrimary else palette.onAccent
                                )
                            ) {
                                Text(
                                    text = if (isAlreadyApplied) "APPLIED" else "APPLY",
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Android's auto-detected capacity often reflects the rated minimum (e.g. 3,880 mAh) rather than the typical capacity (e.g. 4,000 mAh). Use Custom if you prefer comparing health against the typical capacity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    NothingSwitchRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Dual-Cell Battery (2x)",
                        subtitle = "Doubles draw (mA) and charge counter (mAh) for phones with 2-cell fast-charging batteries",
                        checked = settings.dualCellBattery,
                        onCheckedChange = onSetDualCellBattery
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Enable this if your Battery Health % or Remaining mAh reads about half of your phone's rated capacity (common on 65W+ dual-cell fast-charging phones).",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        item {
            NothingSectionHeader("DATA // STORAGE")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "MONITORING LOGS",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted
                            )
                        }
                        Text(
                            text = "$sampleCount samples",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = palette.accent
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Stored locally in app storage",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        OutlinedButton(
                            onClick = { showClearConfirmDialog = true },
                            enabled = sampleCount > 0,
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
                    SettingsActionRow(
                        icon = Icons.Rounded.Calculate,
                        title = "TELEMETRY CALCULATION",
                        subtitle = "Formulas and local data sources",
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = { showMethodologyDialog = true }
                    )

                    if (BuildConfig.DEV_DIAGNOSTICS) {
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsActionRow(
                            icon = Icons.Rounded.Build,
                            title = "DEVELOPER OPTIONS",
                            subtitle = "Backend CPU, flush & calculation logs",
                            trailingIcon = Icons.Rounded.ChevronRight,
                            onClick = { showDevDiagnosticsDialog = true }
                        )
                    }
                }
            }
        }

        item {
            NothingSectionHeader("ABOUT // PROJECT")
        }

        item {
            NothingCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(1.dp, palette.hairlineBorder),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                        ) {
                            Image(
                                painter = painterResource(id = settings.colorProfile.foregroundDrawableRes()),
                                contentDescription = "Battery Panda",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(1.25f)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BATTERY PANDA",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "v$appVersion • By hetanshhx",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    SettingsActionRow(
                        icon = Icons.Rounded.SystemUpdate,
                        title = "CHECK FOR UPDATES",
                        subtitle = "Opens GitHub Releases",
                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/hetanshhx/Battery-Panda/releases/latest")
                            )
                            runCatching { context.startActivity(intent) }
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsActionRow(
                        icon = Icons.Rounded.Info,
                        title = "ABOUT",
                        subtitle = "App info, license and links",
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = { showAboutDialog = true }
                    )
                }
            }
        }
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

    if (showMethodologyDialog) {
        TelemetryMethodologyDialog(onDismiss = { showMethodologyDialog = false })
    }

    if (showAboutDialog) {
        OpenSourceAboutDialog(
            appVersion = appVersion,
            colorProfile = settings.colorProfile,
            onDismiss = { showAboutDialog = false }
        )
    }

    if (showClearConfirmDialog) {
        ClearLogsConfirmDialog(
            sampleCount = sampleCount,
            logsSizeLabel = logsSizeLabel,
            onConfirm = {
                showClearConfirmDialog = false
                onClearHistory()
            },
            onDismiss = { showClearConfirmDialog = false }
        )
    }

    if (showDevDiagnosticsDialog && BuildConfig.DEV_DIAGNOSTICS) {
        DevDiagnosticsDialog(onDismiss = { showDevDiagnosticsDialog = false })
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingIcon: ImageVector,
    onClick: () -> Unit
) {
    val palette = LocalNothingPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.elevatedCard,
        border = BorderStroke(1.dp, palette.hairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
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
private fun OpenSourceAboutDialog(
    appVersion: String,
    colorProfile: NothingColorProfile,
    onDismiss: () -> Unit
) {
    val palette = LocalNothingPalette.current
    val context = LocalContext.current

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 620.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                    ) {
                        Image(
                            painter = painterResource(id = colorProfile.foregroundDrawableRes()),
                            contentDescription = "Battery Panda",
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(1.25f)
                        )
                    }
                    Text(
                        text = "BATTERY PANDA",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "An offline battery monitoring app for Android.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(14.dp))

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
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AboutMetaRow("PACKAGE", context.packageName)
                            AboutMetaRow("VERSION", "v$appVersion")
                            AboutMetaRow("AUTHOR", "hetanshhx")
                            AboutMetaRow("LICENSE", "GPL-3.0")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.elevatedCard,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            AboutLinkRow(
                                icon = Icons.Rounded.Code,
                                title = "SOURCE CODE",
                                onClick = { openUrl("https://github.com/hetanshhx/Battery-Panda") }
                            )
                            HorizontalDivider(color = palette.hairlineBorder)
                            AboutLinkRow(
                                icon = Icons.Rounded.Policy,
                                title = "PRIVACY POLICY",
                                onClick = { openUrl("https://github.com/hetanshhx/Battery-Panda/blob/master/PRIVACY.md") }
                            )
                            HorizontalDivider(color = palette.hairlineBorder)
                            AboutLinkRow(
                                icon = Icons.Rounded.Gavel,
                                title = "LICENSE (GPL-3.0)",
                                onClick = { openUrl("https://github.com/hetanshhx/Battery-Panda/blob/master/LICENSE") }
                            )
                            HorizontalDivider(color = palette.hairlineBorder)
                            AboutLinkRow(
                                icon = Icons.Rounded.SystemUpdate,
                                title = "CHANGELOG",
                                onClick = { openUrl("https://github.com/hetanshhx/Battery-Panda/blob/master/CHANGELOG.md") }
                            )
                            HorizontalDivider(color = palette.hairlineBorder)
                            AboutLinkRow(
                                icon = Icons.Rounded.BugReport,
                                title = "FEEDBACK",
                                onClick = { openUrl("https://github.com/hetanshhx/Battery-Panda/issues") }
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
private fun AboutMetaRow(label: String, value: String) {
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
            color = palette.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    val palette = LocalNothingPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun ClearLogsConfirmDialog(
    sampleCount: Int,
    logsSizeLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNothingPalette.current
    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "CLEAR MONITORING LOGS?",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "This will permanently delete $sampleCount stored samples ($logsSizeLabel) and reset your session telemetry graph.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, palette.hairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("CANCEL", fontFamily = FontFamily.Monospace, color = palette.textPrimary)
                    }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("CLEAR", fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMethodologyDialog(onDismiss: () -> Unit) {
    val palette = LocalNothingPalette.current
    Dialog(onDismissRequest = onDismiss) {
        NothingCard {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 580.dp)
            ) {
                Text(
                    text = "TELEMETRY CALCULATION",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "FORMULAS & LOCAL DATA SOURCES",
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
                        title = "1. BATTERY HEALTH & DUAL-CELL",
                        body = "Measures real charge/discharge sessions. Once a contiguous session spans >= 10% battery level with valid charge-counter readings, Estimated Full Capacity = (Delta mAh / Delta %) × 100, compared to your Design Capacity (recording one refined estimate per session). When Dual-Cell (2x) is enabled, draw, charge-counter, and auto-detected design capacity are doubled to reflect both cells."
                    )
                    MethodologyBlock(
                        title = "2. LIVE POWER, RATE & TIME LEFT",
                        body = "Active when Live Monitoring is ON. Blends average and instantaneous draw (mA) with voltage (V) for Power = |Draw(A)| × Voltage(V). Time to Full uses Android's fuel-gauge estimate or ccMah session rate with >80% CV taper; Time Left blends your current ccMah session with your 24-hour circadian and screen-on/off usage pattern."
                    )
                    MethodologyBlock(
                        title = "3. BATTERY CYCLES",
                        body = "Combines Android's hardware cycle counter (when reported by your device) with app-tracked discharge accumulation (Total Discharged % / 100), so partial charges and discharges count accurately."
                    )
                    MethodologyBlock(
                        title = "4. SCREEN-ON TIME & WAKE-UPS",
                        body = "Queries Android UsageStatsManager events over the last 7 days. Screen-On Time pairs interactive/non-interactive screen events; per-app foreground time and wake-ups are derived from activity resume/pause events."
                    )
                    MethodologyBlock(
                        title = "5. DATA & PER-APP BATTERY %",
                        body = "Reads Wi-Fi and Mobile data via NetworkStatsManager. Per-app battery estimates weight exact foreground time against a consistent active-drain baseline."
                    )
                    MethodologyBlock(
                        title = "6. LOCAL LOGGING",
                        body = "Live Monitoring stores up to 2,500 timestamped samples (including screen-on state) locally in app storage. No data ever leaves your phone."
                    )
                    MethodologyBlock(
                        title = "7. OFFLINE DEVICE CATALOG",
                        body = "Hardware specs are read live from Android system APIs, while model and SoC part codes are translated offline via the bundled device and processor catalogs."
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
private fun DevDiagnosticsDialog(onDismiss: () -> Unit) {
    val palette = LocalNothingPalette.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var refreshTick by remember { mutableStateOf(0) }
    val stats = remember(refreshTick) { DevDiagnostics.getStats(context) }
    val recentLines = remember(refreshTick) { DevDiagnostics.readRecentLines(context, limit = 40) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.card,
            contentColor = palette.textPrimary,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 600.dp)
            ) {
                Text(
                    text = "DEVELOPER OPTIONS",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "CPU: ${stats.processCpuMs} ms • HEAP: ${String.format(java.util.Locale.US, "%.1f", stats.heapUsedMb)} MB • EVENTS: ${stats.totalEventsLogged}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.accent
                )
                Text(
                    text = "AVG TICK: ${String.format(java.util.Locale.US, "%.1f", stats.avgTickMs)} ms • FLUSH: ${String.format(java.util.Locale.US, "%.1f", stats.avgFlushMs)} ms • FILE: ${stats.savedFileBytes / 1024} KB",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevatedCard,
                    border = BorderStroke(1.dp, palette.hairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 140.dp, max = 300.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (recentLines.isEmpty()) {
                            Text(
                                text = "No diagnostic events logged yet.",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textMuted
                            )
                        } else {
                            recentLines.forEach { line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            DevDiagnostics.flushNow(context)
                            refreshTick++
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("FLUSH", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            DevDiagnostics.createShareIntent(context)?.let { intent ->
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Export Dev Logs"))
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("EXPORT", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            DevDiagnostics.clear(context)
                            refreshTick++
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("CLEAR", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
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
            Column(modifier = Modifier.weight(1f)) {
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
