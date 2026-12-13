package com.mert.paticat.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.LocalReducedMotion
import com.mert.paticat.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The core surface of the app: a die-cut sticker with an ink outline and a hard,
 * offset shadow. When pressed the sticker sinks into its shadow and squishes a hair,
 * then springs back — the tactile signature of the whole UI.
 */
@Composable
fun StickerSurface(
    modifier: Modifier = Modifier,
    color: Color = Kittie.colors.card,
    corner: Dp = 26.dp,
    elevation: Dp = 5.dp,
    outline: Dp = 2.dp,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = Kittie.colors
    val shape = RoundedCornerShape(corner)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed && onClick != null && enabled) 1f else 0f,
        animationSpec = Motion.press(),
        label = "stickerPress"
    )
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val elevPx = with(density) { elevation.toPx() }
    val cornerPx = with(density) { corner.toPx() }
    val tiltRefPx = with(density) { 64.dp.toPx() }
    val reducedMotion = LocalReducedMotion.current
    // Where the finger landed: the sticker dips toward that corner like soft card stock.
    var pressPoint by remember { mutableStateOf(Offset.Unspecified) }
    if (onClick != null && !reducedMotion) {
        LaunchedEffect(interaction) {
            interaction.interactions.collect { if (it is PressInteraction.Press) pressPoint = it.pressPosition }
        }
    }

    Box(
        modifier = modifier
            .drawBehind {
                if (elevPx > 0f) {
                    drawRoundRect(
                        color = colors.shadow.copy(alpha = 0.13f),
                        topLeft = Offset(-elevPx * 0.22f, elevPx * 1.2f),
                        size = Size(size.width + elevPx * 0.44f, size.height - elevPx * 0.78f),
                        cornerRadius = CornerRadius(cornerPx + elevPx * 0.22f)
                    )
                    drawRoundRect(
                        color = colors.shadow,
                        topLeft = Offset(0f, elevPx),
                        size = Size(size.width, size.height - elevPx),
                        cornerRadius = CornerRadius(cornerPx)
                    )
                }
            }
            .padding(bottom = elevation),
        propagateMinConstraints = true
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationY = elevPx * press
                    val s = 1f - 0.012f * press
                    scaleX = s; scaleY = s
                    if (!reducedMotion && press > 0.001f && pressPoint.isSpecified && size.minDimension > 0f) {
                        val nx = (pressPoint.x / size.width * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = (pressPoint.y / size.height * 2f - 1f).coerceIn(-1f, 1f)
                        val maxDeg = (8f * tiltRefPx / maxOf(size.width, size.height)).coerceIn(1.4f, 7f)
                        rotationY = nx * maxDeg * press
                        rotationX = -ny * maxDeg * press
                        cameraDistance = 14f * density.density
                    }
                }
                .clip(shape)
                .enamel(color, corner, outline)
                .drawBehind {
                    if (!reducedMotion && press > 0f && pressPoint.isSpecified) {
                        drawCircle(Color.White.copy(alpha = 0.13f * press), size.minDimension * 0.88f, pressPoint)
                    }
                }
                .border(outline, colors.line, shape)
                .then(
                    if (onClick != null) Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = enabled,
                        role = Role.Button
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    } else Modifier
                )
                .padding(contentPadding),
            contentAlignment = contentAlignment,
            content = content
        )
    }
}

// A narrow, directional rim keeps the broad central area flat enough for text.
internal fun Modifier.enamel(fill: Color, radius: Dp, outline: Dp = 2.dp) = drawWithCache {
    val dark = fill.luminance() < 0.22f
    val shine = Color.White.copy(alpha = if (dark) 0.085f else 0.28f)
    val shade = Color(0xFF10232A).copy(alpha = if (dark) 0.18f else 0.075f)
    val wash = Brush.verticalGradient(0f to shine, 0.36f to Color.Transparent,
        0.78f to Color.Transparent, 1f to shade)
    val line = 1.6.dp.toPx()
    val pad = outline.toPx() + line / 2
    val corner = CornerRadius((radius.toPx() - pad).coerceAtLeast(0f))
    val rim = Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) 0.17f else 0.68f),
        Color.Transparent, shade), end = Offset(size.width * 0.22f, size.height))
    val stroke = Stroke(line)
    onDrawBehind {
        drawRect(fill)
        drawRect(wash)
        if (size.minDimension > 2 * pad) {
            drawRoundRect(rim, Offset(pad, pad), Size(size.width - 2 * pad, size.height - 2 * pad),
                corner, style = stroke)
        }
    }
}

enum class ButtonSize(val height: Dp, val corner: Dp, val elevation: Dp, val hPad: Dp) {
    Large(60.dp, 20.dp, 5.dp, 24.dp),
    Medium(48.dp, 16.dp, 4.dp, 18.dp),
    Small(44.dp, 14.dp, 4.dp, 14.dp),
}

@Composable
fun KittieButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Kittie.colors.tangerine,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    size: ButtonSize = ButtonSize.Large,
) {
    val c = Kittie.colors
    val fill = if (enabled) color else c.paperDeep
    val fg = if (enabled) com.mert.paticat.ui.theme.contentOn(color) else c.inkFaint
    StickerSurface(
        modifier = modifier.defaultMinSize(minHeight = size.height + size.elevation),
        color = fill,
        corner = size.corner,
        elevation = if (enabled) size.elevation else 2.dp,
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = size.hPad),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.defaultMinSize(minHeight = size.height),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(if (size == ButtonSize.Small) 18.dp else 22.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = if (size == ButtonSize.Small) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
                color = fg, textAlign = TextAlign.Center
            )
            if (trailingIcon != null) {
                Spacer(Modifier.width(8.dp))
                Icon(trailingIcon, null, tint = fg, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun KittieIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Kittie.colors.card,
    tint: Color = Kittie.colors.ink,
    size: Dp = 48.dp,
) {
    StickerSurface(
        modifier = modifier,
        color = color,
        corner = size / 2,
        elevation = 3.dp,
        onClick = onClick,
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.48f))
        }
    }
}

/**
 * Staggered "drop-in" entrance: the element rises 28dp, fades and settles with one
 * soft overshoot. Runs once per composition key.
 */
fun Modifier.dropIn(index: Int = 0, key: Any? = Unit, distance: Dp = 28.dp): Modifier = composed {
    if (LocalReducedMotion.current) return@composed this
    val progress = remember(key) { Animatable(0f) }
    val alpha = remember(key) { Animatable(0f) }
    val distPx = with(LocalDensity.current) { distance.toPx() }
    LaunchedEffect(key) {
        delay((index * Motion.STAGGER_MS).toLong())
        launch { alpha.animateTo(1f, Motion.fade(320)) }
        progress.animateTo(1f, Motion.pop())
    }
    graphicsLayer {
        this.alpha = alpha.value
        translationY = (1f - progress.value) * distPx
        val s = 0.96f + 0.04f * progress.value
        scaleX = s; scaleY = s
    }
}

/** Squish on press for non-sticker tappables (chips, icons). */
fun Modifier.squishable(interaction: MutableInteractionSource, amount: Float = 0.9f): Modifier = composed {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) amount else 1f, Motion.press(), label = "squish")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** A small rounded tag on ink outline. */
@Composable
fun KittieTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Kittie.colors.butter,
    icon: ImageVector? = null,
) {
    val c = Kittie.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .enamel(color, 100.dp, 1.5.dp)
            .border(1.5.dp, c.line, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = com.mert.paticat.ui.theme.contentOn(color), modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = com.mert.paticat.ui.theme.contentOn(color))
    }
}
