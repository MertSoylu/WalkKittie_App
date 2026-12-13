package com.mert.paticat.ui.screens.activities

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.ui.designsystem.*
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.cos
import kotlin.random.Random
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

private const val ROUND = 45f
private val pearl = Color(0xFFFFF8AD)
private val honey = Color(0xFFFFB733)
private val thorn = Color(0xFFFF9277)

private class Target(var x: Float, var y: Float, val drift: Float, val phase: Float, val points: Int) {
    var age = 0f
    fun position(width: Float, height: Float) = Offset(x * width, (y - 0.13f) * height / 0.86f)
}

private class Flash(val target: Target, val born: Float) {
    val label = if (target.points > 0) "+${target.points}" else target.points.toString()
}

/** Canvas and pointer input share the same coordinate transform and main-thread simulation. */
private class Clearing(val best: Int) {
    val targets = mutableListOf<Target>()
    val flashes = mutableListOf<Flash>()
    var seconds by mutableFloatStateOf(0f)
    var score by mutableIntStateOf(0)
    var result by mutableStateOf<Pair<Int, Boolean>?>(null)
    private var next = 0f

    fun step(dt: Float) {
        seconds += dt
        val intensity = 1f + seconds / ROUND
        next -= dt
        if (next <= 0f && targets.size < 9) {
            val points = when {
                Random.nextFloat() < 0.16f * intensity -> -3
                Random.nextFloat() < 0.13f -> 3
                else -> 1
            }
            targets.add(Target(0.10f + Random.nextFloat() * 0.8f,
                if (points < 0) 0.18f else 0.24f + Random.nextFloat() * 0.48f,
                (Random.nextFloat() - 0.5f) * 0.10f, Random.nextFloat() * 6.28f, points))
            next = (0.75f - 0.25f * intensity).coerceAtLeast(0.3f)
        }
        for (bug in targets) {
            bug.age += dt
            if (bug.points < 0) bug.y += dt * 0.30f * intensity
            else {
                bug.x = (bug.x + bug.drift * dt).coerceIn(0.08f, 0.92f)
                bug.y = (bug.y + sin(seconds * 2f + bug.phase) * dt * 0.045f).coerceIn(0.22f, 0.74f)
            }
        }
        targets.removeAll { if (it.points < 0) it.y > 0.95f else it.age > 4.2f }
        flashes.removeAll { seconds - it.born > 0.72f }
    }

    fun tap(at: Offset, w: Float, h: Float, radius: Float): Int {
        fun distance(t: Target) = (at - t.position(w, h)).getDistance()
        val target = targets.minByOrNull(::distance) ?: return 0
        if (distance(target) >= radius || seconds >= ROUND) return 0
        targets.remove(target)
        score = (score + target.points).coerceAtLeast(0)
        flashes.add(Flash(target, seconds))
        return target.points
    }
}

