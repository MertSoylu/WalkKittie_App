package com.mert.paticat.ui.screens.walk

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import com.mert.paticat.ui.designsystem.StageLight
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.drawPaw
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.rememberNumberFormat
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.contentOn
import com.mert.paticat.ui.theme.formatDistance
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.mert.paticat.ui.designsystem.drawSparkle
import com.mert.paticat.ui.designsystem.rememberFrameSeconds
import kotlinx.coroutines.delay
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

@Composable
fun ActiveWalkScreen(onBack: () -> Unit, viewModel: ActiveWalkViewModel = hiltViewModel()) {
    val s by viewModel.session.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val hasPerm by viewModel.hasStepPermission.collectAsStateWithLifecycle()
    val hatId by viewModel.equippedHatId.collectAsStateWithLifecycle()
    val catName by viewModel.catName.collectAsStateWithLifecycle()
    val c = Kittie.colors

    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermission()
        onPauseOrDispose {}
    }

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
                0 -> PickAct(
                    hasSensor = viewModel.hasStepSensor,
                    hasPermission = hasPerm,
                    requiredPermissions = viewModel.requiredPermissions(),
                    hatId = hatId,
                    onPermissionResult = viewModel::refreshPermission,
                    onBack = onBack,
                    onStart = viewModel::start
                )
                1 -> WalkAct(
                    s = s,
                    hatId = hatId,
                    onBack = onBack,
                    onPause = viewModel::pause,
                    onResume = viewModel::resume,
                    onFinish = { viewModel.finish(onCancelledEmpty = onBack) },
                    onDiscard = { viewModel.cancel(onDone = onBack) },
                    onTargetReached = viewModel::playTargetReachedChime
                )
                else -> summary?.let {
                    SummaryAct(
                        sum = it,
                        hadTarget = it.hadTarget,
                        catName = catName,
                        hatId = hatId,
                        onDone = { viewModel.dismissSummary(); onBack() }
                    )
                }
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
private fun PickAct(
    hasSensor: Boolean,
    hasPermission: Boolean,
    requiredPermissions: List<String>,
    hatId: String?,
    onPermissionResult: () -> Unit,
    onBack: () -> Unit,
    onStart: (Int?) -> Unit
) {
    val c = Kittie.colors
    val context = LocalContext.current
    val options = listOf<Int?>(null, 15, 30, 45, 60)
    var picked by rememberSaveable { mutableIntStateOf(2) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        askedOnce = true
        onPermissionResult()
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth()) {
            KittieIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), onBack)
        }
        Spacer(Modifier.weight(0.5f))
        LivingCat(CatState.EXCITED, 90, size = 220.dp, hatId = hatId, modifier = Modifier.dropIn(0))
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.walk_pick_title), style = MaterialTheme.typography.headlineMedium,
            color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.dropIn(1)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.walk_cta_body), style = MaterialTheme.typography.bodyLarge,
            color = c.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.dropIn(2)
        )
        Spacer(Modifier.height(20.dp))

        if (!hasSensor || !hasPermission) {
            StickerSurface(Modifier.fillMaxWidth().dropIn(3), color = c.blush, contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SensorsOff, null, tint = contentOn(c.blush), modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(if (!hasSensor) R.string.walk_need_sensor else R.string.walk_need_permission),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentOn(c.blush),
                        modifier = Modifier.weight(1f)
                    )
                    if (hasSensor && !hasPermission) {
                        Spacer(Modifier.width(8.dp))
                        KittieButton(
                            text = stringResource(if (askedOnce) R.string.ui_open_settings else R.string.ui_turn_on),
                            onClick = {
                                if (askedOnce) {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    context.startActivity(intent)
                                } else {
                                    permLauncher.launch(requiredPermissions.toTypedArray())
                                }
                            },
                            color = c.card,
                            size = ButtonSize.Small
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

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
                            if (m == null) stringResource(R.string.walk_pick_free) else stringResource(R.string.ui_unit_min),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sel) contentOn(c.tangerine) else c.inkSoft
                        )
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        KittieButton(
            text = stringResource(R.string.walk_start),
            onClick = { onStart(options[picked]) },
            enabled = hasSensor && hasPermission,
            icon = Icons.Rounded.PlayArrow,
            modifier = Modifier.fillMaxWidth().dropIn(4)
        )
    }
}

