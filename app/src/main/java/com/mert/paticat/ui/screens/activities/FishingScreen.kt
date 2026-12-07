package com.mert.paticat.ui.screens.activities

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.FishCatalog
import com.mert.paticat.domain.model.FishSpecies
import com.mert.paticat.domain.repository.TokenPurchaseResult
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.CoinPill
import com.mert.paticat.ui.designsystem.ConfettiBurst
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieDialog
import com.mert.paticat.ui.designsystem.KittieIconButton
import com.mert.paticat.ui.designsystem.KittieMeter
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.contentOn
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

private enum class FishPhase { IDLE, WAIT, BITE, REEL, CAUGHT, LOST }

@Composable
internal fun ActivityTopBar(onBack: () -> Unit, tokens: Int, coins: Int, dark: Boolean = false) {
    val c = Kittie.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        KittieIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.ui_back),
            onClick = onBack,
            color = if (dark) Color(0xFF1A2B48) else c.card
        )
        Spacer(Modifier.weight(1f))
        TokenPill(tokens)
        Spacer(Modifier.width(8.dp))
        CoinPill(coins)
    }
}

internal fun fishRes(id: String): Int = when (id) {
    "fish_minnow" -> R.drawable.fish_minnow
    "fish_perch" -> R.drawable.fish_perch
    "fish_carp" -> R.drawable.fish_carp
    "fish_trout" -> R.drawable.fish_trout
    "fish_bream" -> R.drawable.fish_bream
    "fish_pike" -> R.drawable.fish_pike
    "fish_catfish" -> R.drawable.fish_catfish
    "fish_salmon" -> R.drawable.fish_salmon
    "fish_koi" -> R.drawable.fish_koi
    "fish_eel" -> R.drawable.fish_eel
    "fish_golden_carp" -> R.drawable.fish_golden_carp
    "fish_moon_fish" -> R.drawable.fish_moon_fish
    else -> R.drawable.fish_minnow
}

internal data class FishLook(val body: Color, val belly: Color, val fin: Color, val stretch: Float = 1f, val spots: Boolean = false, val glow: Boolean = false)

internal fun fishLook(id: String): FishLook = when (id) {
    "fish_minnow" -> FishLook(Color(0xFFB8C7D1), Color(0xFFEAF1F4), Color(0xFF8FA3B0), 0.85f)
    "fish_perch" -> FishLook(Color(0xFF9BBF6A), Color(0xFFF2E6B0), Color(0xFFE2774C))
    "fish_carp" -> FishLook(Color(0xFFC9A15B), Color(0xFFF3DFB0), Color(0xFFA87C3B))
    "fish_trout" -> FishLook(Color(0xFF8AA67A), Color(0xFFF4C7B8), Color(0xFF6E8A60), spots = true)
    "fish_bream" -> FishLook(Color(0xFFA8A9A0), Color(0xFFE7E6DC), Color(0xFF7D7E76), 0.9f)
    "fish_pike" -> FishLook(Color(0xFF6F8F5A), Color(0xFFE4E7C2), Color(0xFF4F6A40), 1.35f, spots = true)
    "fish_catfish" -> FishLook(Color(0xFF6B6157), Color(0xFFCDBFAE), Color(0xFF4B433C), 1.2f)
    "fish_salmon" -> FishLook(Color(0xFFE88A70), Color(0xFFF8D3C4), Color(0xFFC96650), 1.1f)
    "fish_koi" -> FishLook(Color(0xFFFFFFFF), Color(0xFFFFF4EA), Color(0xFFF29A3A), spots = true)
    "fish_eel" -> FishLook(Color(0xFF4E6E6A), Color(0xFFB9CFC6), Color(0xFF35504C), 1.8f)
    "fish_golden_carp" -> FishLook(Color(0xFFF4C542), Color(0xFFFFEBA6), Color(0xFFE39B1E), glow = true)
    "fish_moon_fish" -> FishLook(Color(0xFFCAD8F2), Color(0xFFF3F6FF), Color(0xFF8EA6D6), 0.95f, glow = true)
    else -> FishLook(Color(0xFF9FB7C6), Color(0xFFE6EEF2), Color(0xFF7792A3))
}

