package com.mert.paticat.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.mert.paticat.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * Living diorama layer drawn over each illustrated scene: the painting stays put, but its
 * light and weather move — dust in the sunbeam, campfire embers, raindrops sliding down
 * the glass, glints on the lake, twinkling stars and the odd shooting star.
 * Coordinates are fractions of the (square, crop-to-fill) scene art.
 */
@Composable
fun SceneAmbience(sceneId: String, modifier: Modifier = Modifier) {
    if (LocalReducedMotion.current) return
    val time by rememberFrameSeconds()
    Canvas(modifier) {
        val t = time
        when (sceneId) {
            "scene_forest_camp" -> campfire(t)
            "scene_rainy_window" -> rainOnGlass(t)
            "scene_pier_sunset" -> lakeGlints(t)
            "scene_night_terrace" -> nightSky(t)
            else -> sunbeamDust(t)
        }
    }
}

/** Deterministic pseudo-random in 0..1 for particle seeds. */
private fun rnd(i: Int, salt: Int = 0): Float {
    val x = sin((i * 127.1f + salt * 311.7f)) * 43758.547f
    return x - kotlin.math.floor(x)
}

private fun DrawScope.sunbeamDust(t: Float) {
    val w = size.width
    val h = size.height
    // Soft breathing light shaft from the window.
    val pulse = 0.1f + 0.035f * sin(t * 0.6f)
    val shaft = Path().apply {
        moveTo(w * 0.04f, h * 0.06f); lineTo(w * 0.3f, h * 0.04f)
        lineTo(w * 0.72f, h * 0.88f); lineTo(w * 0.2f, h * 0.95f); close()
    }
    drawPath(shaft, Brush.verticalGradient(listOf(Color(0xFFFFF3C4).copy(alpha = pulse * 2.2f), Color.Transparent), 0f, h), alpha = 1f)
    for (i in 0 until 20) {
        val sx = rnd(i, 1); val sy = rnd(i, 2); val sp = 0.4f + rnd(i, 3)
        val px = w * (0.06f + 0.5f * sx + 0.25f * sy) + sin(t * 0.35f * sp + i) * w * 0.03f
        val py = h * (0.08f + 0.78f * ((sy + t * 0.012f * sp) % 1f))
        val tw = 0.35f + 0.65f * ((sin(t * 1.7f * sp + i * 2f) + 1f) / 2f)
        val r = (1.4f + 1.8f * rnd(i, 4)).dp.toPx()
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3C4).copy(alpha = 0.5f * tw), Color.Transparent), Offset(px, py), r * 3f), r * 3f, Offset(px, py))
        drawCircle(Color(0xFFFFFBEA).copy(alpha = 0.9f * tw), r, Offset(px, py))
    }
}

private fun DrawScope.campfire(t: Float) {
    val w = size.width
    val h = size.height
    val fire = Offset(w * 0.255f, h * 0.775f)
    val flick = 0.75f + 0.15f * sin(t * 11f) + 0.1f * sin(t * 7.3f + 1f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFC46B).copy(alpha = 0.42f * flick), Color.Transparent), fire, w * 0.2f),
        w * 0.2f, fire
    )
    for (i in 0 until 12) {
        val life = ((t * (0.35f + 0.25f * rnd(i, 5)) + rnd(i, 6)) % 1f)
        val x = fire.x + (rnd(i, 7) - 0.5f) * w * 0.05f + sin(life * 7f + i) * w * 0.035f * life
        val y = fire.y - life * h * 0.42f
        val col = mix(Color(0xFFFFE38A), Color(0xFFF2753A), life)
        drawCircle(col.copy(alpha = (1f - life) * 0.95f), ((1f - life) * 2.4f + 0.8f).dp.toPx(), Offset(x, y))
    }
    // Fireflies blinking between the pines.
    for (i in 0 until 6) {
        val blink = ((sin(t * (1.1f + rnd(i, 8)) + i * 1.9f) + 1f) / 2f).let { it * it * it }
        val x = w * (0.55f + 0.4f * rnd(i, 9)) + sin(t * 0.5f + i) * w * 0.03f
        val y = h * (0.3f + 0.25f * rnd(i, 10)) + sin(t * 0.7f + i * 3f) * h * 0.02f
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFF7E27A).copy(alpha = 0.6f * blink), Color.Transparent), Offset(x, y), 9.dp.toPx()),
            9.dp.toPx(), Offset(x, y)
        )
        drawCircle(Color(0xFFFFF7C2).copy(alpha = blink), 1.8.dp.toPx(), Offset(x, y))
    }
}

