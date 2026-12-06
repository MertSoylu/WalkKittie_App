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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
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
 * Odometer: every glyph rolls independently — up when the value grows, down when it shrinks.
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
    Row(modifier) {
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

/** Counts up from zero on first appearance with a decelerating ease, then tracks the value. */
@Composable
fun CountUpText(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    durationMs: Int = 1200,
) {
    val fmt = rememberNumberFormat()
    val anim = remember { Animatable(0f) }
    LaunchedEffect(value) {
        anim.animateTo(value.toFloat(), tween(if (anim.value == 0f) durationMs else 600, easing = Motion.EmphasizedDecelerate))
    }
    Text(fmt.format(anim.value.toInt()), style = style.merge(Tabular), color = color, modifier = modifier)
}

/**
 * Chunky progress meter. The fill springs to its value, carries a glossy highlight,
 * and gently throbs when [warn] is set.
 */
@Composable
fun KittieMeter(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
    warn: Boolean = false,
) {
    val c = Kittie.colors
    val target = progress.coerceIn(0f, 1f)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) { anim.animateTo(target, Motion.pop()) }
    val throb = if (warn) {
        val t = rememberInfiniteTransition(label = "warn")
        t.animateFloat(1f, 0.55f, infiniteRepeatable(tween(700, easing = Motion.Emphasized), RepeatMode.Reverse), label = "w").value
    } else 1f
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(c.paperDeep)
            .border(2.dp, c.line, shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = 2.dp.toPx()
            val w = (size.width - inset * 2) * anim.value.coerceIn(0f, 1.05f)
            if (w <= 0f) return@Canvas
            val h = size.height - inset * 2
            val r = CornerRadius(h / 2)
            drawRoundRect(color.copy(alpha = throb), Offset(inset, inset), Size(w.coerceAtLeast(h), h), r)
            // gloss
            drawRoundRect(
                Color.White.copy(alpha = 0.35f * throb),
                Offset(inset + h * 0.35f, inset + h * 0.18f),
                Size((w - h * 0.7f).coerceAtLeast(0f), h * 0.22f),
                CornerRadius(h * 0.11f)
            )
        }
    }
}

/** Hand-drawn gold coin. */
@Composable
fun CoinIcon(modifier: Modifier = Modifier, size: Dp = 20.dp) {
    val c = Kittie.colors
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(c.butter, r)
        drawCircle(c.line, r - 1.dp.toPx(), style = Stroke(1.8.dp.toPx()))
        drawCircle(Color(0xFFE5B53C), r * 0.55f, style = Stroke(1.6.dp.toPx()))
        drawArc(
            Color.White.copy(alpha = 0.7f), 200f, 60f, false,
            topLeft = Offset(r * 0.35f, r * 0.35f), size = Size(r * 1.3f, r * 1.3f),
            style = Stroke(1.6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
    }
}

/** Gold counter. Jumps with a jelly bounce whenever the balance grows. */
@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val bounce = remember { Animatable(1f) }
    var last by remember { mutableIntStateOf(coins) }
    LaunchedEffect(coins) {
        if (coins > last) {
            bounce.snapTo(1.22f)
            bounce.animateTo(1f, Motion.jelly())
        }
        last = coins
    }
    Row(
        modifier
            .graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }
            .clip(CircleShape)
            .background(c.card)
            .border(2.dp, c.line, CircleShape)
            .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoinIcon(size = 22.dp)
        Spacer(Modifier.width(6.dp))
        RollingNumber(coins, MaterialTheme.typography.titleMedium, c.ink)
    }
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

