package com.nfctagworkbench.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object WorkbenchColors {
    val Canvas = Color(0xFFF5F7F5)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFEEF2EE)
    val Border = Color(0xFFD8E0DA)
    val InkPrimary = Color(0xFF16201B)
    val InkSecondary = Color(0xFF4D5C54)
    val Accent = Color(0xFF176948)
    val AccentSoft = Color(0xFFE5F3EC)
    val Caution = Color(0xFFB54708)
    val CautionSoft = Color(0xFFFEF0E3)
    val Danger = Color(0xFFB42318)
    val DangerSoft = Color(0xFFFEECEB)
}

private val LightColors = lightColorScheme(
    primary = WorkbenchColors.Accent,
    onPrimary = Color.White,
    primaryContainer = WorkbenchColors.AccentSoft,
    onPrimaryContainer = Color(0xFF0C3B27),
    secondary = Color(0xFF33473E),
    onSecondary = Color.White,
    secondaryContainer = WorkbenchColors.SurfaceMuted,
    onSecondaryContainer = WorkbenchColors.InkPrimary,
    background = WorkbenchColors.Canvas,
    onBackground = WorkbenchColors.InkPrimary,
    surface = WorkbenchColors.Surface,
    onSurface = WorkbenchColors.InkPrimary,
    surfaceVariant = WorkbenchColors.SurfaceMuted,
    onSurfaceVariant = WorkbenchColors.InkSecondary,
    outline = WorkbenchColors.Border,
    error = WorkbenchColors.Danger,
    onError = Color.White,
    errorContainer = WorkbenchColors.DangerSoft,
    onErrorContainer = Color(0xFF7A1710)
)

private val WorkbenchTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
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
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun NfcTagWorkbenchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = WorkbenchTypography,
        content = content
    )
}
