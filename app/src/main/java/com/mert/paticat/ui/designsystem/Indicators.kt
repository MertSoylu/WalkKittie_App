package com.mert.paticat.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.LocalReducedMotion
import com.mert.paticat.ui.theme.Motion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun rememberNumberFormat(): NumberFormat {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormat.getIntegerInstance(locale) }
}

private val Tabular = TextStyle(fontFeatureSettings = "tnum")

/**
 * Odometer: every glyph rolls independently, merged for TalkBack into one readable value.
 */
@Composable
fun RollingNumber(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    suffix: String = "",
    prefix: String = "",
) {
    val fmt = rememberNumberFormat()
    val text = prefix + fmt.format(value) + suffix
    var previous by remember { mutableIntStateOf(value) }
    val goingUp = value >= previous
    LaunchedEffect(value) { previous = value }
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = text }) {
        text.forEachIndexed { i, ch ->
            androidx.compose.runtime.key(text.length - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val dir = if (goingUp) 1 else -1
                        (slideInVertically(Motion.slide) { it * dir } + fadeIn(Motion.fade(180)))
                            .togetherWith(slideOutVertically(Motion.slide) { -it * dir } + fadeOut(Motion.fade(140)))
                            .using(SizeTransform(clip = true))
                    },
                    label = "digit"
                ) { c -> Text(c.toString(), style = style.merge(Tabular), color = color) }
            }
        }
    }
}

@Composable
fun CountUpText(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    durationMs: Int = 1200,
) {
    val fmt = rememberNumberFormat()
    val reducedMotion = LocalReducedMotion.current
    val anim = remember { Animatable(if (reducedMotion) value.toFloat() else 0f) }
    LaunchedEffect(value, reducedMotion) {
        if (reducedMotion) {
            anim.snapTo(value.toFloat())
        } else {
            anim.animateTo(value.toFloat(), tween(if (anim.value == 0f) durationMs else 600, easing = Motion.EmphasizedDecelerate))
        }
    }
    Text(fmt.format(anim.value.toInt()), style = style.merge(Tabular), color = color, modifier = modifier)
}

@Composable
fun KittieMeter(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
    warn: Boolean = false,
) {
    val c = Kittie.colors
    val reducedMotion = LocalReducedMotion.current
    val target = progress.coerceIn(0f, 1f)
    val anim = remember { Animatable(if (reducedMotion) target else 0f) }
    // "Slosh": the liquid edge swings when the level changes, then settles (spring overshoots
    // through zero, so the wave genuinely rocks back and forth).
    val slosh = remember { Animatable(0f) }
    var settledOnce by remember { mutableStateOf(false) }
    LaunchedEffect(target, reducedMotion) {
        if (reducedMotion) { anim.snapTo(target); return@LaunchedEffect }
        if (settledOnce) launch { slosh.snapTo(1f); slosh.animateTo(0f, spring(0.22f, 90f)) }
        anim.animateTo(target, Motion.pop())
        settledOnce = true
    }
    val throb = if (warn && !reducedMotion) {
        val t = rememberInfiniteTransition(label = "warn")
        t.animateFloat(1f, 0.55f, infiniteRepeatable(tween(700, easing = Motion.Emphasized), RepeatMode.Reverse), label = "w")
    } else null
    val time by rememberFrameSeconds()
    val shape = RoundedCornerShape(height / 2)
    val edgePath = remember { Path() }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }
            .clip(shape)
            .background(c.paperDeep)
            .border(2.dp, c.line, shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = 2.dp.toPx()
            val w = (size.width - inset * 2) * anim.value.coerceIn(0f, 1.05f)
            if (w <= 0f) return@Canvas
            val h = size.height - inset * 2
            val edge = inset + w.coerceAtLeast(h * 0.6f)
            val full = anim.value >= 0.995f
            val t = time
            // Liquid body with a living, wobbling right edge.
            val amp = if (full) 0f else (1.1.dp.toPx() + 5.dp.toPx() * slosh.value)
            edgePath.reset()
            edgePath.moveTo(0f, 0f)
            val steps = 10
            for (i in 0..steps) {
                val y = size.height * i / steps
                val x = edge + amp * sin(y / size.height * 5.2f + t * 5.5f) + slosh.value * 3.dp.toPx() * (y / size.height - 0.5f)
                edgePath.lineTo(x, y)
            }
            edgePath.lineTo(0f, size.height)
            edgePath.close()
            val opacity = throb?.value ?: 1f
            drawPath(edgePath, color.copy(alpha = opacity))
            // Glossy highlight.
            drawRoundRect(
                Color.White.copy(alpha = 0.35f * opacity),
                Offset(inset + h * 0.35f, inset + h * 0.18f),
                Size((edge - inset - h * 0.9f).coerceAtLeast(0f), h * 0.22f),
                CornerRadius(h * 0.11f)
            )
            // A few bubbles fizzing up through the liquid.
            if (edge > h * 2.4f) {
                for (i in 0 until 4) {
                    val life = ((t * (0.55f + i * 0.13f) + i * 0.27f) % 1f)
                    val bx = inset + h * 0.7f + (edge - h * 1.6f) * ((i * 0.37f + 0.15f) % 1f) + sin(life * 6f + i) * h * 0.12f
                    val by = size.height - inset - life * h
                    drawCircle(Color.White.copy(alpha = 0.42f * (1f - life) * opacity), h * (0.07f + 0.03f * (i % 2)), Offset(bx, by))
                }
            }
        }
    }
}

