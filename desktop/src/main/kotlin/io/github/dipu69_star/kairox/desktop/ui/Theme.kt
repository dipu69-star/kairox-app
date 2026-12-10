package io.github.dipu69_star.kairox.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** KaiRox identity: sky blue + white on a clean dark surface. No red.
 *  Same palette as the Android app's Theme.kt. */
val SkyBlue = Color(0xFF38BDF8)
val SkyDeep = Color(0xFF0284C7)
val InkDark = Color(0xFF0B1120)
val InkPanel = Color(0xFF131C2E)
val InkPanel2 = Color(0xFF1B2740)

private val KaiRoxDarkScheme = darkColorScheme(
    primary = SkyBlue,
    onPrimary = Color(0xFF06283D),
    secondary = SkyBlue.copy(alpha = 0.85f),
    background = InkDark,
    onBackground = Color(0xFFF1F5F9),
    surface = InkPanel,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = InkPanel2,
    onSurfaceVariant = Color(0xFFB6C2D2),
    outline = Color(0xFF2A3A52),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

@Composable
fun KaiRoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KaiRoxDarkScheme, content = content)
}
