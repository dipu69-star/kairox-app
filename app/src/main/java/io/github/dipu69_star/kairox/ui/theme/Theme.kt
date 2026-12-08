package io.github.dipu69_star.kairox.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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

/** KaiRox identity: sky blue + white on a clean dark-first surface. No red. */
val SkyBlue = Color(0xFF38BDF8)
val SkyDeep = Color(0xFF0284C7)
val InkDark = Color(0xFF0B1120)
val InkPanel = Color(0xFF131C2E)
val InkPanel2 = Color(0xFF1B2740)
val PaperLight = Color(0xFFF6F9FC)
val PaperPanel = Color(0xFFFFFFFF)

data class AccentPreset(val name: String, val color: Color)

val AccentPresets = listOf(
    AccentPreset("Sky Blue", SkyBlue),
    AccentPreset("White Ice", Color(0xFFE0F2FE)),
    AccentPreset("Violet", Color(0xFF8B5CF6)),
    AccentPreset("Emerald", Color(0xFF34D399)),
    AccentPreset("Amber", Color(0xFFFBBF24)),
    AccentPreset("Pink", Color(0xFFF472B6)),
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

@Composable
fun KaiRoxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: Color = SkyBlue,
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF06283D),
            secondary = accent.copy(alpha = 0.85f),
            background = InkDark,
            onBackground = Color(0xFFF1F5F9),
            surface = InkPanel,
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = InkPanel2,
            onSurfaceVariant = Color(0xFFB6C2D2),
            outline = Color(0xFF2A3A52)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = SkyDeep,
            background = PaperLight,
            onBackground = Color(0xFF0F172A),
            surface = PaperPanel,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE8EFF6),
            onSurfaceVariant = Color(0xFF51637A),
            outline = Color(0xFFCBD8E4)
        )
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}
