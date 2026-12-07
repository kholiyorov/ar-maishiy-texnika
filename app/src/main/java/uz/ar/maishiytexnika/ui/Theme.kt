package uz.ar.maishiytexnika.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFF1565C0)
val BrandDark = Color(0xFF0D3C78)
val Accent = Color(0xFFFFB300)

private val colors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FA),
    onPrimaryContainer = BrandDark,
    secondary = Accent,
    onSecondary = Color(0xFF1F1A00),
    background = Color(0xFFF4F6FA),
    surface = Color.White,
    error = Color(0xFFD32F2F),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
