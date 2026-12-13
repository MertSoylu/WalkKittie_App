package com.mert.paticat.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.LocalReducedMotion
import com.mert.paticat.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Picks the illustration. Hunger between 25-45 uses the "tired" variants. */
@DrawableRes
fun catDrawable(state: CatState, hunger: Int): Int = when (state) {
    CatState.HUNGRY -> R.drawable.cat_hungry
    CatState.SAD -> if (hunger < 45) R.drawable.cat_tired_sad else R.drawable.cat_sad
    CatState.EXCITED -> R.drawable.cat_excited
    CatState.HAPPY -> if (hunger < 45) R.drawable.cat_sleep else R.drawable.cat_happy
}

/** Selected fur colour, provided once at the app root. */
val LocalCatCoat = compositionLocalOf { CatCoat.ORANGE }

/** Maps a base (orange) pose to the same pose in [coat]. Unknown drawables pass through. */
@DrawableRes
fun coatDrawable(@DrawableRes base: Int, coat: CatCoat): Int {
    if (coat == CatCoat.ORANGE) return base
    val pose = when (base) {
        R.drawable.cat_happy -> 0
        R.drawable.cat_excited -> 1
        R.drawable.cat_hungry -> 2
        R.drawable.cat_sad -> 3
        R.drawable.cat_sleep -> 4
        R.drawable.cat_tired_sad -> 5
        R.drawable.cat_walk -> 6
        R.drawable.cat_fishing -> 7
        R.drawable.cat_leap -> 8
        R.drawable.cat_blink -> 9
        R.drawable.cat_meow -> 10
        R.drawable.cat_walk_b -> 11
        else -> return base
    }
    val set = when (coat) {
        CatCoat.TUXEDO -> TUXEDO
        CatCoat.SILVER -> SILVER
        CatCoat.CALICO -> CALICO
        CatCoat.SIAMESE -> SIAMESE
        CatCoat.ORANGE -> return base
    }
    return set[pose]
}

private val TUXEDO = intArrayOf(
    R.drawable.cat_tuxedo_happy, R.drawable.cat_tuxedo_excited, R.drawable.cat_tuxedo_hungry, R.drawable.cat_tuxedo_sad,
    R.drawable.cat_tuxedo_sleep, R.drawable.cat_tuxedo_tired_sad, R.drawable.cat_tuxedo_walk,
    R.drawable.cat_tuxedo_fishing, R.drawable.cat_tuxedo_leap, R.drawable.cat_tuxedo_blink, R.drawable.cat_tuxedo_meow,
    R.drawable.cat_tuxedo_walk_b,
)
private val SILVER = intArrayOf(
    R.drawable.cat_silver_happy, R.drawable.cat_silver_excited, R.drawable.cat_silver_hungry, R.drawable.cat_silver_sad,
    R.drawable.cat_silver_sleep, R.drawable.cat_silver_tired_sad, R.drawable.cat_silver_walk,
    R.drawable.cat_silver_fishing, R.drawable.cat_silver_leap, R.drawable.cat_silver_blink, R.drawable.cat_silver_meow,
    R.drawable.cat_silver_walk_b,
)
private val CALICO = intArrayOf(
    R.drawable.cat_calico_happy, R.drawable.cat_calico_excited, R.drawable.cat_calico_hungry, R.drawable.cat_calico_sad,
    R.drawable.cat_calico_sleep, R.drawable.cat_calico_tired_sad, R.drawable.cat_calico_walk,
    R.drawable.cat_calico_fishing, R.drawable.cat_calico_leap, R.drawable.cat_calico_blink, R.drawable.cat_calico_meow,
    R.drawable.cat_calico_walk_b,
)
private val SIAMESE = intArrayOf(
    R.drawable.cat_siamese_happy, R.drawable.cat_siamese_excited, R.drawable.cat_siamese_hungry, R.drawable.cat_siamese_sad,
    R.drawable.cat_siamese_sleep, R.drawable.cat_siamese_tired_sad, R.drawable.cat_siamese_walk,
    R.drawable.cat_siamese_fishing, R.drawable.cat_siamese_leap, R.drawable.cat_siamese_blink, R.drawable.cat_siamese_meow,
    R.drawable.cat_siamese_walk_b,
)

