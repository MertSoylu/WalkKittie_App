package com.mert.paticat.ui.screens.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mert.paticat.R
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.squishable
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.formatDistance
import com.mert.paticat.ui.theme.Motion
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt

private const val MIN_GOAL = 2000f
private const val MAX_GOAL = 30000f
private val Presets = listOf(5000, 8000, 10000, 12000)

/** Big odometer number + tier label + chunky slider + preset chips. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalPicker(goal: Int, onGoal: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val tier = when {
        goal < 5000 -> R.string.ui_goal_tier_gentle
        goal < 8000 -> R.string.ui_goal_tier_steady
        goal < 11000 -> R.string.ui_goal_tier_active
        else -> R.string.ui_goal_tier_athlete
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        RollingNumber(goal, MaterialTheme.typography.displayMedium, c.ink)
        AnimatedContent(
            targetState = tier,
            transitionSpec = { (slideInVertically(Motion.slide) { it } + fadeIn()).togetherWith(slideOutVertically { -it } + fadeOut()) },
            label = "tier"
        ) { t -> Text(stringResource(t), style = MaterialTheme.typography.titleSmall, color = c.inkSoft) }
        // Make the abstract number tangible: roughly how far / how long that is.
        val (km, unitRes) = formatDistance(goal * 0.762 / 1000.0, 1)
        Text(
            stringResource(R.string.goal_equiv, km, stringResource(unitRes), goal / 100),
            style = MaterialTheme.typography.bodySmall,
            color = c.inkFaint
        )
        Spacer(Modifier.height(10.dp))
        ChunkySlider(
            fraction = (goal - MIN_GOAL) / (MAX_GOAL - MIN_GOAL),
            onFraction = { f ->
                val v = MIN_GOAL + f * (MAX_GOAL - MIN_GOAL)
                val snapped = ((v / 500f).roundToInt() * 500).coerceIn(MIN_GOAL.toInt(), MAX_GOAL.toInt())
                if (snapped != goal) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    onGoal(snapped)
                }
            }
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Presets.forEach { p ->
                val sel = p == goal
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .weight(1f)
                        .squishable(interaction)
                        .clip(CircleShape)
                        .background(if (sel) c.butter else c.card)
                        .border(2.dp, c.line, CircleShape)
                        .clickable(interaction, null) { onGoal(p) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.ui_thousands_short, p / 1000), style = MaterialTheme.typography.titleSmall, color = if (sel) c.onAccent else c.ink)
                }
            }
        }
    }
}

/** Thick inked track; the knob swells while held and glides on a spring for taps. */
@Composable
private fun ChunkySlider(fraction: Float, onFraction: (Float) -> Unit) {
    val c = Kittie.colors
    val currentOnFraction by rememberUpdatedState(onFraction)
    var dragging by remember { mutableStateOf(false) }
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), if (dragging) Motion.press() else Motion.pop(), label = "f")
    val knobScale by animateFloatAsState(if (dragging) 1.22f else 1f, Motion.jelly(), label = "k")
    val knob = 30.dp
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .pointerInput(Unit) {
                detectTapGestures { o -> currentOnFraction(((o.x - knob.toPx() / 2) / (size.width - knob.toPx())).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { change, _ ->
                    currentOnFraction(((change.position.x - knob.toPx() / 2) / (size.width - knob.toPx())).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val travel = maxWidth - knob
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(c.paperDeep, cornerRadius = r)
            val fillW = knob.toPx() / 2 + travel.toPx() * shown
            drawRoundRect(c.tangerine, size = Size(fillW, size.height), cornerRadius = r)
            drawRoundRect(c.line, cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
        Box(
            Modifier
                .offset(x = travel * shown)
                .size(knob)
                .graphicsLayer { scaleX = knobScale; scaleY = knobScale }
                .clip(CircleShape)
                .background(c.card)
                .border(2.5.dp, c.line, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(c.tangerine))
        }
    }
}
