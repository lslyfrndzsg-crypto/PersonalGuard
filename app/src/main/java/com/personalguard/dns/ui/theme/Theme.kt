package com.personalguard.dns.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object GuardColors {
    val BgObsidian = Color(0xFF0A0E17)
    val SurfaceCard = Color(0xFF121926)
    val SurfaceElevated = Color(0xFF192336)
    val BorderSubtle = Color(0xFF233047)
    val ShieldEmerald = Color(0xFF10B981)
    val ShieldEmeraldDark = Color(0xFF064E3B)
    val PauseAmber = Color(0xFFF59E0B)
    val PauseAmberDark = Color(0xFF451A03)
    val AlertCrimson = Color(0xFFEF4444)
    val AlertCrimsonDark = Color(0xFF450A0A)
    val AccentCyan = Color(0xFF38BDF8)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val DarkColorScheme = darkColorScheme(
    primary = GuardColors.ShieldEmerald,
    onPrimary = Color(0xFF031A12),
    primaryContainer = GuardColors.ShieldEmeraldDark,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = GuardColors.AccentCyan,
    onSecondary = Color(0xFF051C29),
    tertiary = GuardColors.PauseAmber,
    onTertiary = Color(0xFF241100),
    error = GuardColors.AlertCrimson,
    onError = Color.White,
    background = GuardColors.BgObsidian,
    onBackground = GuardColors.TextPrimary,
    surface = GuardColors.SurfaceCard,
    onSurface = GuardColors.TextPrimary,
    surfaceVariant = GuardColors.SurfaceElevated,
    onSurfaceVariant = GuardColors.TextSecondary,
    outline = GuardColors.BorderSubtle
)

private val GuardTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun PersonalGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = GuardTypography,
        content = content
    )
}
