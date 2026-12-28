package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = TallyRed,
    onPrimary = Color.White,
    primaryContainer = TallyRedContainer,
    onPrimaryContainer = Color(0xFFFFDADE),
    secondary = BroadcastTeal,
    onSecondary = Color(0xFF042620),
    secondaryContainer = BroadcastTealContainer,
    onSecondaryContainer = Color(0xFFB5FFF1),
    tertiary = StudioAmber,
    onTertiary = Color(0xFF281A04),
    tertiaryContainer = StudioAmberContainer,
    onTertiaryContainer = Color(0xFFFFE5B8),
    background = StudioObsidian,
    onBackground = InkPrimary,
    surface = StudioSurface,
    onSurface = InkPrimary,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color(0xFF07090D),
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceVariant,
    surfaceContainerHigh = StudioSurfaceElevated,
    surfaceContainerHighest = Color(0xFF2B3347),
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF330606)
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FocoScriptTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = AppTypography,
        shapes = StudioShapes,
        content = content
    )
}
