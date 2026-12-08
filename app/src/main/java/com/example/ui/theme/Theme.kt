package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GrpDarkColorScheme = darkColorScheme(
    primary = GeminiBlue,
    onPrimary = Color(0xFF062044),
    primaryContainer = DeepIndigoContainer,
    onPrimaryContainer = DialogueTextColor,
    secondary = EtherealViolet,
    onSecondary = Color(0xFF280B42),
    secondaryContainer = ElevatedSurface,
    onSecondaryContainer = OnSurfacePrimary,
    tertiary = CosmicCyan,
    onTertiary = Color(0xFF042630),
    background = ObsidianBackground,
    onBackground = OnSurfacePrimary,
    surface = MidnightSurface,
    onSurface = OnSurfacePrimary,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = OnSurfaceSecondary,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = ElevatedSurface,
    surfaceContainerHigh = SurfaceContainerHighest,
    outline = SubtleBorder,
    error = ErrorRed,
    onError = Color(0xFF420E0B),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFAD2CF)
)

private val GrpShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GrpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GrpDarkColorScheme,
        typography = GrpTypography,
        shapes = GrpShapes,
        content = content
    )
}