internal fun DrawScope.drawFish(c: Offset, len: Float, look: FishLook, ink: Color, silhouette: Boolean = false, wiggle: Float = 0f) {
    val l = len * look.stretch.coerceAtMost(1.4f); val h = len * 0.42f / look.stretch.coerceAtLeast(0.9f)
    if (look.glow && !silhouette) drawCircle(look.body.copy(alpha = 0.25f), l * 0.75f, c)
    val body = Path().apply {
        moveTo(c.x + l * 0.5f, c.y)
        cubicTo(c.x + l * 0.3f, c.y - h * 0.7f, c.x - l * 0.25f, c.y - h * 0.65f, c.x - l * 0.38f, c.y)
        cubicTo(c.x - l * 0.25f, c.y + h * 0.65f, c.x + l * 0.3f, c.y + h * 0.7f, c.x + l * 0.5f, c.y)
        close()
    }
    val tailY = wiggle * h * 0.25f
    val tail = Path().apply {
        moveTo(c.x - l * 0.34f, c.y)
        lineTo(c.x - l * 0.58f, c.y - h * 0.45f + tailY)
        quadraticTo(c.x - l * 0.5f, c.y + tailY, c.x - l * 0.58f, c.y + h * 0.45f + tailY)
        close()
    }
    val sw = Stroke(2.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round)
    if (silhouette) {
        drawPath(tail, ink.copy(alpha = 0.18f)); drawPath(body, ink.copy(alpha = 0.18f)); return
    }
    drawPath(tail, look.fin); drawPath(tail, ink, style = sw)
    drawPath(body, look.body)
    drawPath(Path().apply {
        moveTo(c.x + l * 0.45f, c.y + h * 0.05f)
        cubicTo(c.x + l * 0.2f, c.y + h * 0.55f, c.x - l * 0.2f, c.y + h * 0.5f, c.x - l * 0.33f, c.y + h * 0.05f)
        close()
    }, look.belly)
    if (look.spots) for (k in 0..3) drawCircle(look.fin.copy(alpha = 0.85f), h * 0.09f, Offset(c.x - l * 0.15f + k * l * 0.12f, c.y - h * 0.18f + (k % 2) * h * 0.12f))
    drawPath(body, ink, style = sw)
    drawCircle(Color.White, h * 0.12f, Offset(c.x + l * 0.28f, c.y - h * 0.08f))
    drawCircle(ink, h * 0.07f, Offset(c.x + l * 0.3f, c.y - h * 0.08f))
}

