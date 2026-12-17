package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val MinaSakuraDarkScheme = darkColorScheme(
    primary = SakuraPink,
    onPrimary = NightVoid,
    primaryContainer = SakuraDeep,
    onPrimaryContainer = SakuraPinkBright,
    secondary = LavenderGlow,
    onSecondary = NightVoid,
    secondaryContainer = LavenderContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = MintOnline,
    onTertiary = NightVoid,
    tertiaryContainer = Color(0xFF1A3A2E),
    onTertiaryContainer = MintOnline,
    background = NightVoid,
    onBackground = TextPrimary,
    surface = NightSurface,
    onSurface = TextPrimary,
    surfaceVariant = NightCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = NightCard,
    surfaceContainerHigh = NightCardElevated,
    outline = LavenderMuted,
    outlineVariant = GlassBorder,
    error = CoralAlert,
    onError = NightVoid
)

@Composable
fun MyApplicationTheme(
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        MinaSakuraDarkScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
