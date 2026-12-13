package com.mert.paticat.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mert.paticat.ui.screens.common.DayBar
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.LocalReducedMotion
import com.mert.paticat.ui.theme.Motion
import kotlinx.coroutines.delay
import java.time.format.TextStyle as JTextStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The hero gauge: a 260-degree "trail" made of a thick inked track.
 */
@Composable
fun StepGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 26.dp,
    center: @Composable BoxScope.() -> Unit,
) {
    val c = Kittie.colors
    val reducedMotion = LocalReducedMotion.current
    val clamped = progress.coerceIn(0f, 1f)
    val anim = remember { Animatable(if (reducedMotion) clamped else 0f) }
    LaunchedEffect(clamped, reducedMotion) {
        if (reducedMotion) {
            anim.snapTo(clamped)
        } else {
            delay(120)
            anim.animateTo(clamped, Motion.gauge())
        }
    }
    val glintT = rememberInfiniteTransition(label = "glint")
    val glint by glintT.animateFloat(
        -0.3f, 1.6f,
        infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart), label = "g"
    )
    val idle by glintT.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = Motion.Emphasized), RepeatMode.Reverse), label = "idle")
    // Checkpoint stars at 25/50/75%: each one bursts open the moment the trail passes it.
    val stars = remember { List(3) { Animatable(if (reducedMotion) 1f else 0f) } }
    stars.forEachIndexed { i, star ->
        val passed by remember { derivedStateOf { anim.value >= (i + 1) / 4f - 0.0005f } }
        LaunchedEffect(passed, reducedMotion) {
            when {
                !passed -> star.snapTo(0f)
                reducedMotion -> star.snapTo(1f)
                else -> star.animateTo(1f, tween(760, easing = LinearEasing))
            }
        }
    }
    val start = 140f
    val sweepAll = 260f
    Box(
        modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val outline = 2.5.dp.toPx()
            val inset = sw / 2 + outline + 4.dp.toPx()
            val arcSize = Size(size.minDimension - inset * 2, size.minDimension - inset * 2)
            val tl = Offset((size.width - arcSize.width) / 2, (size.height - arcSize.height) / 2)
            drawArc(c.shadow, start, sweepAll, false, tl + Offset(0f, 4.dp.toPx()), arcSize, style = Stroke(sw + outline * 2, cap = StrokeCap.Round))
            drawArc(c.line, start, sweepAll, false, tl, arcSize, style = Stroke(sw + outline * 2, cap = StrokeCap.Round))
            drawArc(c.paperDeep, start, sweepAll, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            val radius = arcSize.width / 2
            // Short engraved graduation marks on the unfilled trail.
            repeat(39) { i ->
                val angle = (start + sweepAll * (i + 1) / 40f) * PI.toFloat() / 180
                val dir = Offset(cos(angle), sin(angle))
                drawLine(c.ink.copy(alpha = 0.23f), this.center + dir * (radius - sw * 0.19f),
                    this.center + dir * (radius + sw * 0.19f), 1.4.dp.toPx(), StrokeCap.Round)
            }
            val cx = tl.x + radius; val cy = tl.y + radius
            val p = anim.value
            if (p <= 0.001f) {
                // Nothing walked yet: a breathing paw marks where the trail begins.
                val a = Math.toRadians(start.toDouble())
                val tip = Offset(cx + cos(a).toFloat() * radius, cy + sin(a).toFloat() * radius)
                val s = 1f + 0.08f * idle
                drawCircle(c.tangerine.copy(alpha = 0.25f * (1f - idle)), sw * (0.62f + 0.4f * idle), tip)
                drawCircle(c.card, sw * 0.62f * s, tip)
                drawCircle(c.line, sw * 0.62f * s, tip, style = Stroke(outline))
                drawPaw(tip, sw * 0.42f * s, c.inkFaint)
            }
            fun checkpoints() {
                for (i in 1..3) {
                    val a = Math.toRadians((start + sweepAll * i / 4f).toDouble())
                    val pos = Offset(cx + cos(a).toFloat() * radius, cy + sin(a).toFloat() * radius)
                    val k = stars[i - 1].value
                    if (k <= 0.001f) {
                        drawCircle(c.inkFaint, 2.5.dp.toPx(), pos)
                        continue
                    }
                    // pop: overshoot to 1.35 then settle; ring: expands and fades
                    val pop = if (k < 0.35f) (k / 0.35f) * 1.35f else 1.35f - 0.35f * ((k - 0.35f) / 0.65f).coerceAtMost(1f)
                    if (k < 1f) {
                        drawCircle(c.butter.copy(alpha = 1f - k), sw * (0.3f + k * 0.9f), pos, style = Stroke(2.dp.toPx() * (1f - k) + 0.5f))
                        for (r in 0 until 6) {
                            val ra = r * PI.toFloat() / 3f + 0.4f
                            val d = sw * (0.4f + k * 0.8f)
                            drawCircle(c.card.copy(alpha = 1f - k), 1.6.dp.toPx(), pos + Offset(cos(ra) * d, sin(ra) * d))
                        }
                    }
                    val star = starPath(pos, sw * 0.4f * pop)
                    drawPath(star, c.butter)
                    drawPath(star, c.line, style = Stroke(1.6.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
                }
            }
            if (p <= 0.001f) checkpoints()
            if (p > 0.001f) {
                val sweep = sweepAll * p
                val brush = if (p >= 0.999f) Brush.sweepGradient(
                    0f to c.butter, 0.4f to c.tangerine, 0.75f to c.blush, 1f to c.butter, center = Offset(cx, cy)
                ) else null
                if (brush != null) drawArc(brush, start, sweep, false, tl, arcSize, style = Stroke(sw - 6.dp.toPx(), cap = StrokeCap.Round))
                else drawArc(c.tangerine, start, sweep, false, tl, arcSize, style = Stroke(sw - 6.dp.toPx(), cap = StrokeCap.Round))
                val lip = sw * 0.21f
                drawArc(Color.White.copy(alpha = 0.32f), start, sweep, false,
                    tl - Offset(lip, lip), Size(arcSize.width + 2 * lip, arcSize.height + 2 * lip),
                    style = Stroke(sw * 0.1f, cap = StrokeCap.Round))
                if (!reducedMotion) {
                    val g = glint
                    if (g in 0f..1f) {
                        val gStart = start + sweep * g
                        val gLen = (sweep * 0.12f).coerceAtMost(26f)
                        if (gStart + gLen <= start + sweep) {
                            drawArc(Color.White.copy(alpha = 0.55f), gStart, gLen, false, tl, arcSize, style = Stroke(sw * 0.28f, cap = StrokeCap.Round))
                        }
                    }
                }
                checkpoints()
                val a = Math.toRadians((start + sweep).toDouble())
                val tip = Offset(cx + cos(a).toFloat() * radius, cy + sin(a).toFloat() * radius)
                drawCircle(c.shadow, sw * 0.62f, tip + Offset(0f, 2.dp.toPx()))
                drawCircle(c.card, sw * 0.62f, tip)
                drawCircle(c.line, sw * 0.62f, tip, style = Stroke(outline))
                drawPaw(tip, sw * 0.42f, c.tangerine)
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = center)
    }
}

/** Minimal paw glyph: one pad + four toes. */
fun DrawScope.drawPaw(center: Offset, size: Float, color: Color) {
    drawOval(color, Offset(center.x - size * 0.42f, center.y - size * 0.05f), Size(size * 0.84f, size * 0.62f))
    for (side in -1..1 step 2) {
        drawCircle(color, size * 0.17f, center + Offset(side * 0.5f, -0.32f) * size)
        drawCircle(color, size * 0.17f, center + Offset(side * 0.18f, -0.58f) * size)
    }
}

/**
 * Daily step bars with labeled goal line and full-width tap/drag scrubbing
 * (making 30-day charts effortless to inspect!).
 */
@Composable
fun StepBars(
    days: List<DayBar>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 150.dp,
    animationKey: Any? = days.size,
    showAllLabels: Boolean = days.size <= 7,
) {
    val c = Kittie.colors
    if (days.isEmpty()) return
    val locale = LocalConfiguration.current.locales[0]
    val fmt = rememberNumberFormat()
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current

    val goal = days.last().goal.coerceAtLeast(1)
    val maxV = maxOf(days.maxOf { it.steps }, goal).toFloat() * 1.12f
    var selected by remember(animationKey) { mutableIntStateOf(-1) }
    var lastSelectedDay by remember(animationKey) { mutableStateOf<DayBar?>(null) }
    val gap = if (days.size <= 7) 10.dp else 3.dp

    fun indexForX(x: Float, width: Float): Int {
        if (width <= 0f) return -1
        return ((x / width) * days.size).toInt().coerceIn(0, days.lastIndex)
    }

    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(days, animationKey) {
                    detectTapGestures { offset ->
                        val idx = indexForX(offset.x, size.width.toFloat())
                        selected = if (selected == idx) -1 else idx
                        if (selected in days.indices) {
                            lastSelectedDay = days[selected]
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                    }
                }
                .pointerInput(days, animationKey) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, _ ->
                            val idx = indexForX(change.position.x, size.width.toFloat())
                            if (idx != selected && idx in days.indices) {
                                selected = idx
                                lastSelectedDay = days[idx]
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            }
                        }
                    )
                }
        ) {
            val goalLineFraction = (1f - goal / maxV).coerceIn(0.05f, 0.92f)
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height * goalLineFraction
                drawLine(
                    c.inkSoft.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y),
                    strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
                )
            }
            // Goal value label riding neatly above the dashed goal line
            Text(
                text = fmt.format(goal),
                style = MaterialTheme.typography.labelSmall,
                color = c.inkSoft,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = (chartHeight * goalLineFraction - 16.dp).coerceAtLeast(0.dp))
                    .clip(RoundedCornerShape(6.dp))
                    .background(c.card.copy(alpha = 0.85f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )

            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
                days.forEachIndexed { i, d ->
                    val grow = remember(animationKey, i) { Animatable(if (reducedMotion) 1f else 0f) }
                    LaunchedEffect(animationKey, i, reducedMotion) {
                        if (reducedMotion) {
                            grow.snapTo(1f)
                        } else {
                            delay(i * (if (days.size <= 7) 60L else 14L))
                            grow.animateTo(1f, Motion.pop())
                        }
                    }
                    val frac = (d.steps / maxV).coerceIn(0f, 1f)
                    val color = when {
                        d.isToday && d.reached -> c.teal
                        d.isToday -> c.tangerine
                        d.reached -> c.teal
                        else -> c.paperDeep
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        val radius = if (days.size <= 7) 10.dp else 4.dp
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(frac.coerceAtLeast(0.035f))
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                    scaleY = grow.value.coerceAtLeast(0.035f)
                                }
                                .clip(RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = radius / 2, bottomEnd = radius / 2))
                                .enamel(if (selected == i) c.butter else color, radius)
                                .border(if (days.size <= 7) 2.dp else 1.5.dp, c.line, RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = radius / 2, bottomEnd = radius / 2))
                        )
                        if (d.reached && days.size <= 7) {
                            Canvas(Modifier.fillMaxWidth().height(chartHeight).graphicsLayer { alpha = grow.value }) {
                                val y = size.height * (1f - (frac * grow.value).coerceAtLeast(0.035f)) - 12.dp.toPx()
                                drawPaw(Offset(size.width / 2, y), 11.dp.toPx(), if (d.isToday) c.tangerine else c.teal)
                            }
                        }
                    }
                }
            }

            // Smooth enter AND exit animation for the scrubbed day tooltip!
            androidx.compose.animation.AnimatedVisibility(
                visible = selected in days.indices,
                enter = scaleIn(Motion.pop(), 0.6f) + fadeIn(),
                exit = scaleOut(targetScale = 0.7f) + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                val d = days.getOrNull(selected) ?: lastSelectedDay
                if (d != null) {
                    Text(
                        "${fmt.format(d.steps)} · ${d.date.dayOfMonth} ${d.date.month.getDisplayName(JTextStyle.SHORT, locale)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(c.butter)
                            .border(1.5.dp, c.line, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            days.forEachIndexed { i, d ->
                val show = showAllLabels || i % 5 == 0 || d.isToday
                Text(
                    text = if (!show) "" else if (days.size <= 7)
                        d.date.dayOfWeek.getDisplayName(JTextStyle.SHORT, locale).take(3)
                    else d.date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (d.isToday) c.ink else c.inkSoft,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