@Composable
fun FishingScreen(
    onBack: () -> Unit,
    onOpenWalk: () -> Unit = {},
    viewModel: ActivitiesViewModel = hiltViewModel()
) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    var phase by remember { mutableStateOf(FishPhase.IDLE) }
    var fish by remember { mutableStateOf<FishSpecies?>(null) }
    var isNewSpecies by remember { mutableStateOf(false) }
    var noTokens by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    var inspectedSpecies by remember { mutableStateOf<FishSpecies?>(null) }

    val inActiveCast = phase == FishPhase.WAIT || phase == FishPhase.BITE || phase == FishPhase.REEL
    val handleBack = {
        if (inActiveCast) askLeave = true else onBack()
    }
    BackHandler(enabled = inActiveCast) { askLeave = true }

    // waiting -> bite after a random pause; bite window 1.6 s before it escapes
    LaunchedEffect(phase) {
        when (phase) {
            FishPhase.WAIT -> {
                delay(Random.nextLong(1500, 3800))
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                phase = FishPhase.BITE
            }
            FishPhase.BITE -> {
                delay(1600)
                if (phase == FishPhase.BITE) phase = FishPhase.LOST
            }
            FishPhase.LOST -> {
                delay(1500)
                phase = FishPhase.IDLE
            }
            else -> Unit
        }
    }

    Box(Modifier.fillMaxSize()) {
        LakeBackdrop(phase, s.equippedHatId)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
            ActivityTopBar(handleBack, s.tokens, s.coins)
            Spacer(Modifier.height(10.dp))
            FishLog(
                log = s.fishLog,
                onInspect = { species -> inspectedSpecies = species }
            )
            Spacer(Modifier.weight(1f))

            AnimatedContent(
                targetState = phase,
                transitionSpec = { (slideInVertically(Motion.pop()) { it / 2 } + fadeIn()).togetherWith(slideOutVertically { it / 3 } + fadeOut()) },
                label = "fishPhase"
            ) { p ->
                when (p) {
                    FishPhase.IDLE -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        if (noTokens || s.tokens == 0) {
                            StickerSurface(
                                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                color = c.butter,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column {
                                    Text(
                                        stringResource(if (s.canBuyToken) R.string.act_no_tokens else R.string.token_limit_reached),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = contentOn(c.butter)
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        KittieButton(
                                            stringResource(R.string.tokens_go_walk),
                                            onClick = onOpenWalk,
                                            color = c.card,
                                            size = ButtonSize.Small
                                        )
                                        if (s.canBuyToken) {
                                            KittieButton(
                                                stringResource(R.string.token_buy_for, EconomyConfig.PLAY_TOKEN_PRICE),
                                                onClick = {
                                                    viewModel.buyToken { result ->
                                                        if (result == TokenPurchaseResult.BOUGHT) noTokens = false
                                                        else haptics.performHapticFeedback(HapticFeedbackType.Reject)
                                                    }
                                                },
                                                enabled = s.coins >= EconomyConfig.PLAY_TOKEN_PRICE,
                                                color = c.mint,
                                                size = ButtonSize.Small
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        KittieButton(
                            stringResource(R.string.fish_cast) + " · " + stringResource(R.string.act_cost_token),
                            onClick = {
                                if (viewModel.spendToken()) {
                                    noTokens = false
                                    val rolled = viewModel.rollFish()
                                    fish = rolled
                                    isNewSpecies = rolled.id !in s.fishLog
                                    phase = FishPhase.WAIT
                                } else {
                                    noTokens = true
                                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                                    viewModel.playSoftReject()
                                }
                            },
                            enabled = s.tokens > 0,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FishPhase.WAIT -> Bubble(stringResource(R.string.fish_wait))
                    FishPhase.BITE -> StickerSurface(
                        modifier = Modifier.fillMaxWidth().height(60.dp).pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown()
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                phase = FishPhase.REEL
                            }
                        },
                        color = c.blush,
                        corner = 20.dp,
                        elevation = 5.dp,
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(R.string.fish_bite),
                            style = MaterialTheme.typography.labelLarge,
                            color = contentOn(c.blush)
                        )
                    }
                    FishPhase.REEL -> fish?.let { f ->
                        ReelGame(
                            fishId = f.id,
                            rarity = f.rarity,
                            onWin = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                // Persist catch immediately so Sell/Feed never fail and crash/back cannot lose it!
                                viewModel.recordCatch(f.id)
                                phase = FishPhase.CAUGHT
                            },
                            onLose = {
                                viewModel.playSoftReject()
                                phase = FishPhase.LOST
                            }
                        )
                    }
                    FishPhase.CAUGHT -> fish?.let { f ->
                        CatchCard(
                            f = f,
                            isNew = isNewSpecies,
                            catFull = s.hunger >= 100,
                            onKeep = { phase = FishPhase.IDLE },
                            onSell = { viewModel.sellFish(f.id); phase = FishPhase.IDLE },
                            onFeed = { viewModel.feedFish(f.id); phase = FishPhase.IDLE }
                        )
                    }
                    FishPhase.LOST -> Bubble(stringResource(R.string.fish_lost))
                }
            }
        }
        if (phase == FishPhase.CAUGHT) ConfettiBurst(trigger = fish, origin = Offset(0.5f, 0.55f))
    }

    if (askLeave) {
        KittieDialog(
            title = stringResource(R.string.fish_leave_title),
            onDismiss = { askLeave = false }
        ) {
            Text(stringResource(R.string.fish_leave_body), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KittieButton(stringResource(R.string.ui_cancel), { askLeave = false }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(stringResource(R.string.ui_confirm), { askLeave = false; onBack() }, Modifier.weight(1f), color = c.blush, size = ButtonSize.Medium)
            }
        }
    }

    inspectedSpecies?.let { sp ->
        val held = s.fishLog[sp.id] ?: 0
        val catFull = s.hunger >= 100
        KittieDialog(
            title = stringResource(sp.nameResId),
            onDismiss = { inspectedSpecies = null }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                val rarityColor = when (sp.rarity) { 3 -> c.butter; 2 -> c.sky; else -> c.paperDeep }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KittieTag(stringResource(when (sp.rarity) { 3 -> R.string.fish_rarity_3; 2 -> R.string.fish_rarity_2; else -> R.string.fish_rarity_1 }), color = rarityColor)
                    KittieTag(stringResource(R.string.fish_held_count, held), color = c.card)
                }
                Image(
                    painterResource(fishRes(sp.id)),
                    contentDescription = stringResource(sp.nameResId),
                    modifier = Modifier.size(150.dp, 96.dp).padding(vertical = 8.dp)
                )
                if (held > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KittieButton(
                            stringResource(R.string.fish_sell, sp.coinValue),
                            onClick = { viewModel.sellFish(sp.id); if (held <= 1) inspectedSpecies = null },
                            modifier = Modifier.weight(1f),
                            color = c.butter,
                            size = ButtonSize.Medium
                        )
                        KittieButton(
                            if (catFull) stringResource(R.string.fish_cat_full) else stringResource(R.string.fish_feed, sp.hunger),
                            onClick = { viewModel.feedFish(sp.id); if (held <= 1) inspectedSpecies = null },
                            enabled = !catFull,
                            modifier = Modifier.weight(1f),
                            color = c.tangerine,
                            size = ButtonSize.Medium
                        )
                    }
                } else {
                    KittieButton(stringResource(R.string.ui_ok), { inspectedSpecies = null }, Modifier.fillMaxWidth(), color = c.card, size = ButtonSize.Medium)
                }
            }
        }
    }
}

