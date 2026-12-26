package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val MonoLightColorScheme = lightColorScheme(
    primary = MonoLightInk,
    onPrimary = MonoLightOnPrimary,
    primaryContainer = MonoLightSurfaceHigh,
    onPrimaryContainer = MonoLightInk,
    secondary = MonoLightInkMuted,
    onSecondary = MonoLightSurface,
    secondaryContainer = MonoLightSurfaceVariant,
    onSecondaryContainer = MonoLightInk,
    tertiary = MonoLightInk,
    background = MonoLightBg,
    onBackground = MonoLightInk,
    surface = MonoLightSurface,
    onSurface = MonoLightInk,
    surfaceVariant = MonoLightSurfaceVariant,
    onSurfaceVariant = MonoLightInkMuted,
    surfaceContainerLowest = MonoLightSurface,
    surfaceContainerLow = MonoLightBg,
    surfaceContainer = MonoLightSurfaceVariant,
    surfaceContainerHigh = MonoLightSurfaceHigh,
    outline = MonoLightOutline,
    outlineVariant = MonoLightOutline
)

private val MonoDarkColorScheme = darkColorScheme(
    primary = MonoDarkInk,
    onPrimary = MonoDarkOnPrimary,
    primaryContainer = MonoDarkSurfaceHigh,
    onPrimaryContainer = MonoDarkInk,
    secondary = MonoDarkInkMuted,
    onSecondary = MonoDarkBg,
    secondaryContainer = MonoDarkSurfaceVariant,
    onSecondaryContainer = MonoDarkInk,
    tertiary = MonoDarkInk,
    background = MonoDarkBg,
    onBackground = MonoDarkInk,
    surface = MonoDarkSurface,
    onSurface = MonoDarkInk,
    surfaceVariant = MonoDarkSurfaceVariant,
    onSurfaceVariant = MonoDarkInkMuted,
    surfaceContainerLowest = MonoDarkBg,
    surfaceContainerLow = MonoDarkSurface,
    surfaceContainer = MonoDarkSurfaceVariant,
    surfaceContainerHigh = MonoDarkSurfaceHigh,
    outline = MonoDarkOutline,
    outlineVariant = MonoDarkOutline
)

val MonoReelShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MonoReelTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (isDark) MonoDarkColorScheme else MonoLightColorScheme,
        typography = MonoReelTypography,
        shapes = MonoReelShapes,
        content = content
    )
}