private fun DrawScope.rainOnGlass(t: Float) {
    val w = size.width
    val h = size.height
    val left = w * 0.18f
    val right = w * 0.82f
    val top = h * 0.07f
    val bottom = h * 0.55f
    // Fine falling streaks behind the glass.
    for (i in 0 until 18) {
        val p = ((t * (1.1f + rnd(i, 11)) + rnd(i, 12)) % 1f)
        val x = left + (right - left) * rnd(i, 13) - p * w * 0.03f
        val y = top + (bottom - top) * p
        drawLine(Color.White.copy(alpha = 0.28f), Offset(x, y), Offset(x + w * 0.008f, y - h * 0.045f), 1.dp.toPx(), StrokeCap.Round)
    }
    // Fat droplets that cling, then slide in little bursts leaving a trail.
    for (i in 0 until 9) {
        val speed = 0.06f + 0.05f * rnd(i, 14)
        val raw = t * speed + rnd(i, 15)
        val cycle = raw.toInt()
        val p0 = raw - cycle
        val p = (p0 + 0.08f * sin(p0 * 18f + i)).coerceIn(0f, 1f) // stop-start motion
        val x = left + (right - left) * rnd(i + cycle * 13, 16)
        val y = top + (bottom - top) * p
        val trail = h * 0.06f * (0.4f + rnd(i, 17))
        drawLine(Color.White.copy(alpha = 0.32f), Offset(x, (y - trail).coerceAtLeast(top)), Offset(x, y), 1.6.dp.toPx(), StrokeCap.Round)
        val r = (2.2f + 1.4f * rnd(i, 18)).dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.55f), r, Offset(x, y))
        drawCircle(Color(0xFF1E4148).copy(alpha = 0.25f), r, Offset(x, y), style = Stroke(1.dp.toPx()))
        drawCircle(Color.White, r * 0.35f, Offset(x - r * 0.3f, y - r * 0.3f))
    }
}

private fun DrawScope.lakeGlints(t: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until 16) {
        val tw = ((sin(t * (1.4f + rnd(i, 19) * 1.6f) + i * 2.3f) + 1f) / 2f).let { it * it }
        val x = w * (0.28f + 0.44f * rnd(i, 20)) + sin(t * 0.4f + i) * w * 0.01f
        val y = h * (0.36f + 0.1f * rnd(i, 21))
        val len = w * (0.02f + 0.03f * rnd(i, 22)) * (0.5f + tw)
        drawLine(Color(0xFFFFF1C9).copy(alpha = 0.85f * tw), Offset(x - len / 2, y), Offset(x + len / 2, y), 1.8.dp.toPx(), StrokeCap.Round)
        if (tw > 0.8f) drawSparkle(Offset(x, y - 1.dp.toPx()), 4.dp.toPx() * tw, Color.White.copy(alpha = (tw - 0.8f) * 4f))
    }
    // Two gulls gliding across the sky now and then.
    for (i in 0 until 2) {
        val p = ((t * 0.035f + i * 0.5f) % 1f)
        val x = -w * 0.1f + p * w * 1.2f
        val y = h * (0.1f + 0.05f * i) + sin(t * 0.8f + i) * h * 0.012f
        val flap = sin(t * 5f + i * 2f) * 0.5f + 0.5f
        val s = (5f + i * 1.5f).dp.toPx()
        val gull = Path().apply {
            moveTo(x - s, y - s * 0.2f * flap)
            quadraticTo(x - s * 0.5f, y - s * 0.6f * flap, x, y)
            quadraticTo(x + s * 0.5f, y - s * 0.6f * flap, x + s, y - s * 0.2f * flap)
        }
        drawPath(gull, Color(0xFF1E4148).copy(alpha = 0.7f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
    }
}

private fun DrawScope.nightSky(t: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until 14) {
        val x = w * (0.04f + 0.92f * rnd(i, 23))
        val y = h * (0.03f + 0.24f * rnd(i, 24))
        // Leave the moon alone.
        if (x > w * 0.62f && x < w * 0.82f && y < h * 0.2f) continue
        val tw = ((sin(t * (0.9f + rnd(i, 25) * 2f) + i * 1.3f) + 1f) / 2f)
        drawSparkle(Offset(x, y), (2f + 3f * tw * rnd(i, 26)).dp.toPx(), Color(0xFFFFF3C4).copy(alpha = 0.35f + 0.6f * tw))
    }
    // Shooting star every ~9 s.
    val cycle = 9f
    val p = (t % cycle) / 0.9f
    if (p in 0f..1f) {
        val k = (t / cycle).toInt()
        val sx = w * (0.1f + 0.4f * rnd(k, 27))
        val sy = h * (0.04f + 0.08f * rnd(k, 28))
        val head = Offset(sx + p * w * 0.42f, sy + p * h * 0.16f)
        val tail = Offset(head.x - w * 0.16f * (1f - p * 0.3f), head.y - h * 0.06f * (1f - p * 0.3f))
        val a = sin(p * PI.toFloat())
        drawLine(
            Brush.linearGradient(listOf(Color.Transparent, Color(0xFFFFF7D6).copy(alpha = a)), tail, head),
            tail, head, 2.dp.toPx(), StrokeCap.Round
        )
        drawCircle(Color.White.copy(alpha = a), 2.dp.toPx(), head)
    }
}
