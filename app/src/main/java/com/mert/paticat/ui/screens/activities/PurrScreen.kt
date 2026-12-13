package com.mert.paticat.ui.screens.activities

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.designsystem.*
import com.mert.paticat.ui.screens.walk.formatClock
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.cos
import kotlinx.coroutines.delay

private enum class Rest { CHOOSE, BREATHE, FINISHED }

@Composable
fun PurrScreen(onBack: () -> Unit, viewModel: ActivitiesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshOnResume()
        onPauseOrDispose {}
    }
    val c = Kittie.colors
    val view = LocalView.current
    val feedback = LocalHapticFeedback.current
    var rest by remember { mutableStateOf(Rest.CHOOSE) }
    var minutes by remember { mutableIntStateOf(5) }
    var elapsed by remember { mutableIntStateOf(0) }
    var coins by remember { mutableStateOf<Int?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val active = rest == Rest.BREATHE
    val done = rest == Rest.FINISHED
    val duration = minutes * 60
    val inhale = elapsed % 10 < 4
    val reduced = LocalReducedMotion.current
    val breath = remember { mutableFloatStateOf(0f) }
    fun finish() {
        if (rest != Rest.BREATHE) return
        confirm = false
        val completed = elapsed / 60
        if (completed == 0) {
            onBack()
            return
        }
        rest = Rest.FINISHED
        viewModel.purrFinished(completed) { coins = it }
    }

    BackHandler(active) { confirm = true }
    if (active) {
        DisposableEffect(view) {
            val wasAwake = view.keepScreenOn
            view.keepScreenOn = true
            viewModel.startPurrLoop()
            onDispose {
                view.keepScreenOn = wasAwake
                viewModel.stopPurrLoop()
            }
        }
        // Keep phase and timer on the same clock even when system animation scale is zero.
        LaunchedEffect(Unit) {
            while (elapsed < duration) {
                delay(1000)
                elapsed++
            }
            finish()
        }
        LaunchedEffect(inhale) {
            feedback.performHapticFeedback(if (inhale) HapticFeedbackType.SegmentTick else HapticFeedbackType.TextHandleMove)
            if (reduced) return@LaunchedEffect
            val start = withFrameMillis { it }
            val span = if (inhale) 4000f else 6000f
            var fraction = 0f
            while (fraction < 1f) {
                fraction = withFrameMillis { ((it - start) / span).coerceIn(0f, 1f) }
                val eased = 0.5f - 0.5f * cos(PI.toFloat() * fraction)
                breath.floatValue = if (inhale) eased else 1f - eased
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Landscape(Activity.PURR, Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            GameBar(state) { if (active) confirm = true else onBack() }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val diameter = minOf(maxWidth, maxHeight, 420.dp)
                Box(Modifier.size(diameter).dropIn(1), contentAlignment = Alignment.Center) {
                    Lotus(Modifier.matchParentSize(), elapsed.toFloat() / duration, done) {
                        if (active) breath.floatValue else 0.32f
                    }
                    LivingCat(if (done) CatState.EXCITED else CatState.HAPPY, if (done) 90 else 30,
                        size = diameter * 0.53f, hatId = state.equippedHatId, bumpKey = if (done) 1L else 0L,
                        modifier = Modifier.graphicsLayer {
                            val b = if (active) breath.floatValue else 0f
                            translationY = size.height * (0.04f - 0.085f * b)
                            scaleX = 1f + b * 0.035f
                            scaleY = 1f + b * 0.065f
                        })
                }
            }
            StickerSurface(Modifier.fillMaxWidth().dropIn(2), contentPadding = PaddingValues(18.dp)) {
                Column(Modifier.fillMaxWidth().animateContentSize(Motion.pop()).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val cue = when {
                        done -> R.string.purr_done
                        !active -> R.string.purr_pick
                        inhale -> R.string.purr_inhale
                        else -> R.string.purr_exhale
                    }
                    AnimatedContent(cue, transitionSpec = {
                        (fadeIn(tween(500)) + scaleIn(tween(520), 0.94f)).togetherWith(fadeOut(tween(260)))
                    }, label = "breathingCue") {
                        Text(stringResource(it), color = c.ink, style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center)
                    }
                    when (rest) {
                        Rest.CHOOSE -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (length in listOf(3, 5, 10)) {
                                    val chosen = length == minutes
                                    KittieButton(stringResource(R.string.walk_min, length), { minutes = length },
                                        Modifier.weight(1f).semantics { selected = chosen },
                                        if (chosen) c.blush else c.paperDeep, size = ButtonSize.Small)
                                }
                            }
                            KittieButton(stringResource(R.string.walk_start), { rest = Rest.BREATHE }, Modifier.fillMaxWidth(), c.blush)
                        }
                        Rest.BREATHE -> {
                            Text(formatClock(duration - elapsed), color = c.inkSoft, style = MaterialTheme.typography.titleLarge)
                            KittieButton(stringResource(R.string.purr_stop), { confirm = true }, Modifier.fillMaxWidth(),
                                c.paperDeep, size = ButtonSize.Medium)
                        }
                        Rest.FINISHED -> {
                            coins?.let {
                                val mood = viewModel.purrRewardFor(elapsed / 60).first
                                KittieTag(if (it > 0) stringResource(R.string.purr_reward_summary, mood, it)
                                    else stringResource(R.string.purr_reward_mood_only, mood))
                            }
                            KittieButton(stringResource(R.string.walk_done), onBack, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        if (confirm && active) LeaveGame(R.string.purr_leave_title, R.string.purr_leave_body,
            R.string.purr_stop, { confirm = false }, ::finish)
    }
}

@Composable
internal fun Lotus(modifier: Modifier, progress: Float, finished: Boolean, breath: () -> Float) {
    val clock by rememberFrameSeconds()
    val c = Kittie.colors
    val fill = if (c.isDark) Color(0xFF34395D) else Color(0xFFFFF2D8)
    val rim = if (c.isDark) c.butter else Color(0xFF934556)
    Canvas(modifier) {
        val b = breath()
        val r = size.minDimension * 0.46f
        if (r <= 0f) return@Canvas
        val t = clock
        bloom(center, r * 1.38f, Color(0xA6FFF5D3))
        for (ring in 0..1) {
            val radius = r * (0.70f + b * 0.28f - ring * 0.08f)
            val color = if (ring == 0) Color(0xB3FFF2D0) else Color(0xABFF9B93)
            repeat(12) {
                petal(center, radius / 2, it * 30f + ring * 15f + (1 - 2 * ring) * b * 14, color)
            }
        }
        drawCircle(fill, r * (0.58f + 0.08f * b))
        drawCircle(Color.White.copy(alpha = 0.65f), r, style = Stroke(1.5.dp.toPx()))
        if (progress > 0f) {
            val d = Offset(r, r)
            drawArc(rim, -90f, 360f * progress, false, center - d, Size(2 * r, 2 * r),
                style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            val a = PI.toFloat() * (progress * 2 - 0.5f)
            val head = center + Offset(cos(a), sin(a)) * r
            drawCircle(rim, r * 0.062f, head)
            drawSparkle(head, r * 0.045f, Color.White)
        }
        repeat(24) { i ->
            val theta = i * PI.toFloat() / 12 + t * 0.055f
            val p = center + Offset(cos(theta), sin(theta)) * r * (0.88f + 0.11f * sin(i + t * 0.72f))
            val spark = r * (0.024f + 0.011f * sin(i + t * 2))
            if (finished && i % 3 == 0) flower(p, spark * 1.8f, Color.White)
            else drawSparkle(p, spark, Color.White)
        }
    }
}
