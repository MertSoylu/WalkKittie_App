package com.mert.paticat.ui.designsystem

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * "Delight" layer of the sticker storybook: small, physical effects that make the paper world
 * feel alive — device-tilt parallax, holographic foil, a hand-drawn flame, self-drawing ticks,
 * bouncy lettering and a shared frame clock. Everything degrades to static under Reduced Motion.
 */

// ------------------------------------------------------------------ frame clock

/** Seconds since first composition, advancing every frame. Read it only inside draw lambdas. */
@Composable
fun rememberFrameSeconds(): State<Float> {
    val reduced = LocalReducedMotion.current
    val t = remember { mutableFloatStateOf(0f) }
    if (!reduced) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            while (true) withFrameMillis { t.floatValue = (it - start) / 1000f }
        }
    }
    return t
}

// ------------------------------------------------------------------ device tilt

/**
 * One gravity listener shared by every caller (ref-counted). Emits a *relative* tilt in -1..1
 * that slowly re-centres on however the phone is being held, so the effect never gets "stuck".
 */
private object TiltSensor : SensorEventListener {
    val tilt = mutableStateOf(Offset.Zero)
    private var users = 0
    private var manager: SensorManager? = null
    private var baseX = Float.NaN
    private var baseY = 0f
    private var fastX = 0f
    private var fastY = 0f
    private var lastNs = 0L

