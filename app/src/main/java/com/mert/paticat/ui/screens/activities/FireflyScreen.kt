package com.mert.paticat.ui.screens.activities

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.ui.designsystem.ConfettiBurst
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private class Fly(
    val id: Long, var x: Float, var y: Float, val vx: Float, val phase: Float,
    val golden: Boolean, val cone: Boolean, var age: Float = 0f,
)

private class Spark(
    val id: Long,
    val x: Float,
    val y: Float,
    val color: Color,
    val t: Animatable<Float, *> = Animatable(0f),
    val text: String
)

private const val ROUND_SEC = 45f

@Composable
fun FireflyScreen(onBack: () -> Unit, viewModel: ActivitiesViewModel = hiltViewModel()) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var running by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableFloatStateOf(ROUND_SEC) }
    var clock by remember { mutableFloatStateOf(0f) }
    var round by remember { mutableIntStateOf(0) }
    val flies = remember { mutableStateListOf<Fly>() }
    val sparks = remember { mutableStateListOf<Spark>() }
    val shake = remember { Animatable(0f) }
    var reward by remember { mutableIntStateOf(0) }
    var isNewBest by remember { mutableStateOf(false) }
    var bestAtRoundStart by remember { mutableIntStateOf(0) }

    LaunchedEffect(round) {
        if (round == 0) return@LaunchedEffect
        flies.clear()
        score = 0
        timeLeft = ROUND_SEC
        over = false
        isNewBest = false
        bestAtRoundStart = s.fireflyBest
        running = true
        var last = 0L; var spawn = 0f
        while (timeLeft > 0f) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                clock += dt; timeLeft -= dt
                spawn -= dt
                val intensity = 1f + (ROUND_SEC - timeLeft) / ROUND_SEC
                if (spawn <= 0f && flies.size < 9) {
                    val cone = Random.nextFloat() < 0.16f * intensity
                    val golden = !cone && Random.nextFloat() < 0.13f
                    // Keep spawn safely below top HUD and inside horizontal edges
                    val spawnX = Random.nextFloat() * 0.80f + 0.10f
                    val spawnY = if (cone) 0.18f else Random.nextFloat() * 0.48f + 0.24f
                    flies += Fly(
                        System.nanoTime(),
                        spawnX,
                        spawnY,
                        (Random.nextFloat() - 0.5f) * 0.10f,
                        Random.nextFloat() * 6.28f,
                        golden,
                        cone
                    )
                    spawn = (0.75f - 0.25f * intensity).coerceAtLeast(0.3f)
                }
                val it = flies.iterator()
                while (it.hasNext()) {
                    val f = it.next()
                    f.age += dt
                    if (f.cone) {
                        f.y += dt * 0.30f * intensity
                    } else {
                        f.x = (f.x + f.vx * dt).coerceIn(0.08f, 0.92f)
                        f.y = (f.y + sin(clock * 2f + f.phase) * dt * 0.045f).coerceIn(0.22f, 0.74f)
                    }
                    if (f.cone && f.y > 0.95f || !f.cone && f.age > 4.2f) it.remove()
                }
            }
        }
        running = false
        over = true
        viewModel.fireflyFinished(score) { granted, newRecord ->
            reward = granted
            isNewBest = newRecord
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1A33), Color(0xFF233A5E), Color(0xFF2F5149))))
            .graphicsLayer { translationX = shake.value }
    ) {
        val boxW = maxWidth
        val boxH = maxHeight

        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTapGestures { p ->
                    if (!running) return@detectTapGestures
                    val w = size.width; val h = size.height
                    val hit = flies.minByOrNull { hypot(it.x * w - p.x, it.y * h - p.y) }
                    if (hit != null && hypot(hit.x * w - p.x, hit.y * h - p.y) < 46.dp.toPx()) {
                        flies.remove(hit)
                        val gain = when { hit.cone -> -3; hit.golden -> 3; else -> 1 }
                        score = (score + gain).coerceAtLeast(0)
                        val col = when {
                            gain < 0 -> Color(0xFFF2907F)
                            hit.golden -> Color(0xFFFFC94A)
                            else -> Color(0xFFFFF4A8)
                        }
                        val sp = Spark(System.nanoTime(), hit.x, hit.y, col, text = if (gain > 0) "+$gain" else "$gain")
                        sparks += sp
                        scope.launch { sp.t.animateTo(1f, androidx.compose.animation.core.tween(750)); sparks.remove(sp) }
                        if (gain < 0) {
                            haptics.performHapticFeedback(HapticFeedbackType.Reject)
                            viewModel.playSoftReject()
                            scope.launch { for (k in listOf(14f, -12f, 8f, -5f, 0f)) shake.animateTo(k, androidx.compose.animation.core.tween(45)) }
                        } else {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            viewModel.playPop()
                        }
                    }
                }
            }
        ) {
            val w = size.width; val h = size.height
            for (i in 0 until 30) {
                val tw = 0.3f + 0.7f * ((sin(clock * 2 + i) + 1) / 2)
                drawCircle(Color.White.copy(alpha = tw * 0.7f), (1 + i % 2).dp.toPx(), Offset((i * 67 % 100) / 100f * w, (i * 29 % 45) / 100f * h))
            }
            drawCircle(Color(0xFFF6EBD5), w * 0.08f, Offset(w * 0.82f, h * 0.12f))
            drawPath(Path().apply {
                moveTo(0f, h * 0.8f)
                for (k in 0..10) quadraticTo(w * (k + 0.5f) / 10f, h * (0.76f + 0.03f * (k % 3)), w * (k + 1) / 10f, h * 0.8f)
                lineTo(w, h); lineTo(0f, h); close()
            }, Color(0xFF1C3A33))

            flies.forEach { f ->
                val p = Offset(f.x * w, f.y * h)
                if (f.cone) {
                    rotate(f.age * 160f, p) {
                        drawOval(Color(0xFF8A5A3B), Offset(p.x - 11.dp.toPx(), p.y - 15.dp.toPx()), Size(22.dp.toPx(), 30.dp.toPx()))
                        for (k in 0..3) drawLine(Color(0xFF5E3C24), Offset(p.x - 10.dp.toPx(), p.y - 9.dp.toPx() + k * 6.dp.toPx()), Offset(p.x + 10.dp.toPx(), p.y - 6.dp.toPx() + k * 6.dp.toPx()), 2.dp.toPx())
                    }
                } else {
                    val glow = 0.55f + 0.45f * sin(clock * 7f + f.phase)
                    val fade = (f.age * 3f).coerceAtMost(1f) * (1f - ((f.age - 3.4f) / 0.8f).coerceIn(0f, 1f))
                    val col = if (f.golden) Color(0xFFFFB830) else Color(0xFFF7F08A)
                    val haloR = if (f.golden) 38.dp.toPx() else 28.dp.toPx()
                    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.65f * glow * fade), Color.Transparent), p, haloR), haloR, p)
                    if (f.golden) {
                        // Crisp golden starburst halo so +3 fireflies stand out unmistakably
                        drawCircle(Color(0xFFFFE082).copy(alpha = 0.7f * fade), 13.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                    }
                    drawCircle(col.copy(alpha = fade), (if (f.golden) 7.5f else 4.5f).dp.toPx(), p)
                }
            }
            val jar = Offset(w * 0.5f, h * 0.86f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFF7F08A).copy(alpha = (score / 60f).coerceAtMost(0.7f)), Color.Transparent), jar, w * 0.25f), w * 0.25f, jar)
        }

        // Particle burst canvas
        Canvas(Modifier.fillMaxSize()) {
            sparks.forEach { sp ->
                val t = sp.t.value
                val p = Offset(sp.x * size.width, sp.y * size.height - t * 40.dp.toPx())
                for (k in 0 until 8) {
                    val a = k / 8f * 2 * PI.toFloat()
                    drawCircle(sp.color.copy(alpha = 1 - t), 3.dp.toPx() * (1 - t), p + Offset(kotlin.math.cos(a), sin(a)) * (t * 26.dp.toPx()))
                }
            }
        }

        // Floating +1 / +3 / -3 score popups!
        sparks.forEach { sp ->
            val t = sp.t.value
            Text(
                text = sp.text,
                style = MaterialTheme.typography.titleLarge,
                color = sp.color.copy(alpha = (1f - t).coerceIn(0f, 1f)),
                modifier = Modifier
                    .offset(x = boxW * sp.x - 16.dp, y = boxH * sp.y - 24.dp - 44.dp * t)
                    .graphicsLayer {
                        val sc = 0.85f + 0.35f * (1f - t)
                        scaleX = sc; scaleY = sc
                    }
            )
        }

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
            ActivityTopBar(onBack, s.tokens, s.coins, dark = true)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                KittieTag(stringResource(R.string.firefly_score, score), color = c.butter)
                Spacer(Modifier.weight(1f))
                val shownBest = if (running) bestAtRoundStart else s.fireflyBest
                KittieTag(stringResource(R.string.firefly_best, shownBest), color = c.card)
            }
            Spacer(Modifier.height(10.dp))
            Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                drawRoundRect(Color.White.copy(alpha = 0.15f), cornerRadius = CornerRadius(4.dp.toPx()))
                drawRoundRect(Color(0xFFF7F08A), size = Size(size.width * (timeLeft / ROUND_SEC).coerceIn(0f, 1f), size.height), cornerRadius = CornerRadius(4.dp.toPx()))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                LivingCat(
                    state = if (score > 20) CatState.EXCITED else CatState.HAPPY,
                    hunger = 80,
                    size = 120.dp,
                    hatId = s.equippedHatId,
                    hearts = false,
                    showShadow = false
                )
            }
            AnimatedVisibility(!running, enter = fadeIn() + scaleIn(Motion.pop(), 0.85f), exit = fadeOut()) {
                StickerSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        if (over) {
                            if (isNewBest) {
                                KittieTag(stringResource(R.string.firefly_new_best), color = c.butter)
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(stringResource(R.string.firefly_over), style = MaterialTheme.typography.headlineSmall, color = c.ink)
                            if (reward > 0) {
                                Text(stringResource(R.string.firefly_reward, reward), style = MaterialTheme.typography.titleMedium, color = c.tangerine)
                            }
                        } else {
                            Text(
                                stringResource(R.string.act_firefly_body, ROUND_SEC.toInt(), EconomyConfig.FIREFLY_DAILY_GOLD_CAP),
                                style = MaterialTheme.typography.bodyLarge,
                                color = c.ink,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(R.string.firefly_legend),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.inkSoft,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (s.fireflyGoldRemaining > 0) stringResource(R.string.firefly_cap_left, s.fireflyGoldRemaining)
                            else stringResource(R.string.firefly_cap_done),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSoft,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        KittieButton(stringResource(if (over) R.string.firefly_again else R.string.firefly_start), { round++ }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        if (over && isNewBest) ConfettiBurst(trigger = round, origin = Offset(0.5f, 0.35f))
    }
}