@Composable
fun FireflyScreen(onBack: () -> Unit, viewModel: ActivitiesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshOnResume()
        onPauseOrDispose {}
    }
    val c = Kittie.colors
    val feedback = LocalHapticFeedback.current
    var game by remember { mutableStateOf<Clearing?>(null) }
    val current = game
    val running by remember(current) { derivedStateOf { current != null && current.seconds < ROUND } }
    val score = current?.score ?: 0
    val reduced = LocalReducedMotion.current
    LaunchedEffect(current) {
        if (current == null) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (current.seconds < ROUND) {
            withFrameNanos {
                current.step(((it - last) / 1e9f).coerceAtMost(0.05f))
                last = it
            }
        }
        viewModel.fireflyFinished(current.score) { gold, best -> current.result = gold to best }
    }
    Box(Modifier.fillMaxSize()) {
        Landscape(Activity.FIREFLY, Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 12.dp)) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                GameBar(state, onBack)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KittieTag(stringResource(R.string.firefly_score, score))
                    Spacer(Modifier.weight(1f))
                    KittieTag(stringResource(R.string.firefly_best, if (running && current != null) current.best else state.fireflyBest), color = c.card)
                }
                Spacer(Modifier.height(10.dp))
                Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                    val fraction = (1f - (current?.seconds ?: 0f) / ROUND).coerceIn(0f, 1f)
                    val start = Offset(center.y, center.y)
                    val end = Offset(size.width - center.y, center.y)
                    val tip = start + (end - start) * fraction
                    val col = if (fraction > 0.2f) pearl else thorn
                    drawLine(Color(0x99061128), start, end, size.height, StrokeCap.Round)
                    drawLine(col, start, tip, size.height * 0.58f, StrokeCap.Round)
                    drawSparkle(tip, size.height * 0.95f, Color.White)
                }
            }
            if (current != null && running) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LivingCat(if (score > 20) CatState.EXCITED else CatState.HAPPY, 80,
                        Modifier.align(Alignment.BottomStart).padding(start = 20.dp), 110.dp, hatId = state.equippedHatId,
                        poseRes = R.drawable.cat_leap, bumpKey = score.toLong())
                    CatchField(current, Modifier.matchParentSize()) { gain ->
                        if (gain < 0) {
                            feedback.performHapticFeedback(HapticFeedbackType.Reject)
                            viewModel.playSoftReject()
                        } else {
                            feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            viewModel.playPop()
                        }
                    }
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    LivingCat(if (current == null) CatState.HAPPY else CatState.EXCITED, 80,
                        size = 130.dp, hatId = state.equippedHatId)
                    StickerSurface(Modifier.fillMaxWidth().dropIn(), contentPadding = PaddingValues(18.dp)) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(if (current == null) R.string.act_firefly else R.string.firefly_over),
                                style = MaterialTheme.typography.headlineSmall, color = c.ink)
                            if (current == null) {
                                Text(stringResource(R.string.act_firefly_body, ROUND.toInt(), EconomyConfig.FIREFLY_DAILY_GOLD_CAP),
                                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = c.ink)
                                BugSamples()
                                Text(stringResource(R.string.firefly_legend), style = MaterialTheme.typography.labelMedium, color = c.ink)
                            } else {
                                current.result?.let { (gold, best) ->
                                    if (best) KittieTag(stringResource(R.string.firefly_new_best))
                                    if (gold > 0) KittieTag(stringResource(R.string.firefly_reward, gold), color = c.mint)
                                }
                            }
                            Text(if (state.fireflyGoldRemaining > 0) stringResource(R.string.firefly_cap_left, state.fireflyGoldRemaining)
                                else stringResource(R.string.firefly_cap_done), style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center, color = c.inkSoft)
                            KittieButton(stringResource(if (current == null) R.string.firefly_start else R.string.firefly_again),
                                { game = Clearing(state.fireflyBest) }, Modifier.fillMaxWidth(), c.butter)
                        }
                    }
                }
            }
        }
        if (!reduced && current?.result?.second == true) ConfettiBurst(trigger = current, origin = Offset(0.5f, 0.4f))
    }
}

@Composable
private fun BugSamples() {
    val time by rememberFrameSeconds()
    Canvas(Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF253754))) {
        for (i in 0..2) {
            val p = Offset(size.width * (i + 0.5f) / 3, center.y)
            lantern(p, if (i == 2) -3 else 1 + i * 2, time)
        }
    }
}

