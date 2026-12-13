package com.mert.paticat.ui.screens.activities

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mert.paticat.R
import com.mert.paticat.ui.designsystem.*
import com.mert.paticat.ui.theme.Kittie
import kotlin.math.abs
import kotlin.math.sin

@Composable
internal fun GameBar(state: ActivitiesUiState, back: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        KittieIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), back)
        Spacer(Modifier.weight(1f))
        TokenPill(state.tokens)
        Spacer(Modifier.width(8.dp))
        CoinPill(state.coins)
    }
}

@Composable
internal fun LeaveGame(title: Int, body: Int, confirm: Int, dismiss: () -> Unit, leave: () -> Unit) {
    val c = Kittie.colors
    KittieDialog(dismiss, stringResource(title)) {
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KittieButton(stringResource(R.string.ui_cancel), dismiss, Modifier.weight(1f), c.card, size = ButtonSize.Medium)
            KittieButton(stringResource(confirm), leave, Modifier.weight(1f), c.blush, size = ButtonSize.Medium)
        }
    }
}

internal fun DrawScope.bloom(at: Offset, r: Float, light: Color) {
    if (r <= 0f) return
    drawCircle(Brush.radialGradient(listOf(light, light.copy(alpha = 0f)), at, r), r, at)
}

internal fun DrawScope.petal(at: Offset, radius: Float, angle: Float, fill: Color) {
    rotate(angle, at) {
        drawOval(fill, at - Offset(radius * 0.42f, radius * 2), Size(radius * 0.84f, radius * 2))
    }
}

internal fun DrawScope.flower(at: Offset, r: Float, tint: Color) {
    repeat(5) { petal(at, r * 0.55f, it * 72f, tint) }
    drawCircle(Color(0xFFFFC856), r * 0.42f, at)
}

