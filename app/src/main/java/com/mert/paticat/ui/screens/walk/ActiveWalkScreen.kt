package com.mert.paticat.ui.screens.walk

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.CoinIcon
import com.mert.paticat.ui.designsystem.ConfettiBurst
import com.mert.paticat.ui.designsystem.CountUpText
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieIconButton
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.drawPaw
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.contentOn
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

internal fun formatClock(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val r = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%02d:%02d".format(m, r)
}

@Composable
private fun tierColor(tier: TempoTier): Color {
    val c = Kittie.colors
    return when (tier) {
        TempoTier.EASY -> c.teal
        TempoTier.BRISK -> c.tangerine
        TempoTier.FAST -> c.blush
        TempoTier.CAPPED -> c.inkFaint
    }
}

@Composable
private fun tierLabel(tier: TempoTier) = stringResource(
    when (tier) {
        TempoTier.EASY -> R.string.walk_tier_easy
        TempoTier.BRISK -> R.string.walk_tier_brisk
        TempoTier.FAST -> R.string.walk_tier_fast
        TempoTier.CAPPED -> R.string.walk_tier_capped
    }
)

/**
 * Active walk. Three acts:
 *  1. pick — choose a duration, cat waits by the door.
 *  2. walk — the whole world tints by tempo tier, the road scrolls under the cat at cadence speed,
 *     the tempo needle springs between zones, finishing needs a deliberate press-and-hold.
 *  3. summary — confetti, count-up stats and a stamped token reward.
 */
@Composable
fun ActiveWalkScreen(onBack: () -> Unit, viewModel: ActiveWalkViewModel = hiltViewModel()) {
    val s by viewModel.session.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val c = Kittie.colors

    BackHandler { if (summary != null) { viewModel.dismissSummary(); onBack() } else onBack() }

    val tint by animateColorAsState(
        if (!s.active) c.paper else if (s.paused) c.paperDeep else tierColor(s.tier).copy(alpha = 0.22f).compositeOver(c.paper),
        tween(700), label = "worldTint"
    )

    Box(Modifier.fillMaxSize().background(tint)) {
        AnimatedContent(
            targetState = when { summary != null -> 2; s.active -> 1; else -> 0 },
            transitionSpec = {
                (fadeIn(Motion.fade(380)) + scaleIn(Motion.pop(), initialScale = 0.94f))
                    .togetherWith(fadeOut(Motion.fade(220)) + scaleOut(Motion.fade(220), targetScale = 1.04f))
            },
            label = "walkAct"
        ) { act ->
            when (act) {
                0 -> PickAct(onBack = onBack, onStart = viewModel::start)
                1 -> WalkAct(s, onBack, viewModel::pause, viewModel::resume, viewModel::finish)
                else -> summary?.let { SummaryAct(it) { viewModel.dismissSummary(); onBack() } }
            }
        }
    }
}

private fun Color.compositeOver(bg: Color): Color {
    val a = alpha
    return Color(red * a + bg.red * (1 - a), green * a + bg.green * (1 - a), blue * a + bg.blue * (1 - a), 1f)
}

// ---------------------------------------------------------------- act 1

@Composable
private fun PickAct(onBack: () -> Unit, onStart: (Int?) -> Unit) {
    val c = Kittie.colors
    val options = listOf<Int?>(null, 15, 30, 45, 60)
    var picked by rememberSaveable { mutableIntStateOf(2) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth()) {
            KittieIconButton(Icons.AutoMirrored.Rounded.ArrowBack, null, onBack)
        }
        Spacer(Modifier.weight(0.5f))
        LivingCat(CatState.EXCITED, 90, size = 230.dp, modifier = Modifier.dropIn(0))
        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(R.string.walk_pick_title), style = MaterialTheme.typography.headlineMedium,
            color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.dropIn(1)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.walk_cta_body), style = MaterialTheme.typography.bodyLarge,
            color = c.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.dropIn(2)
        )
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth().dropIn(3), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, m ->
                val sel = i == picked
                val lift by animateFloatAsState(if (sel) 1f else 0f, Motion.jelly(), label = "chip")
                StickerSurface(
                    modifier = Modifier.weight(1f).height(64.dp).graphicsLayer { translationY = -lift * 6.dp.toPx() },
                    color = if (sel) c.tangerine else c.card,
                    corner = 18.dp, elevation = (3 + lift * 3).dp,
                    onClick = { picked = i },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (m == null) "∞" else m.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (sel) contentOn(c.tangerine) else c.ink
                        )
                        Text(
                            if (m == null) stringResource(R.string.walk_pick_free) else stringResource(R.string.walk_min, m).substringAfter(' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sel) contentOn(c.tangerine) else c.inkSoft
                        )
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        KittieButton(
            stringResource(R.string.walk_start), onClick = { onStart(options[picked]) },
            icon = Icons.Rounded.PlayArrow, modifier = Modifier.fillMaxWidth().dropIn(4)
        )
    }
}

