package com.mangotini.lasttime.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Paper = Color(0xFFFBF7EF)
val PaperSurface = Color(0xFFFFFDF8)
val PaperVariant = Color(0xFFF3ECDF)
val Ink = Color(0xFF24211C)
val InkSoft = Color(0xFF655F55)
val Teal = Color(0xFF1F625B)
val TealDeep = Color(0xFF123F3A)
val TealSoft = Color(0xFFCDEAE4)
val SandLine = Color(0xFFE4DACA)
val Warning = Color(0xFF8A5200)
val WarningContainer = Color(0xFFFFE3AD)
val WarningLine = Color(0xFFE3B45F)
val RedContainer = Color(0xFFFFDAD5)
val RedInk = Color(0xFF7A1E17)
val RedLine = Color(0xFFE7A098)

private val LastTimeColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = TealSoft,
    onPrimaryContainer = TealDeep,
    secondary = Color(0xFF6A5D45),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E2C8),
    onSecondaryContainer = Color(0xFF3E3320),
    tertiary = Color(0xFF7A5A3A),
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = PaperSurface,
    onSurface = Ink,
    surfaceVariant = PaperVariant,
    onSurfaceVariant = InkSoft,
    outline = Color(0xFF8C8375),
    outlineVariant = SandLine,
    error = Color(0xFFA23A30),
    onError = Color.White,
    errorContainer = RedContainer,
    onErrorContainer = RedInk
)

private val LastTimeTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
)

private val LastTimeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun LastTimeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LastTimeColors,
        typography = LastTimeTypography,
        shapes = LastTimeShapes,
        content = content
    )
}
