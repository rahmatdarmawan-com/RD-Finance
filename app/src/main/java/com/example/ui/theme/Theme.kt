package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val RdLightColorScheme = lightColorScheme(
    primary = RdGreen,
    onPrimary = RdPaper,
    primaryContainer = RdLime,
    onPrimaryContainer = ForestInk,
    secondary = RdDeep,
    onSecondary = RdPaper,
    secondaryContainer = RdMint,
    onSecondaryContainer = ForestInk,
    tertiary = RdSage,
    onTertiary = ForestInk,
    tertiaryContainer = RdSurfaceSubtle,
    onTertiaryContainer = ForestInk,
    background = RdPaper,
    onBackground = ForestInk,
    surface = RdSurfaceWhite,
    onSurface = ForestInk,
    surfaceVariant = RdSurfaceVariant,
    onSurfaceVariant = RdMutedInk,
    surfaceContainerLowest = RdSurfaceWhite,
    surfaceContainerLow = RdPaper,
    surfaceContainer = RdSurfaceSubtle,
    surfaceContainerHigh = RdSurfaceVariant,
    surfaceContainerHighest = RdMint.copy(alpha = 0.55f),
    outline = RdOutline,
    outlineVariant = RdOutlineVariant,
    error = RdNegative,
    onError = RdSurfaceWhite,
    errorContainer = RdNegativeContainer,
    onErrorContainer = RdNegative
)

val RdShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/** Allows honoring user's Reduce Motion preference across animations. */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun RdFinanceTheme(
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(
            colorScheme = RdLightColorScheme,
            typography = RdTypography,
            shapes = RdShapes,
            content = content
        )
    }
}
