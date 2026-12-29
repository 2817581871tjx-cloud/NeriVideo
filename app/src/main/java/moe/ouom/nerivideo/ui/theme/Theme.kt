package moe.ouom.nerivideo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 配色沿用 NeriPlayer 的 Clean 深色中性色（背景 #0E0E10、卡片 #17171A/#1B1B1E/#212125），
 * 主色取 Neri 风格的淡紫，强调色取粉色。
 */
private val NeriDarkColors = darkColorScheme(
    primary = Color(0xFFC9B8FF),
    onPrimary = Color(0xFF2B1B57),
    primaryContainer = Color(0xFF453378),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFFFFB3C8),
    onSecondary = Color(0xFF571D31),
    secondaryContainer = Color(0xFF412A36),
    onSecondaryContainer = Color(0xFFFFD9E3),
    tertiary = Color(0xFF8ED6E8),
    onTertiary = Color(0xFF00363F),
    background = Color(0xFF0E0E10),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF0E0E10),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF2A2A2F),
    onSurfaceVariant = Color(0xFFADADB5),
    surfaceContainerLowest = Color(0xFF09090B),
    surfaceContainerLow = Color(0xFF17171A),
    surfaceContainer = Color(0xFF1B1B1E),
    surfaceContainerHigh = Color(0xFF212125),
    surfaceContainerHighest = Color(0xFF2A2A2F),
    outline = Color(0xFF8A8A93),
    outlineVariant = Color(0xFF2E2E34),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color.Black,
)

private val NeriTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun NeriVideoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NeriDarkColors,
        typography = NeriTypography,
        content = content,
    )
}