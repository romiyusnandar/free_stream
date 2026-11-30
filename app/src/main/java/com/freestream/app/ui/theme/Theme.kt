package com.freestream.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.freestream.app.data.local.AppThemeMode

val LocalIsDarkTheme = compositionLocalOf { false }

private val AppleLightColorScheme = lightColorScheme(
    primary = AppleBlueLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F1FF),
    onPrimaryContainer = AppleBlueLight,
    secondary = AppleSecondaryLabelLight,
    onSecondary = Color.White,
    secondaryContainer = AppleSurfaceSecondaryLight,
    onSecondaryContainer = AppleLabelLight,
    background = AppleBackgroundLight,
    onBackground = AppleLabelLight,
    surface = AppleSurfaceLight,
    onSurface = AppleLabelLight,
    surfaceVariant = AppleSurfaceSecondaryLight,
    onSurfaceVariant = AppleSecondaryLabelLight,
    outline = AppleHairlineLight,
    outlineVariant = Color(0x14000000),
    error = AppleRed,
    onError = Color.White
)

private val AppleDarkColorScheme = darkColorScheme(
    primary = AppleBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A2E57),
    onPrimaryContainer = Color(0xFF99CCFF),
    secondary = AppleSecondaryLabelDark,
    onSecondary = Color.Black,
    secondaryContainer = AppleSurfaceSecondaryDark,
    onSecondaryContainer = AppleLabelDark,
    background = AppleBackgroundDark,
    onBackground = AppleLabelDark,
    surface = AppleSurfaceDark,
    onSurface = AppleLabelDark,
    surfaceVariant = AppleSurfaceSecondaryDark,
    onSurfaceVariant = AppleSecondaryLabelDark,
    outline = AppleHairlineDark,
    outlineVariant = Color(0x17FFFFFF),
    error = AppleRed,
    onError = Color.White
)

private val AppleShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FreeStreamTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) AppleDarkColorScheme else AppleLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.decorView.setBackgroundColor(colorScheme.background.toArgb())
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppleTypography,
            shapes = AppleShapes,
            content = content
        )
    }
}
