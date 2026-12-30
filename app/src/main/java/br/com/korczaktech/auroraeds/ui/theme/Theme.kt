package br.com.korczaktech.auroraeds.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AuroraColors = darkColorScheme(
    primary = Color(0xFF9B8CFF),
    secondary = Color(0xFF79D7C8),
    background = Color(0xFF101116),
    surface = Color(0xFF191B23),
    surfaceVariant = Color(0xFF252833),
    onSurface = Color(0xFFE8E8EF)
)

@Composable
fun AuroraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AuroraColors, content = content)
}
