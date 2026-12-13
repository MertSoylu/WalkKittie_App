package com.mert.paticat.ui.screens.activities

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.FishCatalog
import com.mert.paticat.domain.model.FishSpecies
import com.mert.paticat.domain.repository.TokenPurchaseResult
import com.mert.paticat.ui.designsystem.*
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.LocalReducedMotion
import com.mert.paticat.ui.theme.contentOn
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import androidx.compose.ui.semantics.onClick

private enum class Cast { READY, DRIFT, STRIKE, FIGHT, LANDED, ESCAPED }

private val FishSpecies.art: Int get() = when (this) {
    FishCatalog.PERCH -> R.drawable.fish_perch
    FishCatalog.CARP -> R.drawable.fish_carp
    FishCatalog.TROUT -> R.drawable.fish_trout
    FishCatalog.BREAM -> R.drawable.fish_bream
    FishCatalog.PIKE -> R.drawable.fish_pike
    FishCatalog.CATFISH -> R.drawable.fish_catfish
    FishCatalog.SALMON -> R.drawable.fish_salmon
    FishCatalog.KOI -> R.drawable.fish_koi
    FishCatalog.EEL -> R.drawable.fish_eel
    FishCatalog.GOLDEN_CARP -> R.drawable.fish_golden_carp
    FishCatalog.MOON_FISH -> R.drawable.fish_moon_fish
    else -> R.drawable.fish_minnow
}

/** Keep the original rarity, acceleration, grace and escape rules independent of rendering. */
private class Reel(val fish: FishSpecies, val discovery: Boolean) {
    val span = 0.30f - fish.rarity * 0.03f
    private val speed = 0.5f + fish.rarity * 0.42f
    private var velocity = 0f
    private var turn = 0f
    private var target = 0.5f
    private var grace = 0.45f
    var held by mutableStateOf(false)
    var zone by mutableFloatStateOf(0.35f)
    var depth by mutableFloatStateOf(0.5f)
    var progress by mutableFloatStateOf(0.45f)
    val inside get() = depth in zone..(zone + span)

    fun tick(dt: Float) {
        grace -= dt
        velocity = (velocity + (if (held) 2.6f else -2.1f) * dt) * 0.92f
        zone = (zone + velocity * dt * 1.6f).coerceIn(0f, 1f - span)
        if (zone <= 0f || zone >= 1f - span) velocity *= -0.3f
        turn -= dt
        if (turn <= 0f) {
            target = Random.nextFloat() * 0.9f + 0.05f
            turn = Random.nextFloat() * 1.4f / speed + 0.3f
        }
        depth += (target - depth) * dt * 2.2f * speed
        val rate = if (inside) 0.32f else if (grace > 0f) 0f else -0.13f
        progress = (progress + rate * dt).coerceIn(0f, 1f)
    }
}