/**
 * Frame-swap animation on top of a base pose: the happy cat blinks now and then and meows when
 * [meowKey] changes; the walking cat steps between two leg phases. Frames are pixel-aligned to their
 * base pose (see kittie-assets/align_frames.py), so outfits keep using the base pose's anchor.
 */
@Composable
private fun animatedFrame(@DrawableRes res: Int, reducedMotion: Boolean, meowKey: Int): Int {
    var frame by remember(res) { mutableIntStateOf(res) }
    if (reducedMotion) return res
    when (res) {
        R.drawable.cat_happy -> {
            LaunchedEffect(res) {
                while (true) {
                    delay(Random.nextLong(2600, 5600))
                    if (frame == res) { frame = R.drawable.cat_blink; delay(150); if (frame == R.drawable.cat_blink) frame = res }
                }
            }
            LaunchedEffect(meowKey) {
                if (meowKey == 0) return@LaunchedEffect
                frame = R.drawable.cat_meow; delay(650); frame = res
            }
        }
        R.drawable.cat_walk -> LaunchedEffect(res) {
            while (true) { delay(320); frame = if (frame == res) R.drawable.cat_walk_b else res }
        }
    }
    return frame
}

private class Heart(val id: Long, val x0: Float, val drift: Float, val size: Float, val tint: Int, val delayMs: Int) {
    val t = Animatable(0f)
}

/**
 * The cat is never still: it breathes (anchored at its paws), sways a little,
 * squash-and-stretches into a hop when tapped and releases a puff of hearts.
 * [bumpKey] lets the parent trigger the hop (e.g. after feeding or accepted pet).
 * Set [bounceOnTap] = false when the parent controls bounce via [bumpKey] (avoids double-bounce).
 */
