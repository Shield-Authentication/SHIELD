package com.group20.shield.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * SHIELD palette: Midnight surfaces, Cyan primary, blue biometric actions,
 * green success and red destructive actions only.
 */
object ShieldColors {
    val Midnight = Color(0xFF0B1220)
    val Surface = Color(0xFF131C2E)
    val Card = Color(0xFF1A2438)
    val CardRaised = Color(0xFF223049)
    val Cyan = Color(0xFF22D3EE)
    val CyanDeep = Color(0xFF0E7490)
    val Blue = Color(0xFF3B82F6)
    val Text = Color(0xFFE6EDF7)
    val Muted = Color(0xFF93A4BF)
    val Green = Color(0xFF34D399)
    val Amber = Color(0xFFF59E0B)
    val Red = Color(0xFFEF4444)
    val Divider = Color(0xFF27344B)
}

private val scheme = darkColorScheme(
    primary = ShieldColors.Cyan,
    onPrimary = ShieldColors.Midnight,
    secondary = ShieldColors.Blue,
    background = ShieldColors.Midnight,
    onBackground = ShieldColors.Text,
    surface = ShieldColors.Surface,
    onSurface = ShieldColors.Text,
    surfaceVariant = ShieldColors.Card,
    onSurfaceVariant = ShieldColors.Muted,
    error = ShieldColors.Red
)

private val typography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = ShieldColors.Text),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = ShieldColors.Text),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = ShieldColors.Text),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, color = ShieldColors.Text),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = ShieldColors.Muted),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ShieldColors.Text),
    labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ShieldColors.Muted)
)

@Composable
fun ShieldTheme(@Suppress("UNUSED_PARAMETER") dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
