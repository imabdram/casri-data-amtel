package com.amtel.autorecharge.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Semantic colors that are not part of the Material color scheme. */
@Immutable
data class CasriSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val accent: Color,
    val onAccent: Color,
    val mutedSurface: Color,
    val subtleText: Color,
    val balanceGradient: List<Color>
)

val LocalCasriColors = staticCompositionLocalOf {
    CasriSemanticColors(
        success = CasriSuccess,
        onSuccess = Color.White,
        successContainer = CasriSuccessContainer,
        warning = CasriWarning,
        onWarning = Color.White,
        warningContainer = CasriWarningContainer,
        accent = CasriRose,
        onAccent = CasriRedDeep,
        mutedSurface = CasriSurfaceMuted,
        subtleText = CasriTextSecondary,
        balanceGradient = CasriBalanceGradientLight
    )
}

object CasriTheme {
    val colors: CasriSemanticColors
        @Composable get() = LocalCasriColors.current
}

private val CasriLightColorScheme = lightColorScheme(
    primary = CasriRed,
    onPrimary = Color.White,
    primaryContainer = CasriRose,
    onPrimaryContainer = CasriRedDeep,
    secondary = CasriCoral,
    onSecondary = CasriRedDeep,
    secondaryContainer = CasriRoseSoft,
    onSecondaryContainer = CasriRedDeep,
    tertiary = CasriRedDeep,
    onTertiary = Color.White,
    tertiaryContainer = CasriRose,
    onTertiaryContainer = CasriRedDeep,
    background = CasriBackground,
    onBackground = CasriTextPrimary,
    surface = CasriSurface,
    onSurface = CasriTextPrimary,
    surfaceVariant = CasriSurfaceMuted,
    onSurfaceVariant = CasriTextSecondary,
    surfaceContainer = CasriSurface,
    surfaceContainerHigh = CasriSurfaceMuted,
    outline = CasriOutline,
    outlineVariant = CasriOutline,
    error = CasriError,
    onError = Color.White,
    errorContainer = CasriErrorContainer,
    onErrorContainer = Color(0xFF7A1F1F),
    inverseSurface = CasriTextPrimary,
    inverseOnSurface = CasriBackground
)

private val CasriDarkColorScheme = darkColorScheme(
    primary = CasriDarkPrimary,
    onPrimary = Color.White,
    primaryContainer = CasriDarkPrimaryContainer,
    onPrimaryContainer = CasriDarkOnPrimaryContainer,
    secondary = CasriDarkLink,
    onSecondary = CasriDarkBackground,
    secondaryContainer = CasriDarkPrimaryContainer,
    onSecondaryContainer = CasriDarkOnPrimaryContainer,
    tertiary = CasriDarkLink,
    onTertiary = CasriDarkBackground,
    tertiaryContainer = CasriDarkPrimaryContainer,
    onTertiaryContainer = CasriDarkOnPrimaryContainer,
    background = CasriDarkBackground,
    onBackground = CasriDarkTextPrimary,
    surface = CasriDarkSurface,
    onSurface = CasriDarkTextPrimary,
    surfaceVariant = CasriDarkSurfaceMuted,
    onSurfaceVariant = CasriDarkTextSecondary,
    surfaceContainer = CasriDarkSurface,
    surfaceContainerHigh = CasriDarkSurfaceMuted,
    outline = CasriDarkOutline,
    outlineVariant = CasriDarkOutline,
    error = CasriDarkError,
    onError = Color(0xFF3D0A0A),
    errorContainer = CasriDarkErrorContainer,
    onErrorContainer = Color(0xFFFFD9D9),
    inverseSurface = CasriDarkTextPrimary,
    inverseOnSurface = CasriDarkBackground
)

@Composable
fun CasriDataAmtelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CasriDarkColorScheme else CasriLightColorScheme
    val semantic = if (darkTheme) {
        CasriSemanticColors(
            success = CasriDarkSuccess,
            onSuccess = Color(0xFF04241A),
            successContainer = CasriDarkSuccessContainer,
            warning = CasriDarkWarning,
            onWarning = Color(0xFF2E1D05),
            warningContainer = CasriDarkWarningContainer,
            accent = CasriDarkLink,
            onAccent = CasriDarkBackground,
            mutedSurface = CasriDarkSurfaceMuted,
            subtleText = CasriDarkTextSecondary,
            balanceGradient = CasriBalanceGradientDark
        )
    } else {
        CasriSemanticColors(
            success = CasriSuccess,
            onSuccess = Color.White,
            successContainer = CasriSuccessContainer,
            warning = CasriWarning,
            onWarning = Color.White,
            warningContainer = CasriWarningContainer,
            accent = CasriRose,
            onAccent = CasriRedDeep,
            mutedSurface = CasriSurfaceMuted,
            subtleText = CasriTextSecondary,
            balanceGradient = CasriBalanceGradientLight
        )
    }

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

    CompositionLocalProvider(LocalCasriColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = CasriShapes,
            typography = CasriTypography,
            content = content
        )
    }
}
