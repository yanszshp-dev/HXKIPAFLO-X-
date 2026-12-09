package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MonochromeGlassColorScheme = lightColorScheme(
    primary = Obsidian,
    onPrimary = PureWhite,
    primaryContainer = FrostedSurface,
    onPrimaryContainer = Obsidian,
    secondary = Charcoal,
    onSecondary = PureWhite,
    secondaryContainer = SoftAsh,
    onSecondaryContainer = Charcoal,
    tertiary = SlateGray,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = Obsidian,
    surface = PureWhite,
    onSurface = Obsidian,
    surfaceVariant = PearlBackground,
    onSurfaceVariant = SlateGray,
    outline = HairlineBorder,
    outlineVariant = SoftAsh,
    error = Obsidian,
    onError = PureWhite,
    errorContainer = StatusErrorBg,
    onErrorContainer = Obsidian
)

val HxkShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun HxkipafloxTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MonochromeGlassColorScheme,
        typography = HxkTypography,
        shapes = HxkShapes,
        content = content
    )
}
