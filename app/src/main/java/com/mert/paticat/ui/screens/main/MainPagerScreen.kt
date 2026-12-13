package com.mert.paticat.ui.screens.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.spring
import com.mert.paticat.R
import com.mert.paticat.ui.designsystem.PaperBackground
import com.mert.paticat.ui.designsystem.enamel
import com.mert.paticat.ui.designsystem.squishable
import com.mert.paticat.ui.screens.cat.CatScreen
import com.mert.paticat.ui.screens.history.HistoryScreen
import com.mert.paticat.ui.screens.today.TodayScreen
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.rotate
import com.mert.paticat.ui.designsystem.drawPaw
import com.mert.paticat.ui.theme.LocalReducedMotion
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.sin

private data class Tab(val label: Int, val icon: ImageVector)

private val Tabs = listOf(
    Tab(R.string.ui_tab_today, Icons.AutoMirrored.Rounded.DirectionsWalk),
    Tab(R.string.ui_tab_cat, Icons.Rounded.Pets),
    Tab(R.string.ui_tab_history, Icons.Rounded.Insights),
)

/** Space screens must leave at the bottom for the floating bar. */
val BottomBarSpace = 112.dp

@Composable
fun MainPagerScreen(
    onOpenSettings: () -> Unit,
    onOpenWalk: () -> Unit = {},
    onOpenActivities: () -> Unit = {},
    requestedTab: Int = -1,
    onConsumeRequestedTab: () -> Unit = {}
) {
    val pager = rememberPagerState { Tabs.size }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(requestedTab) {
        if (requestedTab in Tabs.indices) {
            pager.animateScrollToPage(requestedTab, animationSpec = spring(0.82f, 300f))
            onConsumeRequestedTab()
        }
    }

    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    Box(Modifier.fillMaxSize()) {
        PaperBackground { pager.currentPage + pager.currentPageOffsetFraction }

        HorizontalPager(
            state = pager,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // depth-parallax: neighbours recede, fade and drift slower than the finger
                        val o = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        val a = o.absoluteValue.coerceIn(0f, 1f)
                        alpha = 1f - 0.45f * a
                        val s = 1f - 0.08f * a
                        scaleX = s; scaleY = s
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (o > 0) 1f else 0f, 0.5f)
                    }
            ) {
                when (page) {
                    0 -> TodayScreen(
                        onOpenSettings = onOpenSettings,
                        onOpenWalk = onOpenWalk,
                        onOpenCat = { scope.launch { pager.animateScrollToPage(1, animationSpec = spring(0.82f, 300f)) } }
                    )
                    1 -> CatScreen(onOpenActivities = onOpenActivities)
                    else -> HistoryScreen(onOpenWalk = onOpenWalk)
                }
            }
        }

        // soft paper fade under the status bar so scrolled content never collides with the clock
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .padding(bottom = 0.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Kittie.colors.paper, Kittie.colors.paper.copy(alpha = 0.85f))
                    )
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(18.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Kittie.colors.paper.copy(alpha = 0.85f), androidx.compose.ui.graphics.Color.Transparent)
                    )
                )
        )

        KittieTabBar(
            pager = pager,
            onSelect = { i -> scope.launch { pager.animateScrollToPage(i, animationSpec = spring(0.82f, 300f)) } },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, bottom = 14.dp)
        )
    }
}

/**
 * Floating sticker tab bar. The tangerine blob is bound to the pager's live scroll
 * position, so it glides with the finger and stretches like jelly mid-travel.
 * The newly selected icon pops and wiggles.
 */
@Composable
private fun KittieTabBar(pager: PagerState, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val shape = RoundedCornerShape(32.dp)
    val reduced = LocalReducedMotion.current
    // Paw-print trail: when the tab changes, little prints appear one by one between the old
    // and new tab — as if the cat trotted over — then fade.
    var trailFrom by remember { mutableIntStateOf(pager.settledPage) }
    var trailTo by remember { mutableIntStateOf(pager.settledPage) }
    val trail = remember { Animatable(1f) }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect { target ->
            if (reduced || target == trailTo) return@collect
            trailFrom = trailTo
            trailTo = target
            trail.snapTo(0f)
            trail.animateTo(1f, tween(1400, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(68.dp)
            .drawBehind {
                drawRoundRect(c.shadow, Offset(0f, 5.dp.toPx()), Size(size.width, size.height), CornerRadius(32.dp.toPx()))
            }
            .clip(shape)
            .enamel(c.card, 32.dp)
            .drawBehind {
                val k = trail.value
                if (k >= 1f || trailFrom == trailTo) return@drawBehind
                val seg = size.width / Tabs.size
                val x0 = seg * (trailFrom + 0.5f)
                val x1 = seg * (trailTo + 0.5f)
                val dir = if (x1 > x0) 1f else -1f
                val count = 3 * kotlin.math.abs(trailTo - trailFrom) + 1
                for (i in 0 until count) {
                    val f = (i + 0.5f) / count
                    val appear = f * 0.45f
                    val local = ((k - appear) / 0.55f)
                    if (local <= 0f) continue
                    val a = (1f - local).coerceIn(0f, 1f) * (local * 6f).coerceAtMost(1f)
                    val x = x0 + (x1 - x0) * f
                    val y = size.height / 2f + (if (i % 2 == 0) -7f else 7f) * density
                    rotate(90f * dir, Offset(x, y)) { drawPaw(Offset(x, y), 10.dp.toPx(), c.inkFaint.copy(alpha = 0.55f * a)) }
                }
            }
            .border(2.dp, c.line, shape)
            .padding(6.dp)
    ) {
        val segW = maxWidth / Tabs.size
        fun position() = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, Tabs.size - 1f)
        Box(
            Modifier
                .offset { androidx.compose.ui.unit.IntOffset((segW * position()).roundToPx(), 0) }
                .width(segW)
                .fillMaxHeight()
                .graphicsLayer {
                    val stretch = if (reduced) 0f else 0.28f * sin(PI * (position() % 1f)).toFloat()
                    scaleX = 1f + stretch
                    scaleY = 1f - stretch * 0.3f
                }
                .clip(RoundedCornerShape(26.dp))
                .enamel(c.tangerine, 26.dp)
                .border(2.dp, c.line, RoundedCornerShape(26.dp))
        )
        Row(Modifier.fillMaxSize()) {
            Tabs.forEachIndexed { i, tab ->
                val selected = pager.targetPage == i
                val pop = remember { Animatable(1f) }
                val wiggle = remember { Animatable(0f) }
                LaunchedEffect(selected) {
                    if (selected) {
                        launch { pop.snapTo(0.6f); pop.animateTo(1f, Motion.jelly()) }
                        wiggle.animateTo(-14f, tween(90)); wiggle.animateTo(10f, tween(110)); wiggle.animateTo(0f, Motion.jelly())
                    }
                }
                val interaction = remember { MutableInteractionSource() }
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { this.selected = selected }
                        .squishable(interaction, 0.9f)
                        .clickable(interaction, null, role = Role.Tab) { onSelect(i) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                ) {
                    Icon(
                        tab.icon, stringResource(tab.label),
                        tint = if (selected) c.onAccent else c.inkSoft,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = wiggle.value }
                    )
                    AnimatedVisibility(
                        visible = selected,
                        enter = expandHorizontally(Motion.pop()) + fadeIn(Motion.fade(200, 60)),
                        exit = shrinkHorizontally(Motion.fade(180)) + fadeOut(Motion.fade(120))
                    ) {
                        Row {
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(tab.label), style = MaterialTheme.typography.titleSmall, color = c.onAccent, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
