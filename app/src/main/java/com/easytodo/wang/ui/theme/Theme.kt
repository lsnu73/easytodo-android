package com.easytodo.wang.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF6D4C41),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF5E6DE),
    onPrimaryContainer = Color(0xFF3B1D15),
    secondary = Color(0xFF5A6B58),
    background = Color(0xFFF7F3EC),
    surface = Color(0xFFFFFBF5),
    surfaceVariant = Color(0xFFEDE5D9),
    onSurface = Color(0xFF2B2824),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE5BFAE),
    onPrimary = Color(0xFF44251A),
    primaryContainer = Color(0xFF5D3B2E),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFFBEC9B8),
    background = Color(0xFF1B1916),
    surface = Color(0xFF24211D),
    surfaceVariant = Color(0xFF3B352E),
    onSurface = Color(0xFFEDE1D4),
)

@Composable
fun EasyTodoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
