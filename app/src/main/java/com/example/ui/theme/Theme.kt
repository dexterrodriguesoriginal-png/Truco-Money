package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val TrucoMoneyColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = Color(0xFF1A1300),
    primaryContainer = Color(0xFF3E300B),
    onPrimaryContainer = GoldAccent,
    secondary = FeltEmerald,
    onSecondary = TextCream,
    secondaryContainer = BotecoCardDark,
    onSecondaryContainer = TextCream,
    tertiary = AmberWarm,
    onTertiary = Color.White,
    background = BotecoBgDark,
    onBackground = TextCream,
    surface = BotecoSurfaceDark,
    onSurface = TextCream,
    surfaceVariant = BotecoCardDark,
    onSurfaceVariant = TextMuted,
    error = CrimsonTruco,
    onError = Color.White
)

@Composable
fun TrucoMoneyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TrucoMoneyColorScheme,
        typography = Typography,
        content = content
    )
}
