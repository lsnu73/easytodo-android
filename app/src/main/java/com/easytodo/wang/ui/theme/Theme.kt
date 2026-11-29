package com.easytodo.wang.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

object EasyTodoColors {
    val Wood1 = Color(0xFF8A6240)
    val Wood2 = Color(0xFF6B4A2F)
    val Wood3 = Color(0xFF54371F)
    val Paper = Color(0xFFF8F3E6)
    val Paper2 = Color(0xFFEFE7D2)
    val Paper3 = Color(0xFFE4D7BA)
    val PaperBorder = Color(0xFFD8CCB0)
    val Ink = Color(0xFF33291F)
    val Ink2 = Color(0xFF6B5B48)
    val Ink3 = Color(0xFFA5947C)
    val Red = Color(0xFFB03A3A)
    val Green = Color(0xFF3E7A5E)
    val Blue = Color(0xFF2F5D8A)
    val Brass = Color(0xFFC9A227)
    val BrassLight = Color(0xFFE8C95A)
    val PaperText = Color(0xFFFDFBF4)
}

private val LightColors = lightColorScheme(
    primary = EasyTodoColors.Brass,
    onPrimary = EasyTodoColors.Ink,
    primaryContainer = EasyTodoColors.BrassLight,
    onPrimaryContainer = EasyTodoColors.Ink,
    secondary = EasyTodoColors.Green,
    onSecondary = Color.White,
    background = EasyTodoColors.Wood1,
    onBackground = EasyTodoColors.PaperText,
    surface = EasyTodoColors.Paper,
    onSurface = EasyTodoColors.Ink,
    surfaceVariant = EasyTodoColors.Paper2,
    onSurfaceVariant = EasyTodoColors.Ink2,
    outline = EasyTodoColors.Ink3,
    error = EasyTodoColors.Red,
)

private val DarkColors = darkColorScheme(
    primary = EasyTodoColors.BrassLight,
    onPrimary = EasyTodoColors.Ink,
    primaryContainer = Color(0xFF6B551B),
    onPrimaryContainer = EasyTodoColors.PaperText,
    secondary = Color(0xFF9AC4AA),
    onSecondary = EasyTodoColors.Ink,
    background = Color(0xFF2B1D12),
    onBackground = EasyTodoColors.PaperText,
    surface = Color(0xFFE8DFC9),
    onSurface = EasyTodoColors.Ink,
    surfaceVariant = Color(0xFFD8CCB0),
    onSurfaceVariant = EasyTodoColors.Ink2,
    outline = EasyTodoColors.Ink2,
    error = Color(0xFFE07575),
)

private val DefaultTypography = Typography()

private val EasyTodoTypography = Typography(
    titleLarge = DefaultTypography.titleLarge.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = DefaultTypography.titleMedium.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
    ),
    labelLarge = DefaultTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun EasyTodoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) DarkColors else LightColors,
        typography = EasyTodoTypography,
        shapes = Shapes(small = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)),
        content = content,
    )
}
