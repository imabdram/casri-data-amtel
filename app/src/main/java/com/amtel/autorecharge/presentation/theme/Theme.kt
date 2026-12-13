package com.amtel.autorecharge.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val CasriDarkColorScheme = darkColorScheme(
    primary = CasriTeal80,
    onPrimary = CasriTeal10,
    primaryContainer = CasriTeal20,
    onPrimaryContainer = CasriTeal90,
    secondary = CasriNavy80,
    onSecondary = CasriNavy10,
    secondaryContainer = Color(0xFF183B55),
    onSecondaryContainer = CasriNavy90,
    tertiary = CasriAmber80,
    onTertiary = CasriNavy10,
    tertiaryContainer = CasriAmber20,
    onTertiaryContainer = CasriAmber90,
    background = CasriNavy10,
    onBackground = CasriDarkOnSurface,
    surface = CasriNavy20,
    onSurface = CasriDarkOnSurface,
    surfaceVariant = CasriNavy30,
    onSurfaceVariant = Color(0xFFBEC9C8),
    outline = Color(0xFF899392),
    error = CasriErrorDark,
    onError = Color(0xFF690005)
)

private val CasriLightColorScheme = lightColorScheme(
    primary = CasriTeal40,
    onPrimary = Color.White,
    primaryContainer = CasriTeal90,
    onPrimaryContainer = CasriTeal10,
    secondary = Color(0xFF315A78),
    onSecondary = Color.White,
    secondaryContainer = CasriNavy90,
    onSecondaryContainer = Color(0xFF0D304A),
    tertiary = CasriAmber40,
    onTertiary = Color.White,
    tertiaryContainer = CasriAmber90,
    onTertiaryContainer = Color(0xFF2D1A00),
    background = CasriLightBackground,
    onBackground = CasriLightOnSurface,
    surface = CasriLightSurface,
    onSurface = CasriLightOnSurface,
    surfaceVariant = CasriLightSurfaceVariant,
    onSurfaceVariant = Color(0xFF3F4948),
    outline = Color(0xFF6F7978),
    error = CasriError,
    onError = Color.White
)

@Composable
fun CasriDataAmtelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Brand colors remain stable across devices instead of changing with the device wallpaper.
    val colorScheme = if (darkTheme) CasriDarkColorScheme else CasriLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = CasriShapes,
        typography = CasriTypography,
        content = content
    )
}