    fun acquire(context: Context) {
        users++
        if (manager != null) return
        val sm = context.getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        manager = sm
        baseX = Float.NaN
        lastNs = 0L
        sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun release() {
        if (users > 0) users--
        if (users > 0) return
        manager?.unregisterListener(this)
        manager = null
        tilt.value = Offset.Zero
    }

    override fun onSensorChanged(e: SensorEvent) {
        val x = e.values[0]
        val y = e.values[1]
        val dt = if (lastNs == 0L) 0.02f else ((e.timestamp - lastNs) / 1e9f).coerceIn(0.001f, 0.2f)
        lastNs = e.timestamp
        if (baseX.isNaN()) { baseX = x; baseY = y; fastX = x; fastY = y }
        val kFast = dt / (0.09f + dt)
        val kBase = dt / (2.6f + dt)
        fastX += (x - fastX) * kFast
        fastY += (y - fastY) * kFast
        baseX += (fastX - baseX) * kBase
        baseY += (fastY - baseY) * kBase
        tilt.value = Offset(
            ((fastX - baseX) / 2.4f).coerceIn(-1f, 1f),
            ((fastY - baseY) / 2.4f).coerceIn(-1f, 1f)
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

private val ZeroTilt = mutableStateOf(Offset.Zero)

/** Relative device tilt (-1..1 on both axes). Listens only while the screen is resumed. */
@Composable
fun rememberDeviceTilt(): State<Offset> {
    if (LocalReducedMotion.current) return ZeroTilt
    val context = LocalContext.current.applicationContext
    LifecycleResumeEffect(Unit) {
        TiltSensor.acquire(context)
        onPauseOrDispose { TiltSensor.release() }
    }
    return TiltSensor.tilt
}

// ------------------------------------------------------------------ holo foil

/**
 * Holographic foil sheen for collectible stickers: a rainbow band that slides with device tilt
 * (and drifts by itself), plus a few glints that flare as the light "catches" them.
 */
@Composable
fun HoloFoil(modifier: Modifier = Modifier, strength: Float = 1f) {
    val reduced = LocalReducedMotion.current
    val tilt by rememberDeviceTilt()
    val movement = if (reduced) null else {
        val t = rememberInfiniteTransition(label = "holo")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(6400, easing = LinearEasing), RepeatMode.Reverse), label = "d")
    }
    val rainbow = remember {
        listOf(
            Color.Transparent,
            Color(0xFFFF9EC4), Color(0xFFFFE27A), Color(0xFF9FF0C6), Color(0xFF9CD8FF), Color(0xFFC9A8FF),
            Color.Transparent
        )
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val phase = 0.15f + (movement?.value ?: 0.5f) * 0.7f + tilt.x * 0.45f - tilt.y * 0.25f
        val x0 = -w * 1.1f + phase * w * 2.2f
        drawRect(
            Brush.linearGradient(rainbow, start = Offset(x0, 0f), end = Offset(x0 + w * 0.95f, h)),
            alpha = 0.42f * strength
        )
        // Glints at fixed spots; each flares when the band passes over it.
        val spots = GlintSpots
        for (i in spots.indices) {
            val (gx, gy) = spots[i]
            val bandPos = (gx * w + gy * h * 0.95f - x0) / (w * 0.95f + h * 0.95f)
            val near = 1f - (abs(bandPos - 0.5f) * 3.2f).coerceIn(0f, 1f)
            if (near <= 0.02f) continue
            drawSparkle(Offset(gx * w, gy * h), (2.5f + 4f * near).dp.toPx(), Color.White.copy(alpha = 0.9f * near * strength))
        }
    }
}

private val GlintSpots = listOf(0.16f to 0.28f, 0.42f to 0.72f, 0.78f to 0.22f, 0.9f to 0.7f, 0.6f to 0.45f)

// Share one unit path across the glints on every frame.
private val sparkleShape by lazy {
    Path().apply {
        moveTo(0f, -1f)
        quadraticTo(0.22f, -0.22f, 1f, 0f)
        quadraticTo(0.22f, 0.22f, 0f, 1f)
        quadraticTo(-0.22f, 0.22f, -1f, 0f)
        quadraticTo(-0.22f, -0.22f, 0f, -1f)
        close()
    }
}

fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    if (radius <= 0f) return
    withTransform({
        translate(center.x, center.y)
        scale(radius, radius, Offset.Zero)
    }) { drawPath(sparkleShape, color) }
}

/** Five-point star path centred on [c] (used for milestone stars). */
fun starPath(c: Offset, outer: Float, inner: Float = outer * 0.48f): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = (-PI / 2 + i * PI / 5).toFloat()
        val x = c.x + cos(a) * r
        val y = c.y + sin(a) * r
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

// ------------------------------------------------------------------ flame

/**
 * Hand-drawn sticker flame. [heat] 0 = a sleepy ember with a smoke wisp, 1 = a roaring
 * three-layer flame throwing sparks. Flickers with layered sines so it never loops visibly.
 */
@Composable
fun KittieFlame(heat: Float, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val c = Kittie.colors
    val time by rememberFrameSeconds()
    val h by animateFloatAsState(heat.coerceIn(0f, 1f), spring(0.6f, 120f), label = "heat")
    Canvas(modifier.size(size)) {
        val t = time
        val w = this.size.width
        val hh = this.size.height
        val cx = w / 2f
        val baseY = hh * 0.92f
        val outline = 1.8.dp.toPx()
        if (h < 0.05f) {
            // Ember: glowing coal + rising smoke curl.
            val glow = 0.45f + 0.25f * sin(t * 2.3f)
            drawOval(c.inkFaint, Offset(cx - w * 0.22f, baseY - hh * 0.16f), Size(w * 0.44f, hh * 0.2f))
            drawOval(c.tangerine.copy(alpha = glow), Offset(cx - w * 0.13f, baseY - hh * 0.12f), Size(w * 0.26f, hh * 0.1f))
            drawOval(c.line, Offset(cx - w * 0.22f, baseY - hh * 0.16f), Size(w * 0.44f, hh * 0.2f), style = Stroke(outline))
            val smoke = Path()
            val p = (t * 0.35f) % 1f
            for (i in 0..12) {
                val k = i / 12f
                val x = cx + sin(k * 6f + t * 1.6f) * w * 0.08f * (0.4f + k)
                val y = baseY - hh * 0.2f - k * hh * 0.6f
                if (i == 0) smoke.moveTo(x, y) else smoke.lineTo(x, y)
            }
            drawPath(smoke, c.inkFaint.copy(alpha = 0.55f * (1f - p * 0.4f)), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            return@Canvas
        }
        val flick = sin(t * 9.1f) * 0.5f + sin(t * 13.7f + 1.3f) * 0.3f + sin(t * 5.3f + 2.1f) * 0.2f
        val sway = sin(t * 3.1f) * w * 0.06f + flick * w * 0.025f
        val height = hh * (0.6f + 0.34f * h) * (1f + 0.07f * flick)
        val width = w * (0.4f + 0.14f * h)
        drawPath(flamePath(cx, baseY, width, height, sway), c.tangerine)
        drawPath(flamePath(cx, baseY, width, height, sway), c.line, style = Stroke(outline, join = StrokeJoin.Round))
        drawPath(flamePath(cx, baseY - hh * 0.03f, width * 0.66f, height * 0.7f, sway * 1.25f + flick * w * 0.02f), c.butter)
        drawPath(flamePath(cx, baseY - hh * 0.05f, width * 0.32f, height * 0.4f, sway * 1.5f), Color(0xFFFFF7DD))
        if (h > 0.45f) {
            for (i in 0 until 3) {
                val life = ((t * 0.9f + i / 3f) % 1f)
                val sx = cx + sin(i * 2.4f + t * 2f) * w * 0.25f * life
                val sy = baseY - height * (0.6f + life * 0.7f)
                drawCircle(c.butter.copy(alpha = (1f - life) * h), (1.6f + (1f - life)).dp.toPx(), Offset(sx, sy))
            }
        }
    }
}

private fun flamePath(cx: Float, baseY: Float, width: Float, height: Float, sway: Float): Path {
    val r = width / 2f
    val tipX = cx + sway
    val tipY = baseY - height
    val bodyY = baseY - r
    return Path().apply {
        moveTo(tipX, tipY)
        // S-curve flanks: concave near the tip, swelling into the round base — reads as flame, not onion.
        cubicTo(tipX + r * 0.12f, tipY + height * 0.38f, cx - r * 1.25f, bodyY - r * 0.35f, cx - r, bodyY)
        arcTo(Rect(cx - r, bodyY - r, cx + r, bodyY + r), 180f, -180f, false)
        cubicTo(cx + r * 1.25f, bodyY - r * 0.35f, tipX - r * 0.12f, tipY + height * 0.38f, tipX, tipY)
        close()
    }
}

// ------------------------------------------------------------------ self-drawing tick

/**
 * A round check that inks itself: the disc floods with [fill], pops, then the tick is drawn
 * stroke-by-stroke like a pen. Unchecking simply un-draws it.
 */
@Composable
fun InkCheck(checked: Boolean, modifier: Modifier = Modifier, size: Dp = 24.dp, fill: Color = Kittie.colors.teal) {
    val c = Kittie.colors
    val reduced = LocalReducedMotion.current
    val draw by animateFloatAsState(
        if (checked) 1f else 0f,
        if (reduced) tween(0) else tween(if (checked) 520 else 200, easing = com.mert.paticat.ui.theme.Motion.Emphasized),
        label = "tick"
    )
    val pop = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (checked && !reduced) {
            pop.snapTo(0.7f)
            pop.animateTo(1f, spring(0.38f, 500f))
        }
    }
    val tick = remember { Path() }
    val seg = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(modifier.size(size).graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
        val r = this.size.minDimension / 2f
        val flood = (draw * 2.2f).coerceIn(0f, 1f)
        drawCircle(c.paperDeep, r)
        if (flood > 0f) drawCircle(fill, r * flood)
        drawCircle(c.line, r - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        val ink = ((draw - 0.3f) / 0.7f).coerceIn(0f, 1f)
        if (ink > 0f) {
            tick.reset()
            tick.moveTo(r * 0.52f, r * 1.02f)
            tick.lineTo(r * 0.86f, r * 1.36f)
            tick.lineTo(r * 1.5f, r * 0.66f)
            measure.setPath(tick, false)
            seg.reset()
            measure.getSegment(0f, measure.length * ink, seg, true)
            drawPath(seg, com.mert.paticat.ui.theme.contentOn(fill), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Animated strike-through that sweeps left → right when [struck] flips on. */
fun Modifier.inkStrike(progress: Float, color: Color): Modifier = drawWithContent {
    drawContent()
    if (progress > 0f) {
        val y = size.height * 0.54f
        drawLine(color, Offset(0f, y), Offset(size.width * progress, y), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

// ------------------------------------------------------------------ bouncy lettering

/**
 * Title whose letters drop in one by one like stickers slapped onto paper, then a gentle
 * wave rolls through them every few seconds.
 */
@Composable
fun BouncyTitle(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, startDelayMs: Long = 0L) {
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current
    val wave = if (reduced) 0f else {
        val t = rememberInfiniteTransition(label = "titleWave")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(4600, easing = LinearEasing)), label = "w").value
    }
    val n = text.length
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = text }) {
        text.forEachIndexed { i, ch ->
            key(i, ch) {
                val drop = remember { Animatable(if (reduced) 1f else 0f) }
                LaunchedEffect(Unit) {
                    if (reduced) return@LaunchedEffect
                    delay(startDelayMs + i * 55L)
                    drop.animateTo(1f, spring(0.4f, 260f))
                }
                val tiltSeed = remember { ((i * 37) % 11 - 5) * 3f }
                Text(
                    ch.toString(),
                    style = style,
                    color = color,
                    modifier = Modifier.graphicsLayer {
                        val d = drop.value
                        val pos = wave * (n + 10) - i
                        val bump = if (pos in 0f..3f) sin(pos / 3f * PI.toFloat()) else 0f
                        translationY = -(1f - d) * with(density) { 70.dp.toPx() } - bump * with(density) { 7.dp.toPx() }
                        rotationZ = (1f - d) * tiltSeed + bump * (if (i % 2 == 0) -4f else 4f)
                        alpha = d.coerceIn(0f, 1f)
                        val s = 0.6f + 0.4f * d.coerceAtMost(1.1f)
                        scaleX = s; scaleY = s
                    }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ reward burst

private class FlyingCoin(val angle: Float, val speed: Float, val spin: Float, val size: Float)

/**
 * Gold fountain at the exact spot a reward was claimed: coins pop out, flip and tumble down,
 * while a "+25" tag floats up — the wallet may be scrolled away, but the gain is never invisible.
 * [origin] is in px, relative to this overlay.
 */
@Composable
fun RewardBurst(trigger: Any?, origin: Offset, label: String, modifier: Modifier = Modifier) {
    if (trigger == null || LocalReducedMotion.current) return
    val c = Kittie.colors
    val t = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) { t.animateTo(1f, tween(1600, easing = LinearEasing)) }
    val coins = remember(trigger) {
        val rnd = kotlin.random.Random(trigger.hashCode())
        List(14) {
            FlyingCoin(
                angle = (-PI * (0.15 + 0.7 * rnd.nextDouble())).toFloat(),
                speed = 0.55f + rnd.nextFloat() * 0.6f,
                spin = 6f + rnd.nextFloat() * 10f,
                size = 9f + rnd.nextFloat() * 5f
            )
        }
    }
    val p = t.value
    if (p >= 1f) return
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = androidx.compose.material3.MaterialTheme.typography.titleMedium
    Canvas(modifier) {
        val reach = 150.dp.toPx()
        coins.forEach { coin ->
            val k = p
            val x = origin.x + cos(coin.angle) * reach * coin.speed * k
            val y = origin.y + sin(coin.angle) * reach * coin.speed * k + k * k * 260.dp.toPx()
            val a = 1f - ((p - 0.6f) / 0.4f).coerceIn(0f, 1f)
            val r = coin.size.dp.toPx() / 2f
            val flip = abs(cos(k * coin.spin)).coerceAtLeast(0.15f)
            val sz = Size(r * 2f * flip, r * 2f)
            val tl = Offset(x - sz.width / 2f, y - r)
            drawOval(c.shadow.copy(alpha = a * 0.6f), tl + Offset(0f, 1.5.dp.toPx()), sz)
            drawOval(c.butter.copy(alpha = a), tl, sz)
            drawOval(c.line.copy(alpha = a), tl, sz, style = Stroke(1.4.dp.toPx()))
            if (flip > 0.5f) drawOval(Color(0xFFE5B53C).copy(alpha = a), tl + Offset(sz.width * 0.25f, r * 0.5f), Size(sz.width * 0.5f, r), style = Stroke(1.2.dp.toPx()))
        }
        // floating label
        val layout = measurer.measure(label, style.copy(color = c.onAccent))
        val padH = 10.dp.toPx(); val padV = 3.dp.toPx()
        val bw = layout.size.width + padH * 2
        val bh = layout.size.height + padV * 2
        val rise = (p / 0.3f).coerceAtMost(1f)
        val pop = if (p < 0.1f) 0.5f + p / 0.1f * 0.7f else 1.2f - 0.2f * ((p - 0.1f) / 0.15f).coerceAtMost(1f)
        val alpha = 1f - ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
        val cx = origin.x
        val cy = origin.y - rise * 64.dp.toPx() - p * 16.dp.toPx()
        val w2 = bw * pop; val h2 = bh * pop
        val tl = Offset(cx - w2 / 2f, cy - h2 / 2f)
        drawRoundRect(c.shadow.copy(alpha = alpha), tl + Offset(0f, 3.dp.toPx()), Size(w2, h2), androidx.compose.ui.geometry.CornerRadius(h2 / 2))
        drawRoundRect(c.butter.copy(alpha = alpha), tl, Size(w2, h2), androidx.compose.ui.geometry.CornerRadius(h2 / 2))
        drawRoundRect(c.line.copy(alpha = alpha), tl, Size(w2, h2), androidx.compose.ui.geometry.CornerRadius(h2 / 2), style = Stroke(2.dp.toPx()))
        val sx = pop
        withTransform({ scale(sx, sx, Offset(cx, cy)) }) {
            drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f), alpha = alpha)
        }
    }
}

// ------------------------------------------------------------------ nudge

/**
 * "Psst, tap me": rests most of the time, then gives a quick wiggle + hop. Used on reward
 * buttons that are ready to claim so the next action is obvious without any text.
 */
fun Modifier.nudge(enabled: Boolean = true, periodMs: Int = 2800): Modifier = composed {
    if (!enabled || LocalReducedMotion.current) return@composed this
    val t = rememberInfiniteTransition(label = "nudge")
    val k by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = "k")
    graphicsLayer {
        val w = ((k - 0.78f) / 0.22f).coerceIn(0f, 1f) // last 22% of the cycle
        val env = sin(w * PI.toFloat())
        rotationZ = sin(w * PI.toFloat() * 6f) * 3.5f * env
        translationY = -env * 3.dp.toPx()
        val s = 1f + 0.04f * env
        scaleX = s; scaleY = s
    }
}

// ------------------------------------------------------------------ small helpers

/** Linear 0..1 position of [v] within [a]..[b]. */
internal fun unlerp(a: Float, b: Float, v: Float): Float = ((v - a) / max(1e-4f, b - a)).coerceIn(0f, 1f)

/** Tints between two colours by [t] (helper so callers don't import lerp). */
internal fun mix(a: Color, b: Color, t: Float): Color = lerp(a, b, t.coerceIn(0f, 1f))