@Composable
private fun Bubble(text: String) {
    val c = Kittie.colors
    StickerSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun LakeBackdrop(phase: FishPhase, hatId: String?) {
    val c = Kittie.colors
    val t = rememberInfiniteTransition(label = "lake")
    val loop by t.animateFloat(0f, 1f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "l")
    val bob by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "b")
    val dip = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        if (phase == FishPhase.BITE) repeat(3) { dip.animateTo(1f, tween(120)); dip.animateTo(0.3f, tween(160)) }
        dip.animateTo(0f, Motion.pop())
    }
    val cast = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        if (phase == FishPhase.WAIT) { cast.snapTo(0f); cast.animateTo(1f, tween(650, easing = Motion.EmphasizedDecelerate)) }
        if (phase == FishPhase.IDLE) cast.animateTo(0f, tween(300))
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val shore = h * 0.42f
            drawRect(Brush.verticalGradient(listOf(Color(0xFFBFE3E8), Color(0xFFE9F4EC)), endY = shore))
            for (i in 0..9) drawCircle(Color(0xFF7FB58B), w * 0.09f, Offset(w * i / 9f, shore - w * 0.02f))
            drawRect(Brush.verticalGradient(listOf(Color(0xFF6FB3C4), Color(0xFF3F8AA0)), startY = shore), Offset(0f, shore), Size(w, h - shore))
            for (i in 0 until 9) {
                val y = shore + (h - shore) * (0.08f + i * 0.1f)
                val o = sin(loop * 6.28f + i * 0.9f) * 18.dp.toPx()
                val x = (i * 37 % 100) / 100f * w * 0.75f
                drawLine(Color.White.copy(alpha = 0.35f), Offset(x + o, y), Offset(x + o + w * 0.22f, y), 2.dp.toPx(), StrokeCap.Round)
            }
            val dockTop = h * 0.74f
            drawRect(Color(0xFFB07A4E), Offset(0f, dockTop), Size(w * 0.55f, h * 0.05f))
            for (k in 1..5) drawLine(Color(0xFF8A5A3B), Offset(w * 0.55f * k / 6f, dockTop), Offset(w * 0.55f * k / 6f, dockTop + h * 0.05f), 2.dp.toPx())
            drawRect(c.line, Offset(0f, dockTop), Size(w * 0.55f, h * 0.05f), style = Stroke(2.dp.toPx()))
            for (k in 1..3) drawRect(Color(0xFF8A5A3B), Offset(w * 0.14f * k, dockTop + h * 0.05f), Size(8.dp.toPx(), h * 0.2f))
            val rodTip = Offset(w * 0.52f, dockTop - h * 0.22f)
            drawLine(Color(0xFF8A5A3B), Offset(w * 0.27f, dockTop - h * 0.05f), rodTip, 4.dp.toPx(), StrokeCap.Round)
            drawCircle(c.line, 5.dp.toPx(), Offset(w * 0.3f, dockTop - h * 0.065f))
            if (cast.value > 0f) {
                val target = Offset(w * 0.78f, shore + (h - shore) * 0.32f)
                val bobber = Offset(
                    rodTip.x + (target.x - rodTip.x) * cast.value,
                    rodTip.y + (target.y - rodTip.y) * cast.value - sin(cast.value * Math.PI.toFloat()) * h * 0.12f
                ) + Offset(0f, (bob * 3 + dip.value * 14).dp.toPx())
                drawPath(Path().apply {
                    moveTo(rodTip.x, rodTip.y)
                    quadraticTo((rodTip.x + bobber.x) / 2, maxOf(rodTip.y, bobber.y) + 20.dp.toPx(), bobber.x, bobber.y)
                }, c.line.copy(alpha = 0.7f), style = Stroke(1.4.dp.toPx()))
                if (cast.value >= 1f) {
                    val ring = (loop * 3) % 1f
                    drawOval(Color.White.copy(alpha = 0.6f * (1 - ring)), Offset(bobber.x - (12 + ring * 30).dp.toPx(), bobber.y + 4.dp.toPx() - (3 + ring * 6).dp.toPx()),
                        Size((24 + ring * 60).dp.toPx(), (6 + ring * 12).dp.toPx()), style = Stroke(1.5.dp.toPx()))
                }
                drawArc(Color(0xFFE2574C), 180f, 180f, true, Offset(bobber.x - 9.dp.toPx(), bobber.y - 9.dp.toPx()), Size(18.dp.toPx(), 18.dp.toPx()))
                drawArc(Color.White, 0f, 180f, true, Offset(bobber.x - 9.dp.toPx(), bobber.y - 9.dp.toPx()), Size(18.dp.toPx(), 18.dp.toPx()))
                drawCircle(c.line, 9.dp.toPx(), bobber, style = Stroke(1.8.dp.toPx()))
            }
        }
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.745f), contentAlignment = Alignment.BottomStart) {
            LivingCat(
                state = if (phase == FishPhase.CAUGHT) CatState.EXCITED else if (phase == FishPhase.LOST) CatState.SAD else CatState.HAPPY,
                hunger = 80,
                size = 130.dp,
                hearts = false,
                showShadow = false,
                hatId = hatId,
                bumpKey = if (phase == FishPhase.CAUGHT) 1L else 0L,
                modifier = Modifier.padding(start = 20.dp)
            )
        }
    }
}

