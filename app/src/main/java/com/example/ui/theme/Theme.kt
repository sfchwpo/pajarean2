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
    primary = Pine200,
    onPrimary = Pine950,
    primaryContainer = Pine800,
    onPrimaryContainer = Pine50,
    secondary = AmberSignal,
    onSecondary = Pine950,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = AmberSignal,
    tertiary = OfflineGreenBright,
    onTertiary = Pine950,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = SurfaceCardDark,
    onSurface = IvoryText,
    surfaceVariant = SurfaceMutedDark,
    onSurfaceVariant = MutedIvory,
    outline = FieldDarkOutline,
    outlineVariant = FieldDarkDivider,
    error = DangerRedBright,
    errorContainer = DangerContainerDark,
    onErrorContainer = IvoryText
)

private val LightColorScheme = lightColorScheme(
    primary = Pine800,
    onPrimary = IvoryText,
    primaryContainer = Pine100,
    onPrimaryContainer = Pine950,
    secondary = AmberDay,
    onSecondary = IvoryText,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = AmberInk,
    tertiary = OfflineGreen,
    onTertiary = IvoryText,
    background = FieldDayBg,
    onBackground = InkText,
    surface = SurfaceCardLight,
    onSurface = InkText,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = MutedInk,
    outline = FieldDayOutline,
    outlineVariant = FieldDayDivider,
    error = DangerRed,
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
