package com.phoneconnect.batterymonitor.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phoneconnect.batterymonitor.data.BatteryHistoryStore
import com.phoneconnect.batterymonitor.data.NothingColorProfile
import com.phoneconnect.batterymonitor.data.ThemeMode
import com.phoneconnect.batterymonitor.ui.theme.BatteryMonitorTheme
import com.phoneconnect.batterymonitor.ui.theme.LocalNothingPalette

class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val store = BatteryHistoryStore.getInstance(this)
        val appSettings = store.settings.value
        val existing = WidgetPrefs.load(this, appWidgetId)

        setContent {
            val isDark = when (appSettings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            var themeChoice by remember { mutableStateOf(existing.themeChoice) }
            var profileName by remember { mutableStateOf(existing.profileName) }
            var showSecondary by remember { mutableStateOf(existing.showSecondary) }

            BatteryMonitorTheme(darkTheme = isDark, colorProfile = appSettings.colorProfile) {
                val palette = LocalNothingPalette.current
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = palette.canvas
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "WIDGET // CUSTOMIZE",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.card,
                            border = BorderStroke(1.dp, palette.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "WIDGET THEME",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textMuted
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        WidgetPrefs.THEME_FOLLOW_APP to "App",
                                        WidgetPrefs.THEME_DARK to "Dark",
                                        WidgetPrefs.THEME_LIGHT to "Light"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = themeChoice == key,
                                            onClick = { themeChoice = key },
                                            label = { Text(label, fontFamily = FontFamily.Monospace) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = palette.accent,
                                                selectedLabelColor = palette.onAccent
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "ACCENT COLOUR",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textMuted
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FilterChip(
                                    selected = profileName == WidgetPrefs.PROFILE_FOLLOW_APP,
                                    onClick = { profileName = WidgetPrefs.PROFILE_FOLLOW_APP },
                                    label = { Text("Follow App Profile", fontFamily = FontFamily.Monospace) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = palette.onAccent
                                    )
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                NothingColorProfile.entries.chunked(6).forEach { rowProfiles ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        rowProfiles.forEach { profile ->
                                            val selected = profileName == profile.name
                                            val swatch = Color(if (palette.isDark) profile.darkAccentHex else profile.lightAccentHex)
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch)
                                                    .border(
                                                        width = if (selected) 2.5.dp else 1.dp,
                                                        color = if (selected) palette.textPrimary else palette.hairlineBorder,
                                                        shape = CircleShape
                                                    )
                                                    .clickable { profileName = profile.name }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Show Extra Details",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Display secondary stats like voltage, current, or estimated drain",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textMuted
                                        )
                                    }
                                    Switch(
                                        checked = showSecondary,
                                        onCheckedChange = { showSecondary = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = palette.onAccent,
                                            checkedTrackColor = palette.accent
                                        )
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                WidgetPrefs.save(
                                    this@WidgetConfigActivity,
                                    appWidgetId,
                                    WidgetPrefs(themeChoice, profileName, showSecondary)
                                )
                                BatteryWidgetUpdater.updateAll(this@WidgetConfigActivity)
                                val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                setResult(Activity.RESULT_OK, resultIntent)
                                finish()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("SAVE WIDGET", fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}
