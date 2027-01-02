package com.torbox.manager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.torbox.manager.R
import com.torbox.manager.data.local.ThemeMode
import com.torbox.manager.ui.AppLanguage

object TorboxColors {
    val Primary = Color(0xFF1B9E73)
    val Secondary = Color(0xFF0C5C44)
    val Background = Color(0xFF040705)
    val Surface = Color(0xFF0B120E)
    val Card = Color(0xFF121B15)
    val CardElevated = Color(0xFF15201A)
    val Text = Color(0xFFF0F5F1)
    val SecondaryText = Color(0xFFA0B3A7)
    val Outline = Color(0xFF22332A)
    val Danger = Color(0xFFF87171)
    val Warning = Color(0xFFFBBF24)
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

private val arabicFont = FontFamily(
    Font(R.font.ibm_plex_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_arabic_bold, FontWeight.Bold)
)

private val englishFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

private fun typographyFor(fontFamily: FontFamily): Typography {
    val typography = Typography(
    displaySmall = TextStyle(
        fontFamily = fontFamily, fontWeight = FontWeight.Bold,
        fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = fontFamily, fontWeight = FontWeight.Bold,
        fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = fontFamily, fontWeight = FontWeight.Bold,
        fontSize = 21.sp, lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = fontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = fontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(fontFamily = fontFamily, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = fontFamily, fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(
        fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = fontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, letterSpacing = 0.6.sp
    )
    )
    return typography.copy(
        displayLarge = typography.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = typography.displayMedium.copy(fontFamily = fontFamily),
        headlineLarge = typography.headlineLarge.copy(fontFamily = fontFamily),
        titleSmall = typography.titleSmall.copy(fontFamily = fontFamily),
        labelMedium = typography.labelMedium.copy(fontFamily = fontFamily)
    )
}

private val arabicTypography = typographyFor(arabicFont)
private val englishTypography = typographyFor(englishFont)

@Composable
fun TorboxManagerTheme(mode: ThemeMode, language: AppLanguage, content: @Composable () -> Unit) {
    val scheme = when (mode) {
        ThemeMode.DARK -> darkScheme
        ThemeMode.AMOLED -> amoledScheme
        ThemeMode.LIGHT -> lightScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = if (language == AppLanguage.ARABIC) arabicTypography else englishTypography,
        content = content
    )
}

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = mode != ThemeMode.LIGHT || !isSystemInDarkTheme()
