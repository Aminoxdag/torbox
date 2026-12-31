package com.torbox.manager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.torbox.manager.data.local.ThemeMode

object TorboxColors {
    val Primary = Color(0xFF00D68F)
    val Secondary = Color(0xFF087F5B)
    val Background = Color(0xFF07110D)
    val Surface = Color(0xFF101C16)
    val Card = Color(0xFF14241B)
    val CardElevated = Color(0xFF1A2E22)
    val Text = Color(0xFFF5FFF8)
    val SecondaryText = Color(0xFF91A69A)
    val Outline = Color(0xFF23402F)
    val Danger = Color(0xFFFF6B6B)
    val Warning = Color(0xFFFFC24B)
    val Info = Color(0xFF4CC9F0)
}

private val darkScheme = darkColorScheme(
    primary = TorboxColors.Primary,
    onPrimary = Color(0xFF032117),
    secondary = TorboxColors.Secondary,
    onSecondary = Color.White,
    background = TorboxColors.Background,
    onBackground = TorboxColors.Text,
    surface = TorboxColors.Surface,
    onSurface = TorboxColors.Text,
    surfaceVariant = TorboxColors.Card,
    onSurfaceVariant = TorboxColors.SecondaryText,
    outline = TorboxColors.Outline,
    error = TorboxColors.Danger
)

private val amoledScheme = darkScheme.copy(
    background = Color.Black,
    surface = Color(0xFF050A07),
    surfaceVariant = Color(0xFF0B1710)
)

private val lightScheme = lightColorScheme(
    primary = TorboxColors.Secondary,
    onPrimary = Color.White,
    secondary = TorboxColors.Primary,
    background = Color(0xFFF2F7F3),
    onBackground = Color(0xFF0B2016),
    surface = Color.White,
    onSurface = Color(0xFF0B2016),
    surfaceVariant = Color(0xFFE2EFE6),
    onSurfaceVariant = Color(0xFF476354),
    outline = Color(0xFFB9D2C1),
    error = Color(0xFFC62828)
)

private val typography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 21.sp, lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, letterSpacing = 0.6.sp
    )
)

@Composable
fun TorboxManagerTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val scheme = when (mode) {
        ThemeMode.DARK -> darkScheme
        ThemeMode.AMOLED -> amoledScheme
        ThemeMode.LIGHT -> lightScheme
    }
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = mode != ThemeMode.LIGHT || !isSystemInDarkTheme()
