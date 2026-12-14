package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ObsidianMonolithColorScheme =
  darkColorScheme(
    primary = IvoryAccent,
    onPrimary = MonolithBlack,
    primaryContainer = MonolithSurfaceActive,
    onPrimaryContainer = InkPrimary,
    secondary = TitaniumAccent,
    onSecondary = MonolithBlack,
    secondaryContainer = MonolithSelectedSurface,
    onSecondaryContainer = InkPrimary,
    tertiary = TitaniumAccent,
    onTertiary = MonolithBlack,
    background = MonolithBlack,
    onBackground = InkPrimary,
    surface = MonolithSurface,
    onSurface = InkPrimary,
    surfaceContainerLowest = MonolithBlack,
    surfaceContainerLow = MonolithCanvas,
    surfaceContainer = MonolithSurface,
    surfaceVariant = MonolithSurfaceActive,
    onSurfaceVariant = InkSecondary,
    outline = MonolithHairline,
    outlineVariant = MonolithDivider,
    error = MonolithError,
    onError = MonolithBlack,
  )

private val ProMusicShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun ProMusicTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = ObsidianMonolithColorScheme,
    typography = ProMusicTypography,
    shapes = ProMusicShapes,
    content = content,
  )
}
