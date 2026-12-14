package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TuniDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldSurfaceHigh,
    onPrimaryContainer = EmeraldMintText,
    secondary = AmberGold,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = AmberContainer,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = TealAccent,
    onTertiary = Color(0xFF00201C),
    background = EmeraldDeepBg,
    onBackground = EmeraldMintText,
    surface = EmeraldSurface,
    onSurface = EmeraldMintText,
    surfaceVariant = EmeraldSurfaceHigh,
    onSurfaceVariant = EmeraldSoftText,
    outline = EmeraldCardBorder,
    error = RoseAlert,
    onError = Color.White,
    errorContainer = RoseSurface,
    onErrorContainer = Color(0xFFFECDD3)
)

val TuniShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun TuniTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TuniDarkColorScheme,
        typography = TuniTypography,
        shapes = TuniShapes,
        content = content
    )
}