@Composable
private fun CatchField(game: Clearing, modifier: Modifier, feedback: (Int) -> Unit) {
    val reduced = LocalReducedMotion.current
    val paint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 0f, 2f, android.graphics.Color.BLACK)
        }
    }
    Canvas(modifier.clipToBounds().pointerInput(game) {
        detectTapGestures { p ->
            val gain = game.tap(p, size.width.toFloat(), size.height.toFloat(), 46.dp.toPx())
            if (gain != 0) feedback(gain)
        }
    }) {
        val now = game.seconds
        val w = size.width
        val h = size.height
        val jar = Offset(w * 0.68f, h * 0.90f)
        val r = minOf(26.dp.toPx(), h * 0.063f)
        val glass = Color(0xFFB0DDEE)
        bloom(jar, r * 2.7f, pearl.copy(alpha = (game.score / 55f).coerceAtMost(0.7f)))
        val corner = CornerRadius(r * 0.48f)
        val top = jar - Offset(r, r * 1.18f)
        val bounds = Size(2 * r, 2.36f * r)
        drawRoundRect(glass.copy(alpha = 0.22f), top, bounds, corner)
        drawRoundRect(glass, top, bounds, corner, style = Stroke(1.5.dp.toPx()))
        drawLine(glass, top + Offset(0.3f * r, 0.5f * r), top + Offset(0.3f * r, 1.25f * r), r * 0.11f, StrokeCap.Round)
        drawLine(Color(0xFFE6A467), top + Offset(0.2f * r, 0f), top + Offset(1.8f * r, 0f), r * 0.28f, StrokeCap.Round)
        val t = if (reduced) 0f else now
        repeat(game.score.coerceAtMost(22)) {
            drawCircle(pearl, r * 0.074f, jar + Offset(cos(it * 2.2f + t) * r * 0.65f, sin(it + t * 1.4f) * r * 0.82f))
        }
        for (item in game.targets) {
            val at = item.position(w, h)
            val fade = if (item.points < 0) 1f else ((4.2f - item.age) / 0.65f).coerceIn(0f, 1f)
            scale(0.68f + 0.32f * fade, at) { lantern(at, item.points, t + item.phase) }
        }
        for (flash in game.flashes) {
            val item = flash.target
            val at = item.position(w, h)
            val f = ((now - flash.born) / 0.72f).coerceIn(0f, 1f)
            val col = if (item.points < 0) thorn else if (item.points == 3) honey else pearl
            if (!reduced) {
                repeat(10) {
                    val a = it * 0.6283f
                    val pt = at + Offset(cos(a), sin(a)) * (1f - (1 - f) * (1 - f)) * 44.dp.toPx()
                    drawCircle(col, (1 - f) * 3.dp.toPx(), pt)
                }
                if (item.points > 0) {
                    val dest = at + (jar - at) * (f * f) - Offset(0f, sin(f * PI.toFloat()) * 54.dp.toPx())
                    drawSparkle(dest, 10.dp.toPx(), pearl)
                }
            }
            paint.textSize = 24.dp.toPx()
            paint.color = col.toArgb()
            paint.alpha = ((1f - f) * 255).toInt()
            drawContext.canvas.nativeCanvas.drawText(flash.label, at.x,
                (at.y - (if (reduced) 0f else f * 46.dp.toPx())).coerceAtLeast(paint.textSize), paint)
        }
    }
}

internal fun DrawScope.lantern(at: Offset, points: Int, t: Float) {
    val ink = Color(0xFF142444)
    val r = (if (points == 1) 10.dp else 13.dp).toPx()
    if (points < 0) {
        rotate(18f * sin(t * 4), at) {
            drawLine(Color(0xFFF1AC6F), at - Offset(0f, r), at - Offset(-r * 0.28f, 1.48f * r), r * 0.29f)
            drawOval(thorn, at - Offset(r, 1.23f * r), Size(2 * r, 2.46f * r))
            for (row in 0..3) {
                val n = if (row == 0 || row == 3) 2 else 3
                repeat(n) {
                    val p = at + Offset((it - (n - 1) * 0.5f) * r * 0.58f, (row - 1.5f) * r * 0.5f)
                    drawCircle(Color(0xFF703947), 0.39f * r, p)
                    drawCircle(Color(0xFFD77D4C), 0.29f * r, p - Offset(0f, r * 0.12f))
                }
            }
        }
        return
    }
    val tint = if (points == 3) honey else pearl
    bloom(at, r * (3.6f + 0.46f * sin(t * 6)), tint.copy(alpha = 0.61f))
    for (sign in -1..1 step 2) {
        petal(at, r * 0.86f, sign * (55f + 16f * sin(t * 25)), Color(0xD0CEFAFF))
    }
    drawCircle(ink, r * 0.85f, at)
    drawCircle(tint, r * 0.72f, at)
    drawCircle(ink, r * 0.63f, at - Offset(0f, r * 0.66f))
    for (i in -1..1 step 2) drawCircle(Color.White, r * 0.11f, at + Offset(i * r * 0.26f, -r * 0.73f))
    if (points == 3) {
        drawPath(starPath(at + Offset(0f, r * 0.2f), r * 0.57f), Color.White)
        rotate(t * 75f, at) {
            repeat(3) { i ->
                rotate(i * 120f, at) { drawSparkle(at - Offset(0f, r * 1.7f), r * 0.31f, honey) }
            }
        }
    } else drawCircle(Color.White, r * 0.24f, at + Offset(-r * 0.2f, r * 0.14f))
}