// ---------------------------------------------------------------- act 2

@Composable
private fun WalkAct(
    s: WalkSessionState,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
) {
    val c = Kittie.colors
    val accent by animateColorAsState(if (s.paused) c.inkFaint else tierColor(s.tier), tween(500), label = "accent")
    val target = s.targetMin?.let { it * 60 }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            KittieIconButton(Icons.AutoMirrored.Rounded.ArrowBack, null, onBack)
            Spacer(Modifier.weight(1f))
            AnimatedContent(
                targetState = if (s.paused) null else s.tier,
                transitionSpec = {
                    (slideInVertically(Motion.pop()) { -it } + fadeIn()).togetherWith(slideOutVertically { it } + fadeOut())
                },
                label = "tierTag"
            ) { t ->
                if (t == null) KittieTag(stringResource(R.string.walk_paused), color = c.paperDeep)
                else KittieTag(
                    tierLabel(t) + if (t.multiplier > 1f) "  ×" + (if (t.multiplier % 1f == 0f) t.multiplier.toInt().toString() else t.multiplier.toString()) else "",
                    color = tierColor(t)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // timer ring with orbiting paw
        Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
            TimerRing(s.elapsedSec, target, accent, s.paused)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatClock(s.elapsedSec), style = MaterialTheme.typography.displayMedium, color = c.ink)
                if (target != null) {
                    Text(
                        stringResource(R.string.walk_left, formatClock(target - s.elapsedSec)),
                        style = MaterialTheme.typography.titleSmall, color = c.inkSoft
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        TempoMeter(cadence = s.cadence, accent = accent)
        Spacer(Modifier.height(10.dp))

        // road + walking cat
        WalkRoad(cadence = if (s.paused) 0 else s.cadence, steps = s.steps, accent = accent, modifier = Modifier.weight(1f))

        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatChip(Modifier.weight(1f)) {
                RollingNumber(s.steps, MaterialTheme.typography.headlineSmall, c.ink)
                Text(stringResource(R.string.walk_steps), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            }
            StatChip(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoinIcon(size = 20.dp); Spacer(Modifier.width(6.dp))
                    RollingNumber(s.coins, MaterialTheme.typography.headlineSmall, c.ink)
                }
                Text("km " + "%.2f".format(s.distanceKm), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            KittieButton(
                if (s.paused) stringResource(R.string.walk_resume) else stringResource(R.string.walk_pause),
                onClick = if (s.paused) onResume else onPause,
                icon = if (s.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                color = c.card, modifier = Modifier.weight(1f)
            )
            HoldToFinish(onFinish, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatChip(modifier: Modifier, content: @Composable () -> Unit) {
    StickerSurface(modifier.height(78.dp), corner = 20.dp, elevation = 4.dp, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

/** Ring that fills toward the target, or — in free mode — a comet that laps once a minute. */
@Composable
private fun TimerRing(elapsed: Int, target: Int?, accent: Color, paused: Boolean) {
    val c = Kittie.colors
    val progress by animateFloatAsState(
        if (target != null) (elapsed / target.toFloat()).coerceIn(0f, 1f) else (elapsed % 60) / 60f,
        if (target == null && elapsed % 60 == 0) tween(0) else tween(900, easing = LinearEasing), label = "ring"
    )
    val pulse = rememberInfiniteTransition(label = "pulse")
    val beat by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "beat")
    Canvas(Modifier.fillMaxSize().scale(if (paused) 0.97f + 0.02f * beat else 1f)) {
        val stroke = 22.dp.toPx()
        val inset = stroke / 2 + 6.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val tl = Offset(inset, inset)
        drawArc(c.paperDeep, 0f, 360f, false, tl, arcSize, style = Stroke(stroke))
        drawArc(c.line, 0f, 360f, false, Offset(inset - stroke / 2, inset - stroke / 2),
            Size(arcSize.width + stroke, arcSize.height + stroke), style = Stroke(2.dp.toPx()))
        drawArc(c.line, 0f, 360f, false, Offset(inset + stroke / 2, inset + stroke / 2),
            Size(arcSize.width - stroke, arcSize.height - stroke), style = Stroke(2.dp.toPx()))
        if (target == null) {
            // comet tail
            for (i in 0 until 18) {
                val a = progress * 360f - i * 4f
                drawArc(accent.copy(alpha = (1f - i / 18f) * 0.9f), -90f + a, 4.5f, false, tl, arcSize, style = Stroke(stroke - 6.dp.toPx(), cap = StrokeCap.Round))
            }
        } else {
            drawArc(accent, -90f, 360f * progress, false, tl, arcSize, style = Stroke(stroke - 6.dp.toPx(), cap = StrokeCap.Round))
        }
        val ang = (-90f + 360f * progress) * PI.toFloat() / 180f
        val r = arcSize.width / 2
        val p = Offset(center.x + r * kotlin.math.cos(ang), center.y + r * sin(ang))
        drawCircle(c.card, 17.dp.toPx(), p)
        drawCircle(c.line, 17.dp.toPx(), p, style = Stroke(2.dp.toPx()))
        drawPaw(p, 18.dp.toPx(), accent)
    }
}

/** Horizontal tempo scale (60–180 spm) with three zones and a springy paw needle. */
@Composable
private fun TempoMeter(cadence: Int, accent: Color) {
    val c = Kittie.colors
    val minC = 60f; val maxC = 180f
    val needle by animateFloatAsState(((cadence - minC) / (maxC - minC)).coerceIn(0f, 1f), Motion.jelly(), label = "needle")
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            RollingNumber(cadence, MaterialTheme.typography.headlineLarge, c.ink)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.walk_cadence), style = MaterialTheme.typography.titleSmall, color = c.inkSoft, modifier = Modifier.padding(bottom = 6.dp))
        }
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.fillMaxWidth().height(34.dp)) {
            val h = 16.dp.toPx(); val top = size.height - h
            val zones = listOf(minC to 95f, 95f to 125f, 125f to maxC)
            val cols = listOf(c.teal, c.tangerine, c.blush)
            zones.forEachIndexed { i, (a, b) ->
                val x0 = (a - minC) / (maxC - minC) * size.width
                val x1 = (b - minC) / (maxC - minC) * size.width
                drawRect(cols[i].copy(alpha = 0.55f), Offset(x0, top), Size(x1 - x0, h))
            }
            drawRoundRect(c.line, Offset(0f, top), Size(size.width, h), androidx.compose.ui.geometry.CornerRadius(h / 2), style = Stroke(2.dp.toPx()))
            val x = needle * size.width
            drawLine(c.line, Offset(x, top - 4.dp.toPx()), Offset(x, size.height), 3.dp.toPx(), StrokeCap.Round)
            drawCircle(accent, 9.dp.toPx(), Offset(x, top - 6.dp.toPx()))
            drawCircle(c.line, 9.dp.toPx(), Offset(x, top - 6.dp.toPx()), style = Stroke(2.dp.toPx()))
        }
    }
}

/** A dashed path scrolling under a hopping cat; speed follows cadence, footprints trail behind. */
@Composable
private fun WalkRoad(cadence: Int, steps: Int, accent: Color, modifier: Modifier) {
    val c = Kittie.colors
    var travel by remember { mutableFloatStateOf(0f) }
    val speed by rememberUpdatedState(cadence / 60f) // steps per second
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) travel += (now - last) / 1e9f * speed
                last = now
            }
        }
    }
    Box(
        modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val groundY = size.height * 0.82f
            // far hills (slow parallax)
            val hillShift = (travel * 6.dp.toPx()) % size.width
            for (k in -1..2) {
                val bx = k * size.width * 0.6f - hillShift * 0.4f
                drawOval(c.mint.copy(alpha = 0.5f), Offset(bx, groundY - size.height * 0.32f), Size(size.width * 0.75f, size.height * 0.6f))
            }
            drawRect(c.paperDeep, Offset(0f, groundY), Size(size.width, size.height - groundY))
            drawLine(c.line, Offset(0f, groundY), Offset(size.width, groundY), 2.dp.toPx())
            // road dashes
            val dash = 26.dp.toPx(); val gap = 18.dp.toPx(); val period = dash + gap
            val shift = (travel * 22.dp.toPx()) % period
            var x = -shift
            while (x < size.width) {
                drawLine(c.inkFaint, Offset(x, groundY + 16.dp.toPx()), Offset(x + dash, groundY + 16.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
                x += period
            }
            // footprints left behind the cat
            val stepGap = 22.dp.toPx()
            val pShift = (travel * 22.dp.toPx()) % (stepGap * 2)
            for (i in 0 until 8) {
                val px = size.width / 2 - 70.dp.toPx() - i * stepGap - pShift
                if (px < 0) break
                val py = groundY + if (i % 2 == 0) 6.dp.toPx() else -2.dp.toPx()
                drawPaw(Offset(px, py), 11.dp.toPx(), accent.copy(alpha = (1f - i / 8f) * 0.8f))
            }
        }
        // the cat bobs once per step (steps prop bumps the hop)
        val bob = rememberInfiniteTransition(label = "bob")
        val phase by bob.animateFloat(0f, 1f, infiniteRepeatable(tween(500, easing = LinearEasing)), label = "ph")
        val amp by animateFloatAsState(if (cadence > 0) 1f else 0f, tween(400), label = "amp")
        LivingCat(
            state = if (cadence >= 125) CatState.EXCITED else CatState.HAPPY, hunger = 80,
            size = 150.dp, hearts = false, showShadow = true,
            poseRes = if (cadence > 0) com.mert.paticat.R.drawable.cat_walk else null,
            modifier = Modifier.padding(bottom = 18.dp).graphicsLayer {
                translationY = -kotlin.math.abs(sin(phase * PI.toFloat())) * 10.dp.toPx() * amp
                rotationZ = sin(phase * 2 * PI.toFloat()) * 3f * amp
            }
        )
    }
}

/** Finishing is deliberate: press and hold for 900 ms while a ring fills around the flag. */
@Composable
private fun HoldToFinish(onFinish: () -> Unit, modifier: Modifier) {
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val fill = remember { Animatable(0f) }
    StickerSurface(
        modifier = modifier.height(60.dp).pointerInput(Unit) {
            detectTapGestures(onPress = {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                val job = scope.launch {
                    fill.animateTo(1f, tween(900, easing = LinearEasing))
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onFinish()
                }
                tryAwaitRelease()
                if (fill.value < 1f) { job.cancel(); scope.launch { fill.animateTo(0f, Motion.pop()) } }
            })
        },
        color = c.ink, corner = 20.dp, elevation = 5.dp, contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().graphicsLayer { scaleX = fill.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }
                    .background(c.blush)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Flag, null, tint = c.paper)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.walk_finish), style = MaterialTheme.typography.labelLarge, color = c.paper)
        }
    }
}

