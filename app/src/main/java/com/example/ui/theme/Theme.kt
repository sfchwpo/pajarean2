package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.local.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightContainer,
    onPrimaryContainer = NightOnContainer,
    secondary = SlateDark,
    onSecondary = NightBackground,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = NightText,
    tertiary = NightPrimary,
    onTertiary = NightOnPrimary,
    background = NightBackground,
    onBackground = NightText,
    surface = NightSurface,
    onSurface = NightText,
    surfaceVariant = NightSurfaceMuted,
    onSurfaceVariant = NightTextMuted,
    outline = NightOutline,
    outlineVariant = NightSurfaceMuted,
    error = DangerRedDark,
    onError = DangerContainerDark,
    errorContainer = DangerContainerDark,
    onErrorContainer = NightText
)

private val LightColorScheme = lightColorScheme(
    primary = SkyPrimary,
    onPrimary = SkySurface,
    primaryContainer = SkyContainer,
    onPrimaryContainer = SkyOnContainer,
    secondary = SlateLight,
    onSecondary = SkySurface,
    secondaryContainer = SlateContainerLight,
    onSecondaryContainer = SkyText,
    tertiary = SkyPrimary,
    onTertiary = SkySurface,
    background = SkyBackground,
    onBackground = SkyText,
    surface = SkySurface,
    onSurface = SkyText,
    surfaceVariant = SkySurfaceMuted,
    onSurfaceVariant = SkyTextMuted,
    outline = SkyOutline,
    outlineVariant = SkySurfaceMuted,
    error = DangerRed,
    onError = SkySurface,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerRed
)

private val AvesCountShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun resolveDarkTheme(themeMode: ThemeMode): Boolean {
    return when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@Composable
fun AvesCountTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AvesCountTypography,
        shapes = AvesCountShapes,
        content = content
    )
}
