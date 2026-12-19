package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZevrikLightColorScheme = lightColorScheme(
    primary = ZevrikCharcoal,
    onPrimary = Color.White,
    primaryContainer = ZevrikLimeTint,
    onPrimaryContainer = ZevrikCharcoal,
    secondary = ZevrikLime,
    onSecondary = ZevrikCharcoal,
    secondaryContainer = ZevrikSurfaceSubtle,
    onSecondaryContainer = ZevrikCharcoal,
    tertiary = ZevrikLimeText,
    onTertiary = Color.White,
    tertiaryContainer = ZevrikLimeTint,
    onTertiaryContainer = ZevrikCharcoal,
    background = ZevrikIvory,
    onBackground = ZevrikTextPrimary,
    surface = ZevrikSurface,
    onSurface = ZevrikTextPrimary,
    surfaceVariant = ZevrikSurface,
    onSurfaceVariant = ZevrikTextSecondary,
    surfaceContainerLowest = ZevrikSurface,
    surfaceContainerLow = ZevrikSurfaceSubtle,
    surfaceContainer = ZevrikSurface,
    surfaceContainerHigh = ZevrikSurfaceSubtle,
    surfaceContainerHighest = ZevrikSurfaceElevated,
    outline = ZevrikHairline,
    outlineVariant = ZevrikSurfaceElevated,
    error = ZevrikCoral,
    onError = Color.White,
    errorContainer = ZevrikCoralTint,
    onErrorContainer = ZevrikCoral
)

private val ZevrikShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZevrikTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZevrikLightColorScheme,
        typography = ZevrikTypography,
        shapes = ZevrikShapes,
        content = content
    )
}