// ---------------------------------------------------------------- act 3

@Composable
private fun SummaryAct(sum: WalkSummary, onDone: () -> Unit) {
    val c = Kittie.colors
    val earnedTokens = sum.tokensEarned > 0
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.4f))
            LivingCat(if (earnedTokens) CatState.EXCITED else CatState.HAPPY, 90, size = 200.dp, bumpKey = 1L, modifier = Modifier.dropIn(0))
            Text(
                stringResource(if (sum.steps >= 500) R.string.walk_summary_title else R.string.walk_summary_short),
                style = MaterialTheme.typography.headlineLarge, color = c.ink, textAlign = TextAlign.Center,
                modifier = Modifier.dropIn(1)
            )
            Spacer(Modifier.height(18.dp))
            StickerSurface(Modifier.fillMaxWidth().dropIn(2), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row {
                        SumCell(stringResource(R.string.walk_steps), Modifier.weight(1f)) { CountUpText(sum.steps, MaterialTheme.typography.headlineMedium, c.ink) }
                        SumCell(stringResource(R.string.walk_duration), Modifier.weight(1f)) { Text(formatClock(sum.durationSec), style = MaterialTheme.typography.headlineMedium, color = c.ink) }
                    }
                    Row {
                        SumCell(stringResource(R.string.walk_summary_avg), Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                CountUpText(sum.avgCadence, MaterialTheme.typography.headlineMedium, c.ink)
                                Text(" " + stringResource(R.string.walk_cadence), style = MaterialTheme.typography.labelMedium, color = c.inkSoft, modifier = Modifier.padding(bottom = 4.dp))
                            }
                        }
                        SumCell(stringResource(R.string.walk_summary_brisk), Modifier.weight(1f)) { Text(formatClock(sum.briskSec), style = MaterialTheme.typography.headlineMedium, color = c.ink) }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().dropIn(3), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StickerSurface(Modifier.weight(1f).height(64.dp), color = c.butter, contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoinIcon(size = 24.dp); Spacer(Modifier.width(8.dp))
                        Text("+", style = MaterialTheme.typography.headlineSmall, color = contentOn(c.butter))
                        CountUpText(sum.coinsEarned, MaterialTheme.typography.headlineSmall, contentOn(c.butter))
                    }
                }
                TokenStamp(sum.tokensEarned, Modifier.weight(1f))
            }
            if (!earnedTokens) {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.walk_summary_hint), style = MaterialTheme.typography.bodySmall, color = c.inkSoft, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.weight(1f))
            KittieButton(stringResource(R.string.walk_done), onDone, Modifier.fillMaxWidth().dropIn(4))
        }
        ConfettiBurst(trigger = sum, origin = Offset(0.5f, 0.3f))
    }
}

