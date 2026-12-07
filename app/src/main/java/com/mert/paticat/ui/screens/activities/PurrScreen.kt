package com.mert.paticat.ui.screens.activities

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.ConfettiBurst
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieDialog
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.screens.walk.formatClock
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.contentOn
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Purr break: 4 s inhale / 6 s exhale.
 * Keeps the screen awake, plays gentle looping purr audio, syncs the cat's rise/breath
 * with the halo, and finishes cleanly on 00:00 with reward feedback.
 */
@Composable
fun PurrScreen(onBack: () -> Unit, viewModel: ActivitiesViewModel = hiltViewModel()) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current

    var minutes by remember { mutableIntStateOf(5) }
    var phase by remember { mutableIntStateOf(0) } // 0 pick, 1 breathing, 2 done
    var left by remember { mutableIntStateOf(0) }
    var completedMinutes by remember { mutableIntStateOf(0) }
    var grantedCoins by remember { mutableStateOf<Int?>(null) }
    var inhale by remember { mutableStateOf(true) }
    var askLeave by remember { mutableStateOf(false) }
    val breath = remember { Animatable(0f) }

    // Keep screen awake and play looping purr audio while breathing
    DisposableEffect(phase, view) {
        val keepAwake = phase == 1
        view.keepScreenOn = keepAwake
        if (keepAwake) viewModel.startPurrLoop() else viewModel.stopPurrLoop()
        onDispose {
            view.keepScreenOn = false
            viewModel.stopPurrLoop()
        }
    }

    val handleBack = {
        if (phase == 1) askLeave = true else onBack()
    }
    BackHandler(enabled = phase == 1) { askLeave = true }

    LaunchedEffect(phase) {
        if (phase != 1) return@LaunchedEffect
        left = minutes * 60
        // Run breath animation as a child job that is cancelled the instant left reaches 0
        val breathJob = launch {
            while (isActive) {
                inhale = true
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                breath.animateTo(1f, tween(4000, easing = FastOutSlowInEasing))
                inhale = false
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                breath.animateTo(0f, tween(6000, easing = FastOutSlowInEasing))
            }
        }
        while (isActive && left > 0) {
            delay(1000)
            left--
        }
        breathJob.cancelAndJoin()
        breath.animateTo(0f, tween(300))
        completedMinutes = minutes
        viewModel.purrFinished(minutes) { grantedCoins = it }
        phase = 2
    }

    val total = minutes * 60
    val warm = if (phase == 1 && total > 0) 1f - left / total.toFloat() else if (phase == 2) 1f else 0f
    val earnedMood = viewModel.purrRewardFor(completedMinutes).first

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(lerp(c.paper, c.blush, warm * 0.45f), lerp(c.paperDeep, c.tangerine, warm * 0.3f)))
        )
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ActivityTopBar(handleBack, s.tokens, s.coins)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val b = breath.value
                    for (k in 4 downTo 1) {
                        drawCircle(Color.White.copy(alpha = 0.10f * k), size.minDimension / 2 * (0.55f + b * 0.12f * k + 0.08f * k))
                    }
                    if (phase == 1 && total > 0) {
                        val inset = 6.dp.toPx()
                        drawArc(
                            c.line.copy(alpha = 0.6f), -90f, 360f * (1f - left / total.toFloat()), false,
                            Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2),
                            style = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                LivingCat(
                    state = if (phase == 2) CatState.EXCITED else CatState.HAPPY,
                    hunger = if (phase == 2) 90 else 30,
                    size = 190.dp,
                    hatId = s.equippedHatId,
                    hearts = phase == 2,
                    bumpKey = if (phase == 2) 1L else 0L,
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .graphicsLayer {
                            if (phase == 1) {
                                val b = breath.value
                                scaleX = 1f + b * 0.05f
                                scaleY = 1f + b * 0.06f
                                translationY = -b * 8.dp.toPx()
                            }
                        }
                )
            }
            Spacer(Modifier.height(12.dp))
            AnimatedContent(
                targetState = when (phase) { 0 -> "pick"; 1 -> if (inhale) "in" else "out"; else -> "done" },
                transitionSpec = { fadeIn(tween(600)).togetherWith(fadeOut(tween(400))) },
                label = "purrText"
            ) { k ->
                Text(
                    when (k) {
                        "pick" -> stringResource(R.string.purr_pick)
                        "in" -> stringResource(R.string.purr_inhale)
                        "out" -> stringResource(R.string.purr_exhale)
                        else -> stringResource(R.string.purr_done)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.ink,
                    textAlign = TextAlign.Center
                )
            }
            if (phase == 1) {
                Text(formatClock(left), style = MaterialTheme.typography.titleLarge, color = c.inkSoft)
            } else if (phase == 2 && earnedMood > 0 && grantedCoins != null) {
                Spacer(Modifier.height(8.dp))
                val coins = grantedCoins ?: 0
                KittieTag(
                    if (coins > 0) stringResource(R.string.purr_reward_summary, earnedMood, coins)
                    else stringResource(R.string.purr_reward_mood_only, earnedMood),
                    color = c.butter
                )
            }
            Spacer(Modifier.weight(1f))
            when (phase) {
                0 -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(3, 5, 10).forEach { m ->
                            val sel = m == minutes
                            StickerSurface(
                                Modifier.weight(1f).height(60.dp),
                                color = if (sel) c.blush else c.card,
                                onClick = { minutes = m },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    stringResource(R.string.walk_min, m),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (sel) contentOn(c.blush) else c.ink
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    KittieButton(stringResource(R.string.walk_start), { phase = 1 }, Modifier.fillMaxWidth(), color = c.blush)
                }
                1 -> KittieButton(
                    stringResource(R.string.purr_stop),
                    onClick = { askLeave = true },
                    modifier = Modifier.fillMaxWidth(),
                    color = c.card
                )
                else -> KittieButton(stringResource(R.string.walk_done), onBack, Modifier.fillMaxWidth())
            }
        }
        if (phase == 2) ConfettiBurst(trigger = phase, origin = Offset(0.5f, 0.4f))
    }

    if (askLeave) {
        KittieDialog(
            title = stringResource(R.string.purr_leave_title),
            onDismiss = { askLeave = false }
        ) {
            Text(stringResource(R.string.purr_leave_body), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KittieButton(stringResource(R.string.ui_cancel), { askLeave = false }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(
                    stringResource(R.string.purr_stop),
                    onClick = {
                        askLeave = false
                        val done = (total - left) / 60
                        if (done > 0) {
                            completedMinutes = done
                            viewModel.purrFinished(done) { grantedCoins = it }
                            phase = 2
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    color = c.blush,
                    size = ButtonSize.Medium
                )
            }
        }
    }
}

private fun lerp(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))