/** Twelve slots: silhouettes until discovered (stays discovered even after selling/feeding). Tappable to inspect/sell/feed! */
@Composable
private fun FishLog(log: Map<String, Int>, onInspect: (FishSpecies) -> Unit) {
    val c = Kittie.colors
    val species = FishCatalog.ALL
    val discoveredCount = species.count { it.id in log }
    StickerSurface(
        Modifier.fillMaxWidth(),
        color = c.card.copy(alpha = 0.94f),
        corner = 20.dp,
        elevation = 3.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column {
            Text(stringResource(R.string.fish_log, discoveredCount), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            Spacer(Modifier.height(6.dp))
            species.chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { sp ->
                        val discovered = sp.id in log
                        val held = log[sp.id] ?: 0
                        Box(
                            Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clickable(enabled = discovered) { onInspect(sp) },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painterResource(fishRes(sp.id)),
                                contentDescription = if (discovered) stringResource(sp.nameResId) else null,
                                colorFilter = if (discovered) null else ColorFilter.tint(c.ink.copy(alpha = 0.22f)),
                                modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 4.dp)
                            )
                            if (held > 0) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(c.butter)
                                        .border(1.dp, c.line, CircleShape)
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text("$held", style = MaterialTheme.typography.labelSmall, color = contentOn(c.butter))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelGame(fishId: String, rarity: Int, onWin: () -> Unit, onLose: () -> Unit) {
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    var holding by remember { mutableStateOf(false) }
    var zone by remember { mutableFloatStateOf(0.35f) }
    var zoneVel by remember { mutableFloatStateOf(0f) }
    var fishY by remember { mutableFloatStateOf(0.5f) }
    var fishTarget by remember { mutableFloatStateOf(0.5f) }
    var progress by remember { mutableFloatStateOf(0.45f) }
    val zoneH = 0.30f - rarity * 0.03f
    val restless = 0.5f + rarity * 0.42f
    val look = remember(fishId) { fishLook(fishId) }

    LaunchedEffect(Unit) {
        var last = 0L; var nextTurn = 0f; var grace = 0.45f
        while (true) {
            val done = withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                grace = (grace - dt).coerceAtLeast(0f)
                zoneVel += (if (holding) 2.6f else -2.1f) * dt
                zoneVel *= 0.92f
                zone = (zone + zoneVel * dt * 1.6f).coerceIn(0f, 1f - zoneH)
                if (zone <= 0f || zone >= 1f - zoneH) zoneVel *= -0.3f
                nextTurn -= dt
                if (nextTurn <= 0f) { fishTarget = Random.nextFloat() * 0.9f + 0.05f; nextTurn = Random.nextFloat() * 1.4f / restless + 0.3f }
                fishY += (fishTarget - fishY) * dt * 2.2f * restless
                val inside = fishY in zone..(zone + zoneH)
                val delta = when {
                    inside -> 0.32f * dt
                    grace > 0f -> 0f
                    else -> -0.13f * dt
                }
                progress = (progress + delta).coerceIn(0f, 1f)
                when { progress >= 1f -> 1; progress <= 0f -> -1; else -> 0 }
            }
            if (done == 1) { onWin(); break }
            if (done == -1) { onLose(); break }
        }
    }
    LaunchedEffect(holding) { if (holding) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }

    StickerSurface(Modifier.fillMaxWidth().height(260.dp).pointerInput(Unit) {
        awaitEachGesture { awaitFirstDown(); holding = true; waitForUpOrCancellation(); holding = false }
    }, contentPadding = PaddingValues(16.dp)) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.fish_bite), style = MaterialTheme.typography.titleLarge, color = c.ink)
                Text(stringResource(R.string.fish_hold_hint), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
                KittieMeter(progress, c.mint, warn = progress < 0.2f)
            }
            Spacer(Modifier.width(16.dp))
            Canvas(Modifier.width(64.dp).fillMaxHeight()) {
                val r = CornerRadius(16.dp.toPx())
                drawRoundRect(Color(0xFF3F8AA0), cornerRadius = r)
                val zTop = size.height * (1f - zone - zoneH)
                drawRoundRect(c.mint.copy(alpha = if (holding) 0.95f else 0.75f), Offset(4.dp.toPx(), zTop), Size(size.width - 8.dp.toPx(), size.height * zoneH), r)
                drawRoundRect(c.line, Offset(4.dp.toPx(), zTop), Size(size.width - 8.dp.toPx(), size.height * zoneH), r, style = Stroke(2.dp.toPx()))
                val fy = size.height * (1f - fishY)
                drawFish(Offset(size.width / 2, fy), size.width * 0.7f, look, c.ink, wiggle = sin(fishY * 40f))
                drawRoundRect(c.line, cornerRadius = r, style = Stroke(2.dp.toPx()))
            }
        }
    }
}

