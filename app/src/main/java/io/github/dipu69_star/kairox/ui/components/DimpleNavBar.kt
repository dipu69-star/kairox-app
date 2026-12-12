package io.github.dipu69_star.kairox.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

data class DimpleTab<T>(val key: T, val label: String, val icon: ImageVector)

/**
 * Dimple / water-drop bottom tab bar: the selected icon rises in a sky-blue
 * circle into a smooth notch (dimple) carved in the top edge of the bar.
 * The notch and circle glide between tabs with a spring. Pure Compose
 * Canvas + layout animation, no extra dependencies, cheap on low-end phones.
 */
@Composable
fun <T> DimpleNavBar(
    tabs: List<DimpleTab<T>>,
    current: T,
    modifier: Modifier = Modifier,
    onTab: (T) -> Unit
) {
    val selectedIndex = tabs.indexOfFirst { it.key == current }.coerceAtLeast(0)
    val animIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dimpleIndex"
    )
    val barColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
    val accent = Color(0xFF38BDF8)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .height(78.dp)
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val tabWidthPx = widthPx / tabs.size
        val centerX = tabWidthPx * (animIndex + 0.5f)
        val barTopPx = with(density) { 26.dp.toPx() }
        val barHeightPx = with(density) { 52.dp.toPx() }
        val notchHalfPx = with(density) { 42.dp.toPx() }
        val notchDepthPx = with(density) { 22.dp.toPx() }
        val cornerPx = with(density) { 26.dp.toPx() }

        // Bar with animated dimple notch on its top edge.
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val top = barTopPx
            val bottom = top + barHeightPx
            val cx = centerX.coerceIn(notchHalfPx, w - notchHalfPx)
            val path = Path().apply {
                moveTo(cornerPx, top)
                lineTo(cx - notchHalfPx, top)
                // Smooth water-drop dip into the bar and back out.
                cubicTo(
                    cx - notchHalfPx * 0.55f, top,
                    cx - notchHalfPx * 0.62f, top + notchDepthPx,
                    cx, top + notchDepthPx
                )
                cubicTo(
                    cx + notchHalfPx * 0.62f, top + notchDepthPx,
                    cx + notchHalfPx * 0.55f, top,
                    cx + notchHalfPx, top
                )
                lineTo(w - cornerPx, top)
                quadraticBezierTo(w, top, w, top + cornerPx)
                lineTo(w, bottom - cornerPx)
                quadraticBezierTo(w, bottom, w - cornerPx, bottom)
                lineTo(cornerPx, bottom)
                quadraticBezierTo(0f, bottom, 0f, bottom - cornerPx)
                lineTo(0f, top + cornerPx)
                quadraticBezierTo(0f, top, cornerPx, top)
                close()
            }
            drawPath(path, barColor)
        }

        // Rising selected circle, gliding with the notch.
        val circleSize = 52.dp
        val circlePx = with(density) { circleSize.toPx() }
        Surface(
            shape = CircleShape,
            color = accent,
            shadowElevation = 8.dp,
            modifier = Modifier
                .offset {
                    IntOffset(
                        (centerX - circlePx / 2f).roundToInt(),
                        0
                    )
                }
                .size(circleSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    tabs[selectedIndex].icon,
                    contentDescription = tabs[selectedIndex].label,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Tab touch targets + labels/icons.
        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val rise by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "tabRise$index"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onTab(tab.key) }
                        .padding(top = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!selected) {
                        Icon(
                            tab.icon,
                            contentDescription = tab.label,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .offset { IntOffset(0, (-6 * rise).roundToInt()) }
                                .size(22.dp)
                        )
                    }
                    Text(
                        tab.label,
                        color = if (selected) accent
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(top = if (selected) 20.dp else 2.dp)
                    )
                }
            }
        }
    }
}