/** Static cut-paper layers are recorded separately from moving water, insects and pollen. */
@Composable
internal fun Landscape(game: Activity, modifier: Modifier = Modifier) {
    val dark = Kittie.colors.isDark
    val tilt by rememberDeviceTilt()
    val night = game == Activity.FIREFLY || dark
    val lake = game == Activity.FISHING
    val dusk = game == Activity.PURR
    Box(modifier.clipToBounds()) {
        Canvas(Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1.05f
            scaleY = 1.05f
            translationX = tilt.x * size.width * 0.018f
            translationY = -tilt.y * size.height * 0.012f
        }) {
            val w = size.width
            val h = size.height
            if (size.minDimension <= 0f) return@Canvas
            val shore = h * if (lake) 0.43f else 0.81f
            val sky = when {
                game == Activity.FIREFLY -> listOf(Color(0xFF101733), Color(0xFF35477D), Color(0xFF719CAE))
                night -> listOf(Color(0xFF121D38), Color(0xFF445279), Color(0xFFC47D86))
                dusk -> listOf(Color(0xFFF2B6AC), Color(0xFFFFD9BA), Color(0xFFFFF4D5))
                else -> listOf(Color(0xFF80C9DE), Color(0xFFFFE5B7), Color(0xFFFFBA86))
            }
            drawRect(Brush.verticalGradient(sky, endY = shore))
            val sun = Offset(w * 0.73f, h * if (lake) 0.29f else 0.28f)
            val r = size.minDimension * 0.085f
            bloom(sun, r * 3.8f, Color(0x8EFFF7CC))
            drawCircle(Color(0xFFFFF4CA), r, sun)
            drawCircle(Color(0x6EFFF4CA), r * 1.17f, sun, style = Stroke(r * 0.04f))
            if (night) {
                repeat(61) { i ->
                    val p = Offset(w * (i * 47 % 103) / 103, shore * (i * 23 % 71) / 71)
                    if ((p - sun).getDistance() > r * 1.4f) {
                        drawCircle(Color(0x88FFFAEF), (0.5f + i % 3 * 0.35f).dp.toPx(), p)
                    }
                }
            } else {
                repeat(6) { i ->
                    val p = Offset(w * (i * 0.19f), h * (0.16f + i % 3 * 0.054f))
                    repeat(4) { j ->
                        val d = r * (0.5f + 0.15f * sin(i + j * 2f))
                        drawOval(Color(0x80FFF7E3), p + Offset(j * r * 0.46f, -d * 0.6f), Size(d * 2, d))
                    }
                }
            }
            val colors = when {
                night -> listOf(0xFF42517A, 0xFF283D60, 0xFF162D43, 0xFF0D2232)
                dusk -> listOf(0xFFE09C96, 0xFFC78183, 0xFF9C6473, 0xFF734E65)
                else -> listOf(0xFF91B7A9, 0xFF609C91, 0xFF387B74, 0xFF215858)
            }
            for (layer in 0..2) {
                val ridge = Path()
                val paint = Color(colors[layer])
                ridge.moveTo(0f, h)
                for (i in 0..48) {
                    val x = i / 48f
                    val y = shore - h * (0.042f * (2 - layer) + 0.024f * sin(x * 8 + layer * 2) +
                        0.009f * sin(x * 20 + layer) + 0.055f * abs(x - 0.5f))
                    ridge.lineTo(w * x, y)
                    if (!dusk && layer > 0 && (layer == 1 || abs(x - 0.5f) > 0.31f)) {
                        val height = size.minDimension * (0.04f + (i * 13 % 7) * 0.012f)
                        pine(Offset(w * x, y + height * 0.12f), height, paint)
                    }
                }
                ridge.lineTo(w, h)
                ridge.close()
                drawPath(ridge, paint)
            }
            if (game == Activity.TRAIL) {
                // A little hillside village echoes the home marker on the last stone.
                for (i in 0..4) {
                    val d = r * (0.48f + 0.09f * (i % 3))
                    val base = Offset(w * (0.09f + 0.19f * i), h * 0.78f + d * sin(i * 3.7f))
                    drawRect(if (night) Color(0xFF496881) else Color(0xFFFFDBA7),
                        base - Offset(d, d * 1.4f), Size(2 * d, 1.4f * d))
                    drawPath(Path().apply {
                        moveTo(base.x - 1.28f * d, base.y - d * 1.4f)
                        lineTo(base.x, base.y - 2.55f * d)
                        lineTo(base.x + 1.28f * d, base.y - d * 1.4f)
                        close()
                    }, Color(0xFFAD5A48))
                    drawCircle(if (night) Color(0xFFFFDF80) else Color(0xFF5C6C6C), d * 0.32f,
                        base - Offset(0f, d * 0.78f))
                }
            }
            if (lake) {
                drawRect(Brush.verticalGradient(if (night) listOf(Color(0xFF657DA4), Color(0xFF204566), Color(0xFF112938))
                    else listOf(Color(0xFF99DCCC), Color(0xFF389BA8), Color(0xFF15566D)), startY = shore),
                    Offset(0f, shore), Size(w, h - shore))
                for (i in 0..22) {
                    val y = shore + i * h * 0.009f
                    val half = (0.13f - i * 0.004f) * w * (0.7f + 0.3f * sin(i * 8f))
                    val mid = sun.x + w * 0.035f * sin(i * 2f)
                    drawLine(Color(0xFFFFEDB8).copy(alpha = 0.58f - i * 0.023f),
                        Offset(mid - half, y), Offset(mid + half, y), h * 0.004f, StrokeCap.Round)
                }
            }
            // Close foliage silhouettes frame the playable area without masking targets.
            for (side in 0..1) {
                val ink = Color(colors.last())
                if (!lake && !dusk) pine(Offset(w * side, h * 0.94f), h * 0.66f, ink)
                repeat(16) { i ->
                    val p = Offset(w * (side + (1 - side * 2) * i * 0.019f), h * (0.84f + i * 0.013f))
                    petal(p, r * (0.9f - i * 0.032f), (1 - side * 2) * (22f + i % 3 * 29f), ink)
                    if (i % 3 == 1) flower(p, r * 0.21f, if (night) Color(0xFF7194C5) else Color(0xFFFFE7C7))
                }
            }
        }
    }
}

private fun DrawScope.pine(p: Offset, height: Float, ink: Color) {
    val tree = Path()
    for (j in 0..2) {
        val y = p.y - height * (1f - j * 0.24f)
        val dx = height * (0.14f + j * 0.05f)
        tree.moveTo(p.x, y)
        tree.lineTo(p.x + dx, y + height * 0.54f)
        tree.quadraticTo(p.x, y + height * 0.46f, p.x - dx, y + height * 0.54f)
        tree.close()
    }
    drawPath(tree, ink)
}
