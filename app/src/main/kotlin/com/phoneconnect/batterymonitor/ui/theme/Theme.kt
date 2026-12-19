package com.phoneconnect.batterymonitor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.phoneconnect.batterymonitor.data.NothingColorProfile

data class NothingPalette(
    val isDark: Boolean,
    val canvas: Color,
    val card: Color,
    val elevatedCard: Color,
    val hairlineBorder: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val dotInactive: Color
)

val LocalNothingPalette = staticCompositionLocalOf {
    NothingPalette(
        isDark = true,
        canvas = Color(0xFF000000),
        card = Color(0xFF0D0D10),
        elevatedCard = Color(0xFF16161B),
        hairlineBorder = Color(0xFF26262E),
        textPrimary = Color(0xFFF5F5F7),
        textMuted = Color(0xFF8E8E98),
        accent = Color(0xFFD71921),
        onAccent = Color.White,
        dotInactive = Color(0xFF2C2C35)
    )
}

@Composable
fun BatteryMonitorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorProfile: NothingColorProfile = NothingColorProfile.NOTHING_RED,
    content: @Composable () -> Unit
) {
    val accent = Color(if (darkTheme) colorProfile.darkAccentHex else colorProfile.lightAccentHex)
    val onAccent = if (accent.luminance() > 0.45f) {
        Color(0xFF0B0B0E)
    } else {
        Color.White
    }

    val nothingPalette = if (darkTheme) {
        NothingPalette(
            isDark = true,
            canvas = Color(0xFF000000),
            card = Color(0xFF0D0D10),
            elevatedCard = Color(0xFF16161B),
            hairlineBorder = Color(0xFF26262F),
            textPrimary = Color(0xFFF5F5F7),
            textMuted = Color(0xFF8A8A96),
            accent = accent,
            onAccent = onAccent,
            dotInactive = Color(0xFF2A2A33)
        )
    } else {
        NothingPalette(
            isDark = false,
            canvas = Color(0xFFF4F4F6),
            card = Color(0xFFFFFFFF),
            elevatedCard = Color(0xFFEAEAEF),
            hairlineBorder = Color(0xFFD8D8E0),
            textPrimary = Color(0xFF0D0D10),
            textMuted = Color(0xFF666670),
            accent = accent,
            onAccent = onAccent,
            dotInactive = Color(0xFFD5D5DD)
        )
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = nothingPalette.elevatedCard,
            onPrimaryContainer = nothingPalette.textPrimary,
            secondary = accent,
            secondaryContainer = nothingPalette.elevatedCard,
            onSecondaryContainer = nothingPalette.textPrimary,
            background = nothingPalette.canvas,
            onBackground = nothingPalette.textPrimary,
            surface = nothingPalette.card,
            onSurface = nothingPalette.textPrimary,
            surfaceVariant = nothingPalette.elevatedCard,
            onSurfaceVariant = nothingPalette.textMuted,
            surfaceContainerLow = nothingPalette.card,
            surfaceContainerHigh = nothingPalette.elevatedCard,
            outline = nothingPalette.hairlineBorder
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = nothingPalette.elevatedCard,
            onPrimaryContainer = nothingPalette.textPrimary,
            secondary = accent,
            secondaryContainer = nothingPalette.elevatedCard,
            onSecondaryContainer = nothingPalette.textPrimary,
            background = nothingPalette.canvas,
            onBackground = nothingPalette.textPrimary,
            surface = nothingPalette.card,
            onSurface = nothingPalette.textPrimary,
            surfaceVariant = nothingPalette.elevatedCard,
            onSurfaceVariant = nothingPalette.textMuted,
            surfaceContainerLow = nothingPalette.card,
            surfaceContainerHigh = nothingPalette.elevatedCard,
            outline = nothingPalette.hairlineBorder
        )
    }

    CompositionLocalProvider(LocalNothingPalette provides nothingPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