@Composable
fun CoinIcon(modifier: Modifier = Modifier, size: Dp = 20.dp, spin: Float = 0f) {
    val c = Kittie.colors
    Canvas(
        modifier
            .size(size)
            .graphicsLayer {
                rotationY = spin
                cameraDistance = 10f * density
            }
    ) {
        val r = this.size.minDimension / 2
        drawCircle(Brush.linearGradient(listOf(Color(0xFFFFF4A3), c.butter, Color(0xFFDE8830))), r)
        drawPaw(center, r * 0.7f, Color(0xFFAB611E))
        drawCircle(c.line, r - 1.dp.toPx(), style = Stroke(1.8.dp.toPx()))
        drawCircle(Color(0xFFE5B53C), r * 0.55f, style = Stroke(1.6.dp.toPx()))
        drawArc(
            Color.White.copy(alpha = 0.7f), 200f, 60f, false,
            topLeft = Offset(r * 0.35f, r * 0.35f), size = Size(r * 1.3f, r * 1.3f),
            style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/** A "+25" / "−40" tag that drops out of a pill, bounces, then melts away. */
private class DeltaTag(val id: Long, val amount: Int) {
    val t = Animatable(0f)
}

/**
 * Wallet pill. Every change is *explained*: gains flip the coin and drop a butter "+N" tag,
 * spending drops a blush "−N" tag — so the player always sees where gold came from or went.
 * Changes in the first moment after composition (initial data load) are absorbed silently.
 */
@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val reducedMotion = LocalReducedMotion.current
    val bounce = remember { Animatable(1f) }
    val spin = remember { Animatable(0f) }
    var last by remember { mutableIntStateOf(coins) }
    var armed by remember { mutableStateOf(false) }
    val tags = remember { mutableStateListOf<DeltaTag>() }
    val measurer = rememberTextMeasurer()
    val tagStyle = MaterialTheme.typography.titleSmall
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { delay(1200); armed = true }
    LaunchedEffect(coins) {
        val delta = coins - last
        last = coins
        if (!armed || delta == 0 || reducedMotion) return@LaunchedEffect
        val tag = DeltaTag(System.nanoTime(), delta)
        tags += tag
        // Own scope: a rapid second change must not cancel (and strand) this tag.
        scope.launch {
            tag.t.animateTo(1f, tween(1500, easing = LinearEasing))
            tags.remove(tag)
        }
        scope.launch {
            if (delta > 0) {
                launch { spin.snapTo(0f); spin.animateTo(360f, tween(620, easing = Motion.EmphasizedDecelerate)) }
                bounce.snapTo(1.22f)
            } else {
                bounce.snapTo(0.9f)
            }
            bounce.animateTo(1f, Motion.jelly())
        }
    }
    Row(
        modifier
            .drawWithContent {
                drawContent()
                tags.forEach { tag ->
                    val p = tag.t.value
                    val gain = tag.amount > 0
                    val label = (if (gain) "+" else "−") + kotlin.math.abs(tag.amount)
                    val layout = measurer.measure(label, tagStyle.copy(color = LightInk))
                    val padH = 8.dp.toPx(); val padV = 2.dp.toPx()
                    val bw = layout.size.width + padH * 2
                    val bh = layout.size.height + padV * 2
                    // drop with a little overshoot, hold, fade
                    val drop = if (p < 0.25f) easeOutBack(p / 0.25f) else 1f
                    val alpha = 1f - ((p - 0.7f) / 0.3f).coerceIn(0f, 1f)
                    val x = (size.width - bw) / 2f
                    val y = size.height + 2.dp.toPx() + drop * 10.dp.toPx() + p * 6.dp.toPx()
                    val fill = if (gain) c.butter else c.blush
                    drawRoundRect(c.shadow.copy(alpha = alpha), Offset(x, y + 2.5.dp.toPx()), Size(bw, bh), CornerRadius(bh / 2))
                    drawRoundRect(fill.copy(alpha = alpha), Offset(x, y), Size(bw, bh), CornerRadius(bh / 2))
                    drawRoundRect(c.line.copy(alpha = alpha), Offset(x, y), Size(bw, bh), CornerRadius(bh / 2), style = Stroke(1.5.dp.toPx()))
                    drawText(layout, topLeft = Offset(x + padH, y + padV), alpha = alpha)
                }
            }
            .semantics(mergeDescendants = true) { contentDescription = coins.toString() }
            .graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }
            .clip(CircleShape)
            .enamel(c.card, 24.dp)
            .border(2.dp, c.line, CircleShape)
            .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoinIcon(size = 22.dp, spin = spin.value)
        Spacer(Modifier.width(6.dp))
        RollingNumber(coins, MaterialTheme.typography.titleMedium, c.ink)
    }
}

private val LightInk = Color(0xFF1E4148)

private fun easeOutBack(x: Float): Float {
    val c1 = 1.9f
    val c3 = c1 + 1f
    val k = x - 1f
    return 1f + c3 * k * k * k + c1 * k * k
}

private fun bubbleShape(tailFraction: Float, tailUp: Boolean, tail: Float, r: Float) = GenericShape { size, _ ->
    val body = RoundRect(0f, if (tailUp) tail else 0f, size.width, if (tailUp) size.height else size.height - tail, CornerRadius(r))
    addRoundRect(body)
    val tx = size.width * tailFraction
    if (tailUp) {
        moveTo(tx - tail, tail + 1f); lineTo(tx - tail * 0.2f, 0f); lineTo(tx + tail * 0.6f, tail + 1f); close()
    } else {
        val y = size.height - tail - 1f
        moveTo(tx - tail * 0.6f, y); lineTo(tx - tail * 0.2f, size.height); lineTo(tx + tail, y); close()
    }
}

@Composable
fun SpeechBubble(
    text: String,
    modifier: Modifier = Modifier,
    tailFraction: Float = 0.18f,
    tailUp: Boolean = false,
    color: Color = Kittie.colors.card,
    textAlign: TextAlign = TextAlign.Start,
) {
    val c = Kittie.colors
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val tailPad = 12.dp
    val shape = remember(tailFraction, tailUp, density) {
        with(density) { bubbleShape(tailFraction, tailUp, tailPad.toPx(), 20.dp.toPx()) }
    }
    val pop = remember { Animatable(1f) }
    var shown by remember { mutableIntStateOf(text.length) }
    LaunchedEffect(text, reducedMotion) {
        if (reducedMotion) {
            shown = text.length
            pop.snapTo(1f)
            return@LaunchedEffect
        }
        shown = 0
        pop.snapTo(0.92f)
        coroutineScope {
            launch { pop.animateTo(1f, Motion.jelly()) }
            while (shown < text.length) {
                delay(if (text[shown] in ".,!?…") 70L else 18L)
                shown++
            }
        }
    }
    val annotated = buildAnnotatedString {
        append(text.take(shown))
        withStyle(SpanStyle(color = Color.Transparent)) { append(text.drop(shown)) }
    }
    Box(
        modifier
            .graphicsLayer {
                scaleX = pop.value; scaleY = pop.value
                transformOrigin = TransformOrigin(tailFraction, if (tailUp) 0f else 1f)
            }
            .clip(shape)
            .background(color)
            .border(2.dp, c.line, shape)
            .padding(
                start = 14.dp, end = 14.dp,
                top = if (tailUp) tailPad + 9.dp else 10.dp,
                bottom = if (tailUp) 10.dp else tailPad + 9.dp
            )
    ) {
        Text(annotated, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = c.ink, textAlign = textAlign)
    }
}

/** Segmented toggle with haptic tick, Tab semantics, and >= 48dp accessible height. */
@Composable
fun KittieSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
) {
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(height / 2)
    val pos by animateFloatAsState(selected.toFloat(), Motion.jelly(), label = "seg")
    BoxWithConstraints(
        modifier
            .height(height)
            .clip(shape)
            .background(c.paperDeep)
            .border(2.dp, c.line, shape)
            .padding(4.dp)
    ) {
        val segW = maxWidth / options.size
        Box(
            Modifier
                .offset { androidx.compose.ui.unit.IntOffset((segW * pos).roundToPx(), 0) }
                .width(segW)
                .fillMaxHeight()
                .graphicsLayer {
                    val stretch = 0.28f * sin(PI * (pos % 1f)).toFloat()
                    scaleX = 1f + stretch
                    scaleY = 1f - stretch * 0.25f
                }
                .clip(RoundedCornerShape((height - 8.dp) / 2))
                .enamel(c.tangerine, (height - 8.dp) / 2)
                .border(2.dp, c.line, RoundedCornerShape((height - 8.dp) / 2))
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val interaction = remember { MutableInteractionSource() }
                val isSel = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { this.selected = isSel }
                        .squishable(interaction, 0.92f)
                        .clickable(interaction, null, role = Role.Tab) {
                            if (!isSel) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(i)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSel) c.onAccent else c.inkSoft,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Sticker switch with accessible Role.Switch toggleable semantics, 48dp touch height, and haptic feedback. */
@Composable
fun KittieSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val pos by animateFloatAsState(if (checked) 1f else 0f, Motion.jelly(), label = "sw")
    val travel = 20.dp
    val knobX by animateDpAsState(if (checked) travel else 0.dp, Motion.jelly(), label = "knob")
    val squash = 1f + 0.35f * sin(PI * pos.coerceIn(0f, 1f)).toFloat()
    val track = lerp(c.paperDeep, c.teal, pos.coerceIn(0f, 1f))
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onValueChange = { next ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(width = 56.dp, height = 34.dp)
                .squishable(interaction, 0.94f)
                .clip(CircleShape)
                .enamel(track, 17.dp)
                .border(2.dp, c.line, CircleShape)
                .padding(5.dp)
        ) {
            Box(
                Modifier
                    .offset(x = knobX)
                    .size(24.dp)
                    .graphicsLayer { scaleX = squash; scaleY = 1f / squash }
                    .clip(CircleShape)
                    .enamel(c.card, 12.dp)
                    .border(2.dp, c.line, CircleShape)
                    .drawBehind {
                        val ink = lerp(c.inkFaint, c.teal, pos.coerceIn(0f, 1f))
                        drawPaw(center, size.width * 0.52f, ink)
                    }
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Kittie.colors.ink, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/**
 * Storybook paper: cached static dot grain (zero nested-loop allocation per frame!)
 * plus two slow-drifting colour clouds (static under Reduced Motion).
 */
@Composable
fun PaperBackground(modifier: Modifier = Modifier, parallax: () -> Float = { 0f }) {
    val c = Kittie.colors
    val reducedMotion = LocalReducedMotion.current
    val movement = if (reducedMotion) null else {
        val t = rememberInfiniteTransition(label = "paper")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    }
    val dotPx = with(LocalDensity.current) { 22.dp.toPx() }
    val dotColor = c.ink.copy(alpha = if (c.isDark) 0.05f else 0.045f)

    Box(modifier.fillMaxSize()) {
        // Drifting colour clouds layer
        Canvas(Modifier.fillMaxSize()) {
            drawRect(c.paper)
            val w = size.width; val h = size.height
            val drift = movement?.value ?: 0.5f
            val p = if (reducedMotion) 0f else parallax() * w * 0.12f
            val c1 = Offset(w * (0.95f - 0.1f * drift) - p, h * (0.08f + 0.05f * drift))
            drawCircle(
                Brush.radialGradient(listOf(c.tangerine.copy(alpha = if (c.isDark) 0.10f else 0.16f), Color.Transparent), center = c1, radius = w * 0.75f),
                radius = w * 0.75f, center = c1
            )
            val c2 = Offset(w * (0.05f + 0.12f * drift) - p * 1.6f, h * (0.82f - 0.06f * drift))
            drawCircle(
                Brush.radialGradient(listOf(c.teal.copy(alpha = if (c.isDark) 0.12f else 0.14f), Color.Transparent), center = c2, radius = w * 0.85f),
                radius = w * 0.85f, center = c2
            )
        }
        // Static dot grain layer cached per viewport size — never recomputed on drift frames!
        Box(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val falloff = Brush.linearGradient(listOf(
                        Color.White.copy(alpha = if (c.isDark) 0.035f else 0.42f),
                        Color.Transparent, c.paperDeep.copy(alpha = 0.52f)
                    ))
                    val canvasW = size.width
                    val canvasH = size.height
                    val points = buildList {
                        var y = dotPx / 2f
                        var row = 0
                        while (y < canvasH) {
                            var x = if (row % 2 == 0) dotPx / 2f else dotPx
                            while (x < canvasW) {
                                add(Offset(x, y))
                                x += dotPx
                            }
                            y += dotPx
                            row++
                        }
                    }
                    val radius = 1.3.dp.toPx()
                    onDrawBehind {
                        drawRect(falloff)
                        drawPoints(points, androidx.compose.ui.graphics.PointMode.Points, dotColor,
                            strokeWidth = radius * 2, cap = StrokeCap.Round)
                    }
                }
        )
    }
}
