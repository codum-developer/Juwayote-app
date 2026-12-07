package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JuwayoteColorScheme = darkColorScheme(
    primary = JuwayotePalette.Primary,
    onPrimary = JuwayotePalette.TextMain,
    primaryContainer = JuwayotePalette.PrimaryDark,
    onPrimaryContainer = JuwayotePalette.TextMain,
    secondary = JuwayotePalette.Secondary,
    onSecondary = JuwayotePalette.BgPageSolid,
    tertiary = JuwayotePalette.AccentGold,
    onTertiary = JuwayotePalette.TextMain,
    background = JuwayotePalette.BgPage,
    onBackground = JuwayotePalette.TextMain,
    surface = JuwayotePalette.BgCard,
    onSurface = JuwayotePalette.TextMain,
    surfaceVariant = JuwayotePalette.BgSubtle,
    onSurfaceVariant = JuwayotePalette.TextMuted,
    outline = JuwayotePalette.Border,
    error = JuwayotePalette.Danger,
    onError = JuwayotePalette.TextMain
)

val JuwayoteShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun JuwayoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JuwayoteColorScheme,
        typography = JuwayoteTypography,
        shapes = JuwayoteShapes,
        content = content
    )
}
