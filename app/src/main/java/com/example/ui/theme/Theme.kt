package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CroakRushColorScheme = darkColorScheme(
    primary = FrogEmerald,
    onPrimary = MidnightSky,
    secondary = TonguePink,
    onSecondary = HudWhite,
    tertiary = TaxiGold,
    onTertiary = MidnightSky,
    background = MidnightSky,
    onBackground = HudWhite,
    surface = TwilightSlate,
    onSurface = HudWhite,
    surfaceVariant = CardDark,
    onSurfaceVariant = HudMuted,
    error = DangerRed,
    onError = HudWhite
)

private val CroakRushShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CroakRushColorScheme,
        typography = Typography,
        shapes = CroakRushShapes,
        content = content
    )
}
