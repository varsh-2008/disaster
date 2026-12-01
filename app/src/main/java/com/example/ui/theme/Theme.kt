package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CommandDarkColorScheme =
  darkColorScheme(
    primary = CyanBeacon,
    onPrimary = CommandVoid,
    primaryContainer = CyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = TacticalBlue,
    onSecondary = TextPrimary,
    secondaryContainer = TacticalBlueDim,
    onSecondaryContainer = TextPrimary,
    tertiary = AlertAmber,
    onTertiary = CommandVoid,
    tertiaryContainer = AlertAmberDim,
    onTertiaryContainer = TextPrimary,
    background = CommandVoid,
    onBackground = TextPrimary,
    surface = CommandNavy,
    onSurface = TextPrimary,
    surfaceVariant = CommandSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = CommandVoid,
    surfaceContainerLow = CommandNavy,
    surfaceContainer = CommandSurface,
    surfaceContainerHigh = CommandSurfaceHigh,
    outline = CommandBorder,
    outlineVariant = CommandBorder,
    error = CriticalRed,
    onError = TextPrimary,
    errorContainer = CriticalRedDim,
    onErrorContainer = TextPrimary,
  )

val CommandShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun ResQTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = CommandDarkColorScheme,
    typography = ResQTypography,
    shapes = CommandShapes,
    content = content,
  )
}