/**
 * Cat speech bubble. New text pops the bubble and types itself out letter by letter;
 * hidden letters keep their space so the bubble never jumps in size.
 */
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
    val density = LocalDensity.current
    val tailPad = 12.dp
    val shape = remember(tailFraction, tailUp, density) {
        with(density) { bubbleShape(tailFraction, tailUp, tailPad.toPx(), 20.dp.toPx()) }
    }
    val pop = remember { Animatable(1f) }
    var shown by remember { mutableIntStateOf(text.length) }
    LaunchedEffect(text) {
        shown = 0
        pop.snapTo(0.92f)
        kotlinx.coroutines.coroutineScope {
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
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(tailFraction, if (tailUp) 0f else 1f)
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

/**
 * Segmented toggle with a jelly indicator that stretches while it travels.
 */
@Composable
fun KittieSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
) {
    val c = Kittie.colors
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
        val frac = pos - pos.toInt()
        val stretch = 1f + 0.28f * sin(PI * frac).toFloat()
        Box(
            Modifier
                .offset(x = segW * pos)
                .width(segW)
                .fillMaxHeight()
                .graphicsLayer { scaleX = stretch; scaleY = 1f - (stretch - 1f) * 0.25f }
                .clip(RoundedCornerShape((height - 8.dp) / 2))
                .background(c.tangerine)
                .border(2.dp, c.line, RoundedCornerShape((height - 8.dp) / 2))
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .squishable(interaction, 0.92f)
                        .clickable(interaction, null) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (i == selected) c.onAccent else c.inkSoft
                    )
                }
            }
        }
    }
}

/** Sticker switch: the knob squashes as it slides, then settles with a jelly wobble. */
@Composable
fun KittieSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val pos by animateFloatAsState(if (checked) 1f else 0f, Motion.jelly(), label = "sw")
    val travel = 20.dp
    val knobX by animateDpAsState(if (checked) travel else 0.dp, Motion.jelly(), label = "knob")
    val squash = 1f + 0.35f * sin(PI * pos.coerceIn(0f, 1f)).toFloat()
    val track = androidx.compose.ui.graphics.lerp(c.paperDeep, c.teal, pos.coerceIn(0f, 1f))
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(width = 56.dp, height = 34.dp)
            .squishable(interaction, 0.94f)
            .clip(CircleShape)
            .background(track)
            .border(2.dp, c.line, CircleShape)
            .clickable(interaction, null) { onCheckedChange(!checked) }
            .padding(5.dp)
    ) {
        Box(
            Modifier
                .offset(x = knobX)
                .size(24.dp)
                .graphicsLayer { scaleX = squash; scaleY = 1f / squash }
                .clip(CircleShape)
                .background(c.card)
                .border(2.dp, c.line, CircleShape)
        )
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
 * Storybook paper: faint dot grain plus two slow-drifting colour clouds.
 * [parallax] (≈ pager offset) nudges the clouds for a sense of depth.
 */
@Composable
fun PaperBackground(modifier: Modifier = Modifier, parallax: Float = 0f) {
    val c = Kittie.colors
    val t = rememberInfiniteTransition(label = "paper")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    val dot = with(LocalDensity.current) { 22.dp.toPx() }
    Canvas(modifier.fillMaxSize()) {
        drawRect(c.paper)
        val w = size.width; val h = size.height
        val p = parallax * w * 0.12f
        drawCircle(
            Brush.radialGradient(listOf(c.tangerine.copy(alpha = if (c.isDark) 0.10f else 0.16f), Color.Transparent),
                center = Offset(w * (0.95f - 0.1f * drift) - p, h * (0.08f + 0.05f * drift)), radius = w * 0.75f),
            radius = w * 0.75f, center = Offset(w * (0.95f - 0.1f * drift) - p, h * (0.08f + 0.05f * drift))
        )
        drawCircle(
            Brush.radialGradient(listOf(c.teal.copy(alpha = if (c.isDark) 0.12f else 0.14f), Color.Transparent),
                center = Offset(w * (0.05f + 0.12f * drift) - p * 1.6f, h * (0.82f - 0.06f * drift)), radius = w * 0.85f),
            radius = w * 0.85f, center = Offset(w * (0.05f + 0.12f * drift) - p * 1.6f, h * (0.82f - 0.06f * drift))
        )
        val dotColor = c.ink.copy(alpha = if (c.isDark) 0.05f else 0.045f)
        var y = dot / 2
        var row = 0
        while (y < h) {
            var x = if (row % 2 == 0) dot / 2 else dot
            while (x < w) { drawCircle(dotColor, 1.3.dp.toPx(), Offset(x, y)); x += dot }
            y += dot; row++
        }
    }
}