// ---------------------------------------------------------------- act 2

@Composable
private fun WalkAct(
    s: WalkSessionState,
    hatId: String?,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onTargetReached: () -> Unit
) {
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val accent by animateColorAsState(if (s.paused) c.inkFaint else tierColor(s.tier), tween(500), label = "accent")
    val target = s.targetMin?.let { it * 60 }
    val targetDone = target != null && s.elapsedSec >= target
    var celebratedTarget by rememberSaveable { mutableStateOf(false) }
    var showHoldHint by remember { mutableStateOf(false) }

    LaunchedEffect(targetDone) {
        if (targetDone && !celebratedTarget) {
            celebratedTarget = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onTargetReached()
        }
    }
    LaunchedEffect(showHoldHint) {
        if (showHoldHint) {
            delay(2200)
            showHoldHint = false
        }
    }

    val (distStr, distUnitRes) = formatDistance(s.distanceKm, 2)

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            KittieIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), onBack)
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

        Box(Modifier.size(255.dp), contentAlignment = Alignment.Center) {
            StageLight(Modifier.matchParentSize(), accent, glints = targetDone)
            TimerRing(s.elapsedSec, target, accent, s.paused)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatClock(s.elapsedSec), style = MaterialTheme.typography.displayMedium, color = c.ink)
                if (target != null) {
                    if (targetDone) {
                        KittieTag(stringResource(R.string.walk_target_done), color = c.mint)
                    } else {
                        Text(
                            stringResource(R.string.walk_left, formatClock(target - s.elapsedSec)),
                            style = MaterialTheme.typography.titleSmall, color = c.inkSoft
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        TempoMeter(cadence = s.cadence, accent = accent)
        Spacer(Modifier.height(8.dp))

        WalkRoad(cadence = if (s.paused) 0 else s.cadence, tier = s.tier, paused = s.paused, accent = accent, hatId = hatId, modifier = Modifier.weight(1f))

        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatChip(Modifier.weight(1f)) {
                RollingNumber(s.steps, MaterialTheme.typography.headlineSmall, c.ink)
                Text(stringResource(R.string.walk_steps), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            }
            StatChip(Modifier.weight(1f)) {
                // Every coin earned mid-walk flips the coin, so earning feels tangible.
                val coinSpin = remember { Animatable(0f) }
                LaunchedEffect(s.coins) {
                    if (s.coins > 0) {
                        coinSpin.snapTo(0f)
                        coinSpin.animateTo(360f, tween(520, easing = Motion.EmphasizedDecelerate))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoinIcon(size = 20.dp, spin = coinSpin.value); Spacer(Modifier.width(6.dp))
                    RollingNumber(s.coins, MaterialTheme.typography.headlineSmall, c.ink)
                }
                Text("$distStr ${stringResource(distUnitRes)}", style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            }
        }

        AnimatedVisibility(showHoldHint, enter = fadeIn(), exit = fadeOut()) {
            Text(
                stringResource(R.string.walk_hold_hint),
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSoft,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            KittieButton(
                if (s.paused) stringResource(R.string.walk_resume) else stringResource(R.string.walk_pause),
                onClick = if (s.paused) onResume else onPause,
                icon = if (s.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                color = c.card, modifier = Modifier.weight(1f)
            )
            HoldToFinish(
                onFinish = onFinish,
                onShortTap = { showHoldHint = true },
                modifier = Modifier.weight(1f)
            )
        }
        if (s.paused && s.steps < 20) {
            Text(
                stringResource(R.string.walk_discard),
                style = MaterialTheme.typography.labelMedium,
                color = c.inkSoft,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clickable(onClick = onDiscard)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun StatChip(modifier: Modifier, content: @Composable () -> Unit) {
    StickerSurface(modifier.height(76.dp), corner = 20.dp, elevation = 4.dp, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

@Composable
private fun TimerRing(elapsed: Int, target: Int?, accent: Color, paused: Boolean) {
    val c = Kittie.colors
    val progress by animateFloatAsState(
        if (target != null) (elapsed / target.toFloat()).coerceIn(0f, 1f) else (elapsed % 60) / 60f,
        if (target == null && elapsed % 60 == 0) tween(0) else tween(900, easing = LinearEasing), label = "ring"
    )
    val pulse = rememberInfiniteTransition(label = "pulse")
    val beat by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "beat")
    Canvas(Modifier.fillMaxSize().graphicsLayer {
        scaleX = if (paused) 0.97f + 0.02f * beat else 1f
        scaleY = scaleX
    }) {
        val stroke = 22.dp.toPx()
        val inset = stroke / 2 + 6.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val tl = Offset(inset, inset)
        drawCircle(c.shadow.copy(alpha = 0.2f), arcSize.width / 2, center + Offset(0f, 4.dp.toPx()), style = Stroke(stroke))
        drawArc(c.paperDeep, 0f, 360f, false, tl, arcSize, style = Stroke(stroke))
        repeat(60) { i ->
            val a = i * PI.toFloat() / 30f
            val dir = Offset(kotlin.math.cos(a), sin(a))
            val outer = arcSize.width / 2 - stroke * 0.72f
            drawLine(c.ink.copy(alpha = if (i % 5 == 0) 0.48f else 0.2f),
                center + dir * outer, center + dir * (outer - (if (i % 5 == 0) 7.dp else 3.dp).toPx()),
                1.4.dp.toPx(), StrokeCap.Round)
        }
        drawArc(c.line, 0f, 360f, false, Offset(inset - stroke / 2, inset - stroke / 2),
            Size(arcSize.width + stroke, arcSize.height + stroke), style = Stroke(2.dp.toPx()))
        drawArc(c.line, 0f, 360f, false, Offset(inset + stroke / 2, inset + stroke / 2),
            Size(arcSize.width - stroke, arcSize.height - stroke), style = Stroke(2.dp.toPx()))
        if (target == null) {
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

/** Horizontal tempo scale (60-180 spm) with clearly labeled 1x, 1.5x, 2x zones. */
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
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(32.dp)) {
            val h = 14.dp.toPx(); val top = size.height - h
            val zones = listOf(minC to 95f, 95f to 125f, 125f to maxC)
            val cols = listOf(c.teal, c.tangerine, c.blush)
            zones.forEachIndexed { i, (a, b) ->
                val x0 = (a - minC) / (maxC - minC) * size.width
                val x1 = (b - minC) / (maxC - minC) * size.width
                drawRect(cols[i].copy(alpha = 0.55f), Offset(x0, top), Size(x1 - x0, h))
            }
            drawRoundRect(c.line, Offset(0f, top), Size(size.width, h), CornerRadius(h / 2), style = Stroke(2.dp.toPx()))
            val x = needle * size.width
            drawLine(c.line, Offset(x, top - 4.dp.toPx()), Offset(x, size.height), 3.dp.toPx(), StrokeCap.Round)
            drawCircle(accent, 8.dp.toPx(), Offset(x, top - 6.dp.toPx()))
            drawCircle(c.line, 8.dp.toPx(), Offset(x, top - 6.dp.toPx()), style = Stroke(2.dp.toPx()))
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("1×", style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
            Text("95 · 1.5×", style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
            Text("125+ · 2×", style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
        }
    }
}

/**
 * The walk diorama: a framed storybook strip whose sky follows the real time of day, with
 * clouds, far hills, near bushes and the dashed path all scrolling at their own depth.
 * Faster cadence kicks up dust behind the cat; FAST adds speed lines. Moving up a tempo tier
 * slams a "×1.5!" / "×2!" stamp so the reward change is impossible to miss.
 */
@Composable
private fun WalkRoad(cadence: Int, tier: TempoTier, paused: Boolean, accent: Color, hatId: String?, modifier: Modifier) {
    val c = Kittie.colors
    val reduced = com.mert.paticat.ui.theme.LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    var travel by remember { mutableFloatStateOf(0f) }
    val speed by rememberUpdatedState(cadence / 60f)
    val clock by rememberFrameSeconds()
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) travel += (now - last) / 1e9f * speed
                last = now
            }
        }
    }
    val hour = remember { java.time.LocalTime.now().hour }
    val night = hour !in 6..19
    val evening = hour in 17..19
    val skyTop = when {
        night -> Color(0xFF1B2B4B)
        evening -> c.blush
        else -> c.sky
    }
    val skyBottom = when {
        night -> Color(0xFF3B4F7A)
        evening -> c.butter
        else -> c.paper
    }
    val dust by animateFloatAsState(if (cadence >= 95 && !paused) 1f else 0f, tween(500), label = "dust")
    val rush by animateFloatAsState(if (tier == TempoTier.FAST && !paused) 1f else 0f, tween(500), label = "rush")

    // Tier-up stamp
    val stamp = remember { Animatable(0f) }
    var stampTier by remember { mutableStateOf<TempoTier?>(null) }
    var lastTier by remember { mutableStateOf(tier) }
    LaunchedEffect(tier, paused) {
        val up = !paused && tier.multiplier > lastTier.multiplier && tier != TempoTier.CAPPED
        lastTier = tier
        if (up && !reduced) {
            stampTier = tier
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            stamp.snapTo(0f)
            stamp.animateTo(1f, tween(1500, easing = LinearEasing))
            stampTier = null
        }
    }

    val shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .border(2.dp, c.line, shape),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val groundY = h * 0.82f
            drawRect(Brush.verticalGradient(listOf(skyTop, skyBottom), 0f, groundY))
            // sun / moon
            val orb = Offset(w * 0.8f, h * 0.2f + sin(clock * 0.4f) * 3.dp.toPx())
            drawCircle(Brush.radialGradient(listOf(Color(0x77FFF0B7), Color.Transparent), orb, 54.dp.toPx()), 54.dp.toPx(), orb)
            if (night) {
                drawCircle(Color(0xFFFFF3C4), 14.dp.toPx(), orb)
                drawCircle(skyTop, 12.dp.toPx(), orb + Offset(6.dp.toPx(), -4.dp.toPx()))
                for (i in 0 until 10) {
                    val sx = ((i * 0.137f + 0.05f) % 1f) * w
                    val sy = ((i * 0.293f + 0.04f) % 0.45f) * h
                    val tw = (sin(clock * (1.3f + i * 0.21f) + i) + 1f) / 2f
                    drawSparkle(Offset(sx, sy), (1.5f + 2.5f * tw).dp.toPx(), Color(0xFFFFF3C4).copy(alpha = 0.4f + 0.6f * tw))
                }
            } else {
                drawCircle((if (evening) c.tangerine else c.butter).copy(alpha = 0.35f), 26.dp.toPx(), orb)
                drawCircle(if (evening) c.tangerine else c.butter, 16.dp.toPx(), orb)
                drawCircle(c.line, 16.dp.toPx(), orb, style = Stroke(2.dp.toPx()))
            }
            // clouds (very far): own slow breeze + a hint of travel
            for (k in 0 until 3) {
                val period = w * 1.4f
                val x = ((k * 0.47f * period + clock * 6.dp.toPx() + travel * 2.dp.toPx()) % period) - w * 0.2f
                val y = h * (0.12f + 0.1f * k)
                drawCloud(Offset(w - x, y), (16f + 4f * k).dp.toPx(), if (night) androidx.compose.ui.graphics.lerp(skyTop, Color.White, 0.16f) else Color.White, if (night) Color.Transparent else c.line)
            }
            // far hills
            val hillShift = (travel * 6.dp.toPx()) % (w * 0.6f)
            for (k in -1..2) {
                val bx = k * w * 0.6f - hillShift
                drawOval(c.mint.copy(alpha = if (night) 0.35f else 0.6f), Offset(bx, groundY - h * 0.32f), Size(w * 0.75f, h * 0.6f))
            }
            // ground
            drawRect(c.paperDeep, Offset(0f, groundY), Size(w, h - groundY))
            drawLine(c.line, Offset(0f, groundY), Offset(w, groundY), 2.dp.toPx())
            // near bushes on the ground line
            val bushPeriod = w * 0.55f
            val bushShift = (travel * 22.dp.toPx()) % bushPeriod
            var bx = -bushShift
            var bi = 0
            while (bx < w + bushPeriod) {
                val r = (10f + 5f * ((bi * 7) % 3)).dp.toPx()
                drawBush(Offset(bx + bushPeriod * 0.3f, groundY), r, c.teal, c.line)
                bx += bushPeriod
                bi++
            }
            val dash = 26.dp.toPx(); val gap = 18.dp.toPx(); val period = dash + gap
            val shift = (travel * 22.dp.toPx()) % period
            var x = -shift
            while (x < w) {
                drawLine(c.inkFaint, Offset(x, groundY + 16.dp.toPx()), Offset(x + dash, groundY + 16.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
                x += period
            }
            val stepGap = 22.dp.toPx()
            val pShift = (travel * 22.dp.toPx()) % (stepGap * 2)
            for (i in 0 until 8) {
                val px = w / 2 - 70.dp.toPx() - i * stepGap - pShift
                if (px < 0) break
                val py = groundY + if (i % 2 == 0) 6.dp.toPx() else -2.dp.toPx()
                drawPaw(Offset(px, py), 11.dp.toPx(), accent.copy(alpha = (1f - i / 8f) * 0.8f))
            }
            // dust puffs kicked up behind the cat
            if (dust > 0.01f) {
                for (i in 0 until 5) {
                    val ph = ((travel * 1.3f + i / 5f) % 1f)
                    val dx = w / 2 - 34.dp.toPx() - ph * 70.dp.toPx()
                    val dy = groundY - 6.dp.toPx() - ph * 14.dp.toPx()
                    drawCircle(c.card.copy(alpha = (1f - ph) * 0.85f * dust), (4f + ph * 9f).dp.toPx(), Offset(dx, dy))
                    drawCircle(c.line.copy(alpha = (1f - ph) * 0.35f * dust), (4f + ph * 9f).dp.toPx(), Offset(dx, dy), style = Stroke(1.2.dp.toPx()))
                }
            }
            // speed lines at FAST
            if (rush > 0.01f) {
                for (i in 0 until 4) {
                    val ph = ((travel * 2.6f + i * 0.31f) % 1f)
                    val ly = h * (0.38f + 0.1f * i)
                    val lx = w * 0.42f - ph * w * 0.5f
                    drawLine((if (night) Color.White else c.line).copy(alpha = (1f - ph) * 0.5f * rush), Offset(lx, ly), Offset(lx - w * 0.12f, ly), 2.5.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        val bob = rememberInfiniteTransition(label = "bob")
        val phase by bob.animateFloat(0f, 1f, infiniteRepeatable(tween(500, easing = LinearEasing)), label = "ph")
        val amp by animateFloatAsState(if (cadence > 0) 1f else 0f, tween(400), label = "amp")
        LivingCat(
            state = if (cadence >= 125) CatState.EXCITED else CatState.HAPPY,
            hunger = 80,
            size = 140.dp,
            hatId = hatId,
            hearts = false,
            showShadow = true,
            poseRes = if (cadence > 0) R.drawable.cat_walk else null,
            modifier = Modifier.padding(bottom = 16.dp).graphicsLayer {
                translationY = -kotlin.math.abs(sin(phase * PI.toFloat())) * 10.dp.toPx() * amp
                rotationZ = sin(phase * 2 * PI.toFloat()) * 3f * amp
            }
        )
        val st = stampTier
        if (st != null) {
            val p = stamp.value
            Text(
                "×" + (if (st.multiplier % 1f == 0f) st.multiplier.toInt().toString() else st.multiplier.toString()) + "!",
                style = MaterialTheme.typography.displayMedium.copy(
                    shadow = androidx.compose.ui.graphics.Shadow(c.line, Offset(0f, 8f), 0f)
                ),
                color = tierColor(st),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 18.dp, top = 16.dp)
                    .graphicsLayer {
                        val slam = if (p < 0.14f) 2.6f - (p / 0.14f) * 1.75f else 0.85f + 0.15f * ((p - 0.14f) / 0.2f).coerceAtMost(1f)
                        scaleX = slam; scaleY = slam
                        rotationZ = -8f
                        alpha = (p / 0.08f).coerceAtMost(1f) * (1f - ((p - 0.75f) / 0.25f).coerceIn(0f, 1f))
                        translationY = -p * 18.dp.toPx()
                    }
                    .drawBehind {
                        // ink-stamp ring shockwave
                        val k = ((p - 0.1f) / 0.5f).coerceIn(0f, 1f)
                        if (k in 0.001f..0.999f) drawCircle(c.line.copy(alpha = 1f - k), size.maxDimension * (0.4f + k * 0.9f), style = Stroke(3.dp.toPx() * (1f - k) + 0.5f))
                    }
            )
        }
    }
}

private fun DrawScope.drawCloud(center: Offset, r: Float, fill: Color, line: Color) {
    val puffs = listOf(Offset(-1.1f, 0.15f) to 0.7f, Offset(-0.35f, -0.25f) to 0.95f, Offset(0.5f, -0.1f) to 0.85f, Offset(1.15f, 0.2f) to 0.6f)
    if (line != Color.Transparent) puffs.forEach { (o, k) -> drawCircle(line, r * k + 2.dp.toPx(), center + o * r) }
    puffs.forEach { (o, k) -> drawCircle(fill, r * k, center + o * r) }
    drawRect(fill, Offset(center.x - r * 1.1f, center.y), Size(r * 2.25f, r * 0.5f))
}

private fun DrawScope.drawBush(base: Offset, r: Float, fill: Color, line: Color) {
    val lumps = listOf(-0.7f to 0.65f, 0f to 1f, 0.7f to 0.7f)
    lumps.forEach { (dx, k) -> drawCircle(line, r * k + 2.dp.toPx(), Offset(base.x + dx * r, base.y - r * k * 0.55f)) }
    lumps.forEach { (dx, k) -> drawCircle(fill, r * k, Offset(base.x + dx * r, base.y - r * k * 0.55f)) }
    drawRect(fill, Offset(base.x - r * 1.4f, base.y - 1.dp.toPx()), Size(r * 2.8f, 0.5f))
}

@Composable
private fun HoldToFinish(onFinish: () -> Unit, onShortTap: () -> Unit, modifier: Modifier) {
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val fill = remember { Animatable(0f) }
    val currentOnFinish by rememberUpdatedState(onFinish)
    val currentOnShortTap by rememberUpdatedState(onShortTap)
    StickerSurface(
        modifier = modifier.height(60.dp).pointerInput(Unit) {
            detectTapGestures(onPress = {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                val job = scope.launch {
                    fill.animateTo(1f, tween(900, easing = LinearEasing))
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnFinish()
                }
                tryAwaitRelease()
                if (fill.value < 1f) {
                    job.cancel()
                    scope.launch { fill.animateTo(0f, Motion.pop()) }
                    currentOnShortTap()
                }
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
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            Icon(Icons.Rounded.Flag, null, tint = c.paper, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.walk_hold_finish), style = MaterialTheme.typography.labelLarge, color = c.paper, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------- act 3

@Composable
private fun SummaryAct(
    sum: WalkSummary,
    hadTarget: Boolean,
    catName: String,
    hatId: String?,
    onDone: () -> Unit
) {
    val c = Kittie.colors
    val context = LocalContext.current
    val fmt = rememberNumberFormat()
    val earnedTokens = sum.tokensEarned > 0
    val (distStr, distUnitRes) = formatDistance(sum.distanceKm, 2)
    val distUnit = stringResource(distUnitRes)
    val shareMsg = stringResource(R.string.walk_share_text, catName, fmt.format(sum.steps), distStr, distUnit, formatClock(sum.durationSec))

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))
            LivingCat(if (earnedTokens) CatState.EXCITED else CatState.HAPPY, 90, size = 180.dp, hatId = hatId, bumpKey = 1L, modifier = Modifier.dropIn(0))
            if (hadTarget && sum.goalMet) {
                KittieTag(stringResource(R.string.walk_target_done), color = c.mint)
                Spacer(Modifier.height(6.dp))
            }
            Text(
                stringResource(if (sum.steps >= 500) R.string.walk_summary_title else R.string.walk_summary_short),
                style = MaterialTheme.typography.headlineLarge, color = c.ink, textAlign = TextAlign.Center,
                modifier = Modifier.dropIn(1)
            )
            Spacer(Modifier.height(16.dp))
            StickerSurface(Modifier.fillMaxWidth().dropIn(2), contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row {
                        SumCell(stringResource(R.string.walk_steps), Modifier.weight(1f)) { CountUpText(sum.steps, MaterialTheme.typography.headlineMedium, c.ink) }
                        SumCell(stringResource(R.string.walk_duration), Modifier.weight(1f)) { Text(formatClock(sum.durationSec), style = MaterialTheme.typography.headlineMedium, color = c.ink) }
                    }
                    Row {
                        SumCell(stringResource(R.string.ui_stat_distance), Modifier.weight(1f)) { Text("$distStr $distUnit", style = MaterialTheme.typography.titleLarge, color = c.ink) }
                        SumCell(stringResource(R.string.ui_stat_calories), Modifier.weight(1f)) { Text("${fmt.format(sum.calories)} ${stringResource(R.string.ui_unit_kcal)}", style = MaterialTheme.typography.titleLarge, color = c.ink) }
                    }
                    Row {
                        SumCell(stringResource(R.string.walk_summary_avg), Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                CountUpText(sum.avgCadence, MaterialTheme.typography.titleLarge, c.ink)
                                Text(" " + stringResource(R.string.walk_cadence), style = MaterialTheme.typography.labelMedium, color = c.inkSoft, modifier = Modifier.padding(bottom = 2.dp))
                            }
                        }
                        SumCell(stringResource(R.string.walk_summary_brisk), Modifier.weight(1f)) { Text(formatClock(sum.briskSec), style = MaterialTheme.typography.titleLarge, color = c.ink) }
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
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.walk_summary_hint), style = MaterialTheme.typography.bodySmall, color = c.inkSoft, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth().dropIn(4), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KittieButton(
                    text = stringResource(R.string.ui_share),
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareMsg)
                        }
                        context.startActivity(Intent.createChooser(send, null))
                    },
                    icon = Icons.Rounded.Share,
                    color = c.card,
                    modifier = Modifier.weight(1f)
                )
                KittieButton(stringResource(R.string.walk_done), onDone, Modifier.weight(1.4f))
            }
        }
        if (sum.steps >= 50 || sum.coinsEarned > 0) {
            ConfettiBurst(trigger = sum, origin = Offset(0.5f, 0.3f))
        }
    }
}

@Composable
private fun SumCell(label: String, modifier: Modifier, value: @Composable () -> Unit) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Kittie.colors.inkSoft)
        value()
    }
}

@Composable
private fun TokenStamp(tokens: Int, modifier: Modifier) {
    val c = Kittie.colors
    val slam = remember { Animatable(2.4f) }
    val alpha = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(tokens) {
        if (tokens <= 0) { slam.snapTo(1f); alpha.snapTo(0.55f); return@LaunchedEffect }
        delay(900)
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
