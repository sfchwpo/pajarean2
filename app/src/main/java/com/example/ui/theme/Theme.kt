package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = Pine100,
    onPrimary = Pine900,
    primaryContainer = Pine800,
    onPrimaryContainer = Pine50,
    secondary = AmberSignal,
    onSecondary = Pine900,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = AmberSignal,
    tertiary = OfflineGreen,
    onTertiary = IvoryText,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = SurfaceCardDark,
    onSurface = IvoryText,
    surfaceVariant = SurfaceMutedDark,
    onSurfaceVariant = MutedIvory,
    outline = Pine700,
    outlineVariant = SurfaceMutedDark,
    error = DangerRed,
    errorContainer = DangerContainerDark,
    onErrorContainer = IvoryText
)

private val ColorOutlineLight = androidx.compose.ui.graphics.Color(0xFFD5D2C8)

private val LightColorScheme = lightColorScheme(
    primary = Pine800,
    onPrimary = IvoryText,
    primaryContainer = Pine100,
    onPrimaryContainer = Pine900,
    secondary = AmberSignal,
    onSecondary = Pine900,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = AmberInk,
    tertiary = OfflineGreen,
    onTertiary = IvoryText,
    background = Parchment,
    onBackground = InkText,
    surface = SurfaceCardLight,
    onSurface = InkText,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = MutedInk,
    outline = ColorOutlineLight,
    outlineVariant = SurfaceMutedLight,
    error = DangerRed,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerRed
)

private val AvesCountShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun AvesCountTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AvesCountTypography,
        shapes = AvesCountShapes,
        content = content
    )
}