@Composable
private fun SumCell(label: String, modifier: Modifier, value: @Composable () -> Unit) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Kittie.colors.inkSoft)
        value()
    }
}

/** The token reward lands like a rubber stamp: big, rotated, slams to size with a wobble. */
@Composable
private fun TokenStamp(tokens: Int, modifier: Modifier) {
    val c = Kittie.colors
    val slam = remember { Animatable(2.4f) }
    val alpha = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(tokens) {
        if (tokens <= 0) { slam.snapTo(1f); alpha.snapTo(0.55f); return@LaunchedEffect }
        kotlinx.coroutines.delay(900)
        launch { alpha.animateTo(1f, tween(120)) }
        slam.animateTo(0.92f, tween(180, easing = Motion.EmphasizedAccelerate))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        slam.animateTo(1f, Motion.jelly())
    }
    StickerSurface(
        modifier.height(64.dp).graphicsLayer {
            scaleX = slam.value; scaleY = slam.value; this.alpha = alpha.value
            rotationZ = if (tokens > 0) -4f else 0f
        },
        color = if (tokens > 0) c.teal else c.paperDeep, contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(24.dp)) {
                drawCircle(c.card); drawCircle(c.line, style = Stroke(2.dp.toPx()))
                drawPaw(center, size.width * 0.7f, c.tangerine)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                if (tokens > 0) stringResource(R.string.walk_summary_tokens, tokens) else "+0",
                style = MaterialTheme.typography.titleMedium,
                color = if (tokens > 0) contentOn(c.teal) else c.inkSoft
            )
        }
    }
}
