package com.mindvault.desktop.ui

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

internal object VaultColors {
    val Ink = Color(0xFF20201D)
    val Paper = Color(0xFFF8F8F5)
    val Surface = Color(0xFFFFFFFF)
    val Mist = Color(0xFFF0F0EB)
    val Rule = Color(0xFFE3E3DC)
    val Muted = Color(0xFF6F706A)
    val Accent = Color(0xFF365C49)
    val DarkInk = Color(0xFFEAEAE4)
    val DarkPaper = Color(0xFF181916)
    val DarkSurface = Color(0xFF20211D)
    val DarkMist = Color(0xFF2A2C27)
    val DarkRule = Color(0xFF393B35)
    val DarkMuted = Color(0xFFB7B8B0)
    val DarkAccent = Color(0xFF9FCDB1)
}

internal val VaultTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
)

private val LightScheme = lightColorScheme(
    primary = VaultColors.Accent, onPrimary = Color.White,
    background = VaultColors.Paper, onBackground = VaultColors.Ink,
    surface = VaultColors.Surface, onSurface = VaultColors.Ink,
    surfaceVariant = VaultColors.Mist, onSurfaceVariant = VaultColors.Muted,
    outline = VaultColors.Rule
)

private val DarkScheme = darkColorScheme(
    primary = VaultColors.DarkAccent, onPrimary = Color(0xFF122218),
    background = VaultColors.DarkPaper, onBackground = VaultColors.DarkInk,
    surface = VaultColors.DarkSurface, onSurface = VaultColors.DarkInk,
    surfaceVariant = VaultColors.DarkMist, onSurfaceVariant = VaultColors.DarkMuted,
    outline = VaultColors.DarkRule
)

@Composable
internal fun MindVaultTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = VaultTypography, content = content)
}