@Composable
fun FishingScreen(onBack: () -> Unit, onOpenWalk: () -> Unit = {}, viewModel: ActivitiesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshOnResume()
        onPauseOrDispose {}
    }
    val c = Kittie.colors
    val feedback = LocalHapticFeedback.current
    val reduced = LocalReducedMotion.current
    var phase by remember { mutableStateOf(Cast.READY) }
    var reel by remember { mutableStateOf<Reel?>(null) }
    var album by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var short by remember { mutableStateOf(false) }
    val active = phase == Cast.DRIFT || phase == Cast.STRIKE || phase == Cast.FIGHT
    BackHandler(active) { confirm = true }
    LaunchedEffect(phase) {
        when (phase) {
            Cast.DRIFT -> {
                delay(Random.nextLong(1500, 3800))
                feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                phase = Cast.STRIKE
            }
            Cast.STRIKE -> {
                delay(1600)
                if (phase == Cast.STRIKE) phase = Cast.ESCAPED
            }
            Cast.FIGHT -> {
                val cast = requireNotNull(reel)
                var last = 0L
                while (cast.progress > 0f && cast.progress < 1f) {
                    withFrameNanos { now ->
                        cast.tick(if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f))
                        last = now
                    }
                }
                if (cast.progress == 1f) {
                    feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.recordCatch(cast.fish.id)
                    phase = Cast.LANDED
                } else {
                    viewModel.playSoftReject()
                    phase = Cast.ESCAPED
                }
            }
            Cast.ESCAPED -> {
                delay(1500)
                phase = Cast.READY
            }
            else -> Unit
        }
    }
    var casting by remember { mutableStateOf(false) }
    fun castLine() {
        if (phase != Cast.READY) return
        if (casting) return
        casting = true
        viewModel.spendTokenForCast { spent ->
            casting = false
            if (phase != Cast.READY) return@spendTokenForCast
            if (spent) {
                short = false
                val fish = viewModel.rollFish()
                reel = Reel(fish, fish.id !in state.fishLog)
                phase = Cast.DRIFT
            } else {
                short = true
                feedback.performHapticFeedback(HapticFeedbackType.Reject)
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Lake(phase, state.equippedHatId)
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            GameBar(state) { if (active) confirm = true else onBack() }
            Spacer(Modifier.height(10.dp))
            if (phase == Cast.READY) {
                KittieButton(stringResource(R.string.fish_log, FishCatalog.ALL.count { it.id in state.fishLog }),
                    { album = true }, color = c.card, size = ButtonSize.Small)
            }
            val playable = phase == Cast.STRIKE || phase == Cast.FIGHT
            Box(Modifier.weight(1f).fillMaxWidth().pointerInput(playable, reel) {
                val cast = reel ?: return@pointerInput
                if (!playable) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown()
                    if (phase == Cast.STRIKE) {
                        feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        phase = Cast.FIGHT
                    } else feedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    cast.held = true
                    try { waitForUpOrCancellation() } finally { cast.held = false }
                }
            }, contentAlignment = Alignment.BottomCenter) {
                when (phase) {
                    Cast.READY -> Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).dropIn()) {
                        if (state.tokens == 0 || short) {
                            StickerSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(stringResource(if (state.canBuyToken) R.string.act_no_tokens else R.string.token_limit_reached),
                                        style = MaterialTheme.typography.bodyMedium, color = c.ink)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        KittieButton(stringResource(R.string.tokens_go_walk), onOpenWalk, Modifier.weight(1f),
                                            c.sky, size = ButtonSize.Small)
                                        if (state.canBuyToken) {
                                            KittieButton(stringResource(R.string.token_buy_for, EconomyConfig.PLAY_TOKEN_PRICE), {
                                                viewModel.buyToken {
                                                    if (it == TokenPurchaseResult.BOUGHT) short = false
                                                    else feedback.performHapticFeedback(HapticFeedbackType.Reject)
                                                }
                                            }, Modifier.weight(1f), c.mint, enabled = state.coins >= EconomyConfig.PLAY_TOKEN_PRICE,
                                                size = ButtonSize.Small)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        KittieButton(stringResource(R.string.fish_cast) + " · " + stringResource(R.string.act_cost_token),
                            ::castLine, Modifier.fillMaxWidth(), enabled = state.tokens > 0)
                    }
                    Cast.DRIFT, Cast.ESCAPED, Cast.STRIKE -> {
                        val strike = phase == Cast.STRIKE
                        val fill = if (strike) c.butter else c.card
                        val text = stringResource(when (phase) {
                            Cast.DRIFT -> R.string.fish_wait
                            Cast.STRIKE -> R.string.fish_bite
                            else -> R.string.fish_lost
                        })
                        val hook = if (strike) Modifier.semantics {
                            onClick { phase = Cast.FIGHT; true }
                        } else Modifier
                        StickerSurface(Modifier.fillMaxWidth().then(hook).dropIn(key = phase), color = fill,
                            contentPadding = PaddingValues(20.dp), contentAlignment = Alignment.Center) {
                            Text(text, style = MaterialTheme.typography.titleLarge, color = contentOn(fill))
                        }
                    }
                    Cast.FIGHT -> ReelPool(requireNotNull(reel))
                    Cast.LANDED -> {
                        val cast = requireNotNull(reel)
                        StickerSurface(Modifier.fillMaxWidth().dropIn(), contentPadding = PaddingValues(16.dp)) {
                            Specimen(cast.fish, state, viewModel, cast.discovery, caught = true) { phase = Cast.READY }
                        }
                    }
                }
            }
        }
        if (phase == Cast.LANDED && !reduced) ConfettiBurst(trigger = reel, origin = Offset(0.5f, 0.62f))
    }
    if (confirm && active) LeaveGame(R.string.fish_leave_title, R.string.fish_leave_body, R.string.ui_confirm,
        { confirm = false }, { confirm = false; onBack() })
    LaunchedEffect(active) { if (!active) confirm = false }
    if (album) LakeLog(state, viewModel) { album = false }
}

