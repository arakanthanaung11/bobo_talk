package com.mgta.bobotalk.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MintPrimary = Color(0xFF2FA36B)
val MintContainer = Color(0xFFCFF7DF)
val OrangeSecondary = Color(0xFFFF8A3D)
val CreamBackground = Color(0xFFF4FFF8)
val DeepGreen = Color(0xFF17352A)

private val LightColors = lightColorScheme(
    primary = MintPrimary,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = DeepGreen,
    secondary = OrangeSecondary,
    onSecondary = Color.White,
    background = CreamBackground,
    onBackground = DeepGreen,
    surface = Color.White,
    onSurface = DeepGreen,
    surfaceVariant = Color(0xFFE3F6EA),
    onSurfaceVariant = Color(0xFF3E5C4E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FE3B1),
    onPrimary = DeepGreen,
    primaryContainer = Color(0xFF1E5C40),
    onPrimaryContainer = Color(0xFFCFF7DF),
    secondary = Color(0xFFFFB37A),
    onSecondary = Color(0xFF4A2600),
    background = Color(0xFF0E211A),
    onBackground = Color(0xFFE4FFF0),
    surface = Color(0xFF17352A),
    onSurface = Color(0xFFE4FFF0),
    surfaceVariant = Color(0xFF21473A),
    onSurfaceVariant = Color(0xFFBFE9D2)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
)

@Composable
fun BoBoTalkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