@Composable
private fun CatchCard(
    f: FishSpecies,
    isNew: Boolean,
    catFull: Boolean,
    onKeep: () -> Unit,
    onSell: () -> Unit,
    onFeed: () -> Unit
) {
    val c = Kittie.colors
    val name = stringResource(f.nameResId)
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(f) { pop.animateTo(1f, Motion.jelly()) }
    val wig = rememberInfiniteTransition(label = "w").animateFloat(-1f, 1f, infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "wg")
    StickerSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            val rarityColor = when (f.rarity) { 3 -> c.butter; 2 -> c.sky; else -> c.paperDeep }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KittieTag(stringResource(when (f.rarity) { 3 -> R.string.fish_rarity_3; 2 -> R.string.fish_rarity_2; else -> R.string.fish_rarity_1 }), color = rarityColor)
                if (isNew) KittieTag(stringResource(R.string.fish_new_badge), color = c.tangerine)
            }
            Image(
                painterResource(fishRes(f.id)), contentDescription = name,
                modifier = Modifier.size(170.dp, 110.dp).padding(vertical = 6.dp)
                    .graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = wig.value * 4f }
            )
            Text(stringResource(R.string.fish_caught, name), style = MaterialTheme.typography.headlineSmall, color = c.ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                KittieButton(stringResource(R.string.fish_keep), onKeep, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(stringResource(R.string.fish_sell, f.coinValue), onSell, Modifier.weight(1f), color = c.butter, size = ButtonSize.Medium)
            }
            Spacer(Modifier.height(8.dp))
            KittieButton(
                text = if (catFull) stringResource(R.string.fish_cat_full) else stringResource(R.string.fish_feed, f.hunger),
                onClick = onFeed,
                enabled = !catFull,
                modifier = Modifier.fillMaxWidth(),
                color = c.tangerine,
                size = ButtonSize.Medium
            )
        }
    }
}
