package com.propdf.editor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.propdf.editor.data.AppThemeMode

private val AdobeRed = Color(0xFFDC2626)
private val DeepSlate = Color(0xFF0F172A)

private val LightColors = lightColorScheme(
    primary = AdobeRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEE2E2),
    onPrimaryContainer = Color(0xFF7F1D1D),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = DeepSlate,
    surface = Color.White,
    onSurface = DeepSlate,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFEF4444),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7F1D1D),
    onPrimaryContainer = Color(0xFFFECACA),
    secondary = Color(0xFF60A5FA),
    onSecondary = DeepSlate,
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1)
)

private val SepiaColors = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = Color(0xFF92400E),
    onSecondary = Color.White,
    background = Color(0xFFFDF6E3),
    onBackground = Color(0xFF3E2723),
    surface = Color(0xFFFAF0D7),
    onSurface = Color(0xFF3E2723),
    surfaceVariant = Color(0xFFEEE2C5),
    onSurfaceVariant = Color(0xFF5D4037)
)

@Composable
fun ProPdfTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val colors = when (themeMode) {
        AppThemeMode.LIGHT -> LightColors
        AppThemeMode.DARK -> DarkColors
        AppThemeMode.SEPIA -> SepiaColors
    }

    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