@Composable
private fun LakeLog(state: ActivitiesUiState, vm: ActivitiesViewModel, close: () -> Unit) {
    val c = Kittie.colors
    var chosen by remember { mutableStateOf<FishSpecies?>(null) }
    val fish = chosen
    val count = FishCatalog.ALL.count { it.id in state.fishLog }
    fun back() { if (chosen != null) chosen = null else close() }
    KittieDialog(::back, if (fish == null) stringResource(R.string.fish_log, count) else stringResource(fish.nameResId)) {
        if (fish != null) Specimen(fish, state, vm, false, false, ::back)
        else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FishCatalog.ALL.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { sp ->
                        val held = state.fishLog[sp.id]
                        StickerSurface(Modifier.weight(1f).height(68.dp), color = if (held == null) c.paperDeep else c.card,
                            corner = 14.dp, elevation = 3.dp, enabled = held != null, onClick = { chosen = sp }) {
                            Image(painterResource(sp.art), if (held != null) stringResource(sp.nameResId) else null,
                                Modifier.fillMaxSize().padding(6.dp),
                                colorFilter = if (held == null) ColorFilter.tint(c.ink.copy(alpha = 0.2f)) else null)
                            if (held != null && held > 0) Text(held.toString(),
                                Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(CircleShape).background(c.butter).padding(horizontal = 6.dp),
                                color = c.onAccent, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            KittieButton(stringResource(R.string.walk_done), close, Modifier.fillMaxWidth(), size = ButtonSize.Medium)
        }
    }
}

@Composable
private fun Specimen(fish: FishSpecies, state: ActivitiesUiState, vm: ActivitiesViewModel,
    discovery: Boolean, caught: Boolean, close: () -> Unit) {
    val c = Kittie.colors
    val held = state.fishLog[fish.id] ?: 0
    val time by rememberFrameSeconds()
    val full = state.hunger >= 100
    val name = stringResource(fish.nameResId)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (caught) Text(stringResource(R.string.fish_caught, name), color = c.ink,
            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Box(Modifier.fillMaxWidth().height(114.dp).clip(RoundedCornerShape(22.dp)).background(c.paperDeep),
            contentAlignment = Alignment.Center) {
            StageLight(Modifier.matchParentSize(), if (fish.rarity == 3) c.butter else c.teal)
            if (fish.rarity == 3) HoloFoil(Modifier.matchParentSize())
            Image(painterResource(fish.art), name, Modifier.size(172.dp, 96.dp).graphicsLayer {
                rotationZ = 4f * sin(time * 2.2f)
                translationY = 4.dp.toPx() * sin(time * 2.2f)
            })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KittieTag(stringResource(when (fish.rarity) {
                3 -> R.string.fish_rarity_3
                2 -> R.string.fish_rarity_2
                else -> R.string.fish_rarity_1
            }), color = if (fish.rarity == 3) c.butter else c.sky)
            if (discovery) KittieTag(stringResource(R.string.fish_new_badge), color = c.mint)
            if (!caught) KittieTag(stringResource(R.string.fish_held_count, held), color = c.card)
        }
        if (caught || held > 0) {
            KittieButton(stringResource(R.string.fish_sell, fish.coinValue), {
                vm.sellFish(fish.id)
                if (caught || held <= 1) close()
            }, Modifier.fillMaxWidth(), c.butter, size = ButtonSize.Medium)
            KittieButton(if (full) stringResource(R.string.fish_cat_full) else stringResource(R.string.fish_feed, fish.hunger), {
                vm.feedFish(fish.id)
                if (caught || held <= 1) close()
            }, Modifier.fillMaxWidth(), c.mint, enabled = !full, size = ButtonSize.Medium)
        }
        KittieButton(stringResource(if (caught) R.string.fish_keep else R.string.ui_back), close,
            Modifier.fillMaxWidth(), c.card, size = ButtonSize.Medium)
    }
}

@Composable
private fun ReelPool(reel: Reel) {
    val c = Kittie.colors
    val time by rememberFrameSeconds()
    StickerSurface(Modifier.fillMaxWidth().heightIn(min = 224.dp, max = 390.dp).fillMaxHeight(0.68f).dropIn(),
        color = Color(0xFF163549), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Canvas(Modifier.weight(1f, fill = false).size(100.dp)) {
                    val color = if (reel.inside) c.mint else if (reel.progress < 0.2f) c.blush else c.butter
                    val r = size.minDimension * 0.41f
                    bloom(center, r, color.copy(alpha = 0.45f))
                    drawCircle(Color(0xFF091B30), r, style = Stroke(r * 0.23f))
                    drawArc(color, -90f, 360 * reel.progress, false, center - Offset(r, r), Size(2*r, 2*r),
                        style = Stroke(r * 0.17f, cap = StrokeCap.Round))
                    rotate(if (reel.held) -10f else 10f) { drawPaw(center, r * if (reel.held) 1.15f else 0.95f, color) }
                }
                Text(stringResource(R.string.fish_hold_hint), color = Color.White, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium)
            }
            val painter = painterResource(reel.fish.art)
            Canvas(Modifier.fillMaxHeight().weight(0.83f).clip(RoundedCornerShape(28.dp))) {
                val w = size.width
                val h = size.height
                val depth = h * 0.82f
                val waterline = h * 0.09f
                drawRect(Brush.verticalGradient(listOf(Color(0xFF66CDD3), Color(0xFF267BA1), Color(0xFF153052))))
                repeat(16) { i ->
                    val p = Offset((i * 73 % 99) * w / 99, h * (1 - (i * 0.27f + time * 0.11f) % 1f))
                    drawCircle(Color(0x66FFFFFF), (2 + i % 4).dp.toPx(), p, style = Stroke(1.dp.toPx()))
                }
                val y = waterline + depth * (1f - reel.zone - reel.span)
                val box = Size((w - 8.dp.toPx()).coerceAtLeast(0f), depth * reel.span)
                val pos = Offset(4.dp.toPx(), y)
                val radius = CornerRadius(14.dp.toPx())
                drawRoundRect(Color(0xFF83F5AF).copy(alpha = if (reel.inside) 0.92f else 0.52f), pos, box, radius)
                drawRoundRect(Color.White, pos, box, radius, style = Stroke(2.dp.toPx()))
                val fishY = waterline + depth * (1 - reel.depth)
                val ratio = painter.intrinsicSize.width / painter.intrinsicSize.height
                val fishWidth = minOf(w * 0.86f, h * 0.18f * ratio)
                val fishHeight = fishWidth / ratio
                translate(center.x - fishWidth / 2, fishY - fishHeight / 2) {
                    rotate(sin(time * 9f) * 6, Offset(fishWidth / 2, fishHeight / 2)) {
                        with(painter) { draw(Size(fishWidth, fishHeight)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Lake(phase: Cast, hat: String?) {
    val time by rememberFrameSeconds()
    val line = remember { Path() }
    val cast by animateFloatAsState(
        if (phase == Cast.DRIFT || phase == Cast.STRIKE || phase == Cast.FIGHT) 1f else 0f,
        tween(if (phase == Cast.DRIFT) 620 else 340, easing = Motion.EmphasizedDecelerate), label = "cast")
    val strike = phase == Cast.STRIKE
    val ink = Color(0xFF243F47)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Landscape(Activity.FISHING, Modifier.matchParentSize())
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val t = time
            for (i in 0..36) {
                val y = h * (0.45f + i % 17 * 0.026f)
                val x = w * (i * 37 % 103) / 103f + sin(t + i) * w * 0.04f
                val p = Offset(x, y)
                drawLine(Color(0x54FFEECF), p, p + Offset(w * (0.035f + 0.025f * sin(i + t)), 0f),
                    1.6.dp.toPx(), StrokeCap.Round)
                if (i % 5 == 0) drawSparkle(p, (3f + 2.9f * sin(i + t * 2)).dp.toPx(), Color(0xDDFFF8DB))
            }
            repeat(6) { i ->
                val x = w * (0.96f - (i % 3) * 0.1f)
                val p = Offset(x, h * (0.69f + i * 0.025f) + sin(i + t) * 2.dp.toPx())
                val r = w * 0.062f
                drawOval(ink.copy(alpha = 0.36f), p - Offset(r, 0f), Size(2 * r, r * 0.52f))
                drawArc(Color(0xFF79C09C), 20f, 327f, true, p - Offset(r, r * 0.3f), Size(2 * r, r * 0.6f))
                if (i % 3 == 1) flower(p - Offset(0f, r * 0.22f), r * 0.48f, Color(0xFFFFD1D9))
            }
            val deck = h * 0.67f
            repeat(3) { i ->
                val x = w * (0.04f + i * 0.19f)
                drawLine(ink, Offset(x, deck), Offset(x, deck + h * 0.14f), w * 0.046f)
                drawLine(Color(0xFFA65D44), Offset(x, deck), Offset(x, deck + h * 0.128f), w * 0.033f)
            }
            repeat(7) { i ->
                val start = Offset(w * 0.074f * i, deck)
                val plank = Size(w * 0.073f, h * 0.047f)
                val corners = CornerRadius(3.dp.toPx())
                drawRoundRect(ink, start + Offset(0f, 5.dp.toPx()), plank, corners)
                drawRoundRect(if (i % 2 == 0) Color(0xFFE4995D) else Color(0xFFCB7852), start, plank, corners)
                drawRoundRect(ink, start, plank, corners, style = Stroke(1.dp.toPx()))
                drawLine(Color(0xFFFFDB9A), start + Offset(2.dp.toPx(), 2.dp.toPx()),
                    start + Offset(plank.width - 2.dp.toPx(), 2.dp.toPx()), 2.dp.toPx())
                drawCircle(ink, 1.5.dp.toPx(), start + Offset(plank.width / 2, plank.height * 0.72f))
            }
            // The cat sprite (cat_fishing) holds the rod; its tip sits at (0.95, 0.15) of the sprite.
            val catPx = minOf(w * 0.39f, h * 0.27f)
            val tip = Offset(w * 0.042f + catPx * 0.95f, h * 0.68f - catPx + catPx * (0.15f + if (strike) 0.02f else 0f))
            val splash = Offset(w * 0.76f, h * 0.58f)
            val bob = tip + (splash - tip) * cast + Offset(0f,
                (1f - cast) * h * 0.11f - h * 0.18f * sin(cast * PI.toFloat()) +
                    (if (strike) 12f * abs(sin(t * 12)) else 3f * sin(t * 3)).dp.toPx())
            line.reset()
            line.moveTo(tip.x, tip.y)
            line.quadraticTo(tip.x, bob.y + 8.dp.toPx(), bob.x, bob.y)
            drawPath(line, ink, style = Stroke(1.4.dp.toPx()))
            if (cast > 0.98f) {
                repeat(3) { k ->
                    val f = (t * (if (strike) 1.9f else 0.65f) + k / 3f) % 1f
                    val r = (12f + f * 44f).dp.toPx()
                    drawOval(Color.White.copy(alpha = (1 - f) * 0.76f),
                        splash - Offset(r, r * 0.27f - 6.dp.toPx()), Size(r * 2, r * 0.54f), style = Stroke(1.6.dp.toPx()))
                }
            }
            if (strike) {
                bloom(bob, 70.dp.toPx(), Color(0xC9FFDF70))
                repeat(12) { i ->
                    val f = (t * 2 + i * 0.17f) % 1f
                    val p = bob + Offset((i - 5.5f) * f * 10.dp.toPx(), -sin(f * PI.toFloat()) * (24 + i % 3 * 12).dp.toPx())
                    drawCircle(Color.White.copy(alpha = 1 - f), 3.dp.toPx(), p)
                }
            }
            val r = 11.dp.toPx()
            drawCircle(ink, r * 1.16f, bob)
            drawCircle(Color.White, r, bob)
            drawArc(Color(0xFFFF6457), 180f, 180f, true, bob - Offset(r, r), Size(r * 2, r * 2))
            drawCircle(Color.White, r * 0.16f, bob - Offset(r * 0.42f, r * 0.4f))
        }
        val catSize = minOf(maxWidth * 0.39f, maxHeight * 0.27f)
        LivingCat(CatState.HAPPY, 80, Modifier.padding(start = maxWidth * 0.042f, top = maxHeight * 0.68f - catSize),
            catSize, hatId = hat, hearts = false, bumpKey = if (phase == Cast.LANDED) 1L else 0L,
            poseRes = R.drawable.cat_fishing)
    }
}
