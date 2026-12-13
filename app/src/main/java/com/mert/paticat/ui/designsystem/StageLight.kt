package com.mert.paticat.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.mert.paticat.ui.theme.Kittie
import kotlin.math.cos
import kotlin.math.sin

/** A printed sunburst behind the subject. Only the small glints move. */
@Composable
internal fun StageLight(modifier: Modifier, color: Color, glints: Boolean = true) {
    val c = Kittie.colors
    val clock = if (glints) rememberFrameSeconds() else null
    Canvas(modifier.drawWithCache {
        val r = size.minDimension * 0.64f
        val light = Brush.radialGradient(listOf(color.copy(alpha = if (c.isDark) 0.27f else 0.42f),
            color.copy(alpha = 0f)), size.center, r.coerceAtLeast(1f))
        val bounds = Rect(size.center, r)
        val rays = Path().apply {
            repeat(16) { i ->
                moveTo(bounds.center.x, bounds.center.y)
                arcTo(bounds, i * 22.5f, 10f, false)
                close()
            }
        }
        onDrawBehind {
            drawRect(light)
            drawPath(rays, light, alpha = 0.68f)
        }
    }) {
        if (!glints) return@Canvas
        repeat(8) { i ->
            val a = i * 0.7854f + 0.32f
            val p = center + Offset(cos(a), sin(a)) * size.minDimension * 0.43f
            val glow = 0.5f + 0.5f * sin((clock?.value ?: 0f) * 1.9f + i * 4f)
            drawSparkle(p, (3f + 5f * glow).dp.toPx(), color.copy(alpha = 0.35f + 0.6f * glow))
        }
    }
}
