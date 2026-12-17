package com.example.mina.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val MinaDarkColorScheme = darkColorScheme(
    primary = MinaVioletPrimary,
    onPrimary = Color.White,
    primaryContainer = MinaVioletDeep,
    onPrimaryContainer = Color.White,
    secondary = MinaSakuraPink,
    onSecondary = MinaDeepBg,
    secondaryContainer = MinaCardElevatedDark,
    onSecondaryContainer = MinaSakuraSoft,
    tertiary = MinaSakuraSoft,
    onTertiary = MinaDeepBg,
    tertiaryContainer = MinaCardDark,
    onTertiaryContainer = MinaTextPrimaryDark,
    background = MinaDeepBg,
    onBackground = MinaTextPrimaryDark,
    surface = MinaSurfaceDark,
    onSurface = MinaTextPrimaryDark,
    surfaceVariant = MinaCardDark,
    onSurfaceVariant = MinaTextSecondaryDark,
    outline = MinaOutlineDark,
    error = MinaDangerRed,
    onError = Color.White,
    errorContainer = Color(0xFF4C1423),
    onErrorContainer = Color(0xFFFFD6DF)
)

private val MinaLightColorScheme = lightColorScheme(
    primary = MinaVioletPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBDFFF),
    onPrimaryContainer = MinaTextPrimaryLight,
    secondary = MinaSakuraAccentLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCEE),
    onSecondaryContainer = MinaTextPrimaryLight,
    tertiary = MinaVioletDeep,
    onTertiary = Color.White,
    tertiaryContainer = MinaCardLight,
    onTertiaryContainer = MinaTextPrimaryLight,
    background = MinaLightBg,
    onBackground = MinaTextPrimaryLight,
    surface = MinaSurfaceLight,
    onSurface = MinaTextPrimaryLight,
    surfaceVariant = MinaCardLight,
    onSurfaceVariant = MinaTextSecondaryLight,
    outline = MinaOutlineLight,
    error = MinaDangerRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

@Composable
fun MinaTheme(
    themeMode: String = "Escuro",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "Claro" -> false
        "Escuro" -> true
        else -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) MinaDarkColorScheme else MinaLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MinaTypography,
        content = content
    )
}