@Composable
fun LivingCat(
    state: CatState,
    hunger: Int,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    onTap: (() -> Unit)? = null,
    bumpKey: Long = 0L,
    hearts: Boolean = true,
    showShadow: Boolean = true,
    hatId: String? = null,
    poseRes: Int? = null,
    bounceOnTap: Boolean = true,
    contentDescription: String? = null
) {
    val c = Kittie.colors
    val coat = LocalCatCoat.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val breathe = rememberInfiniteTransition(label = "breathe")
    val inhaleRaw by breathe.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = Motion.Emphasized), RepeatMode.Reverse), label = "in")
    val swayRaw by breathe.animateFloat(-1f, 1f, infiniteRepeatable(tween(5200, easing = Motion.Emphasized), RepeatMode.Reverse), label = "sway")
    // Read the clock only in draw/layer scope, including for the contact shadow.

    val squashX = remember { Animatable(1f) }
    val squashY = remember { Animatable(1f) }
    val hop = remember { Animatable(0f) }
    val particles = remember { mutableStateListOf<Heart>() }
    val palette = listOf(c.tangerine, c.blush, c.butter, c.teal)

    fun bounce() {
        if (!reducedMotion) {
            scope.launch {
                launch { squashX.animateTo(1.14f, tween(90)); squashX.animateTo(0.9f, tween(140)); squashX.animateTo(1f, Motion.jelly()) }
                launch { squashY.animateTo(0.84f, tween(90)); squashY.animateTo(1.1f, tween(140)); squashY.animateTo(1f, Motion.jelly()) }
                hop.animateTo(0f, tween(90))
                hop.animateTo(1f, tween(220, easing = Motion.EmphasizedDecelerate))
                hop.animateTo(0f, Motion.pop())
            }
        }
        if (hearts && !reducedMotion) {
            repeat(6) { i ->
                val h = Heart(
                    id = System.nanoTime() + i,
                    x0 = Random.nextFloat() * 0.5f + 0.25f,
                    drift = Random.nextFloat() * 2f - 1f,
                    size = Random.nextFloat() * 0.5f + 0.75f,
                    tint = i % palette.size,
                    delayMs = i * 60
                )
                particles += h
                scope.launch {
                    delay(h.delayMs.toLong())
                    h.t.animateTo(1f, tween(1300, easing = Motion.EmphasizedDecelerate))
                    particles.remove(h)
                }
            }
        }
    }

    LaunchedEffect(bumpKey) { if (bumpKey != 0L) bounce() }

    // Coat change = "magic paint": the new fur spreads out from the paws in a growing circle
    // while sparkles ride its edge.
    var shownCoat by remember { mutableStateOf(coat) }
    var oldCoat by remember { mutableStateOf<CatCoat?>(null) }
    val wipe = remember { Animatable(1f) }
    LaunchedEffect(coat) {
        if (coat == shownCoat) return@LaunchedEffect
        oldCoat = shownCoat
        shownCoat = coat
        if (reducedMotion) {
            oldCoat = null
        } else {
            wipe.snapTo(0f)
            wipe.animateTo(1f, tween(720, easing = Motion.Emphasized))
            oldCoat = null
        }
    }

    var meowKey by remember { mutableIntStateOf(0) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(size)
            .then(
                if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription }
                else Modifier
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (showShadow) {
            Canvas(Modifier.fillMaxWidth().size(size * 0.12f)) {
                val inhale = if (reducedMotion) 0f else inhaleRaw
                val k = 1f - hop.value * 0.35f
                val w = this.size.width * 0.55f * k * (1f + 0.02f * inhale)
                val baseAlpha = if (c.isDark) 0.32f else 0.13f
                for (layer in 1..3) {
                    val spread = w * (1f + layer * 0.105f)
                    val depth = this.size.height * (0.7f + layer * 0.15f)
                    drawOval(c.shadow.copy(alpha = baseAlpha * 0.24f * k),
                        Offset(center.x - spread / 2, center.y - depth / 2), Size(spread, depth))
                }
                drawOval(
                    c.shadow.copy(alpha = baseAlpha * (1f - hop.value * 0.4f)),
                    topLeft = Offset((this.size.width - w) / 2, this.size.height * 0.15f),
                    size = Size(w, this.size.height * 0.7f)
                )
            }
        }
        AnimatedContent(
            targetState = poseRes ?: catDrawable(state, hunger),
            transitionSpec = {
                (scaleIn(Motion.pop(), initialScale = 0.82f) + fadeIn(Motion.fade(200)))
                    .togetherWith(scaleOut(Motion.fade(160), targetScale = 1.08f) + fadeOut(Motion.fade(160)))
                    .using(SizeTransform(clip = false))
            },
            label = "catMood",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val inhale = if (reducedMotion) 0f else inhaleRaw
                    val sway = if (reducedMotion) 0f else swayRaw
                    transformOrigin = TransformOrigin(0.5f, 0.92f)
                    scaleX = squashX.value * (1f - 0.012f * inhale)
                    scaleY = squashY.value * (1f + 0.028f * inhale)
                    rotationZ = sway * 1.6f
                    translationY = -hop.value * this.size.height * 0.16f
                }
                .then(
                    if (onTap != null) Modifier.clickable(interaction, null, role = Role.Button) {
                        if (bounceOnTap) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            bounce()
                        }
                        meowKey++
                        onTap()
                    } else Modifier
                )
        ) { res ->
            val frame = animatedFrame(res, reducedMotion, meowKey)
            Box(Modifier.fillMaxSize()) {
                val previous = oldCoat
                if (previous != null) {
                    Image(painterResource(coatDrawable(frame, previous)), contentDescription = null, modifier = Modifier.fillMaxSize())
                }
                Image(
                    painterResource(coatDrawable(frame, shownCoat)), contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (previous != null) Modifier.drawWithContent {
                                val r = wipe.value * this.size.maxDimension * 1.15f
                                val circle = Path().apply {
                                    addOval(androidx.compose.ui.geometry.Rect(Offset(this@drawWithContent.size.width / 2f, this@drawWithContent.size.height * 0.9f), r))
                                }
                                clipPath(circle) { this@drawWithContent.drawContent() }
                            } else Modifier
                        )
                )
                AnimatedContent(
                    targetState = hatId,
                    transitionSpec = {
                        (scaleIn(Motion.pop(), initialScale = 1.35f) + fadeIn(Motion.fade(160)))
                            .togetherWith(fadeOut(Motion.fade(120)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "outfit",
                ) { h -> CatOutfit(res, h) }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            if (oldCoat != null) {
                val k = wipe.value
                val r = k * this.size.maxDimension * 1.15f
                val o = Offset(this.size.width / 2f, this.size.height * 0.9f)
                for (i in 0 until 9) {
                    val ang = (-PI.toFloat()) * (0.06f + 0.88f * i / 8f) + sin(k * 9f + i) * 0.08f
                    val p = o + Offset(cos(ang) * r, sin(ang) * r)
                    val col = palette[i % palette.size]
                    drawSparkle(p, (5f + 4f * sin(k * 12f + i * 1.7f).coerceAtLeast(0f)).dp.toPx(), col.copy(alpha = ((1f - k) * 1.2f).coerceAtMost(1f)))
                }
            }
            particles.forEach { p ->
                val t = p.t.value
                if (t <= 0f) return@forEach
                val x = this.size.width * p.x0 + sin(t * PI.toFloat() * 2f) * 14.dp.toPx() * p.drift
                val y = this.size.height * 0.42f - t * this.size.height * 0.5f
                val appear = (t * 5f).coerceAtMost(1f)
                val s = 13.dp.toPx() * p.size * (0.4f + 0.6f * appear)
                val alpha = (1f - ((t - 0.55f) / 0.45f).coerceIn(0f, 1f))
                drawHeart(Offset(x, y), s, palette[p.tint].copy(alpha = alpha), c.line.copy(alpha = alpha), rotation = p.drift * 18f)
            }
        }
    }
}

fun DrawScope.drawHeart(center: Offset, size: Float, fill: Color, outline: Color, rotation: Float = 0f) {
    val path = Path().apply {
        val s = size
        moveTo(0f, s * 0.35f)
        cubicTo(-s * 1.1f, -s * 0.35f, -s * 0.45f, -s * 1.05f, 0f, -s * 0.45f)
        cubicTo(s * 0.45f, -s * 1.05f, s * 1.1f, -s * 0.35f, 0f, s * 0.35f)
        close()
    }
    translate(center.x, center.y) {
        rotate(rotation, pivot = Offset.Zero) {
            drawPath(path, fill)
            drawPath(path, outline, style = Stroke(1.6.dp.toPx()))
        }
    }
}

private class Confetto(val angle: Float, val speed: Float, val spin: Float, val color: Int, val w: Float, val h: Float)

@Composable
fun ConfettiBurst(trigger: Any?, modifier: Modifier = Modifier, origin: Offset = Offset(0.5f, 0.45f)) {
    if (LocalReducedMotion.current) return
    val c = Kittie.colors
    val palette = listOf(c.tangerine, c.teal, c.butter, c.blush, c.mint, c.sky)
    val progress = remember { Animatable(1f) }
    val pieces = remember(trigger) {
        List(46) {
            Confetto(
                angle = Random.nextFloat() * 2f * PI.toFloat(),
                speed = Random.nextFloat() * 0.6f + 0.5f,
                spin = Random.nextFloat() * 720f - 360f,
                color = it % palette.size,
                w = Random.nextFloat() * 5f + 6f,
                h = Random.nextFloat() * 4f + 3f
            )
        }
    }
    LaunchedEffect(trigger) {
        if (trigger == null) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1800, easing = Motion.EmphasizedDecelerate))
    }
    if (progress.value >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        val t = progress.value
        val ox = size.width * origin.x
        val oy = size.height * origin.y
        val reach = size.minDimension * 0.65f
        pieces.forEach { p ->
            val d = reach * p.speed * t
            val x = ox + cos(p.angle) * d
            val y = oy + sin(p.angle) * d + t * t * size.height * 0.55f
            val alpha = (1f - ((t - 0.6f) / 0.4f).coerceIn(0f, 1f))
            translate(x, y) {
                rotate(p.spin * t, pivot = Offset.Zero) {
                    val flutter = cos(t * 18f + p.spin)
                    drawRect(
                        palette[p.color].copy(alpha = alpha),
                        topLeft = Offset(-p.w.dp.toPx() / 2, -p.h.dp.toPx() / 2 * flutter),
                        size = Size(p.w.dp.toPx(), (p.h.dp.toPx() * flutter).coerceAtLeast(1f))
                    )
                }
            }
        }
    }
}
