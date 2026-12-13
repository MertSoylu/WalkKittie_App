package com.mert.paticat.ui.screens.history

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.MilestoneSticker
import com.mert.paticat.domain.model.StickerCatalog
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieDialog
import com.mert.paticat.ui.designsystem.KittieIconButton
import com.mert.paticat.ui.designsystem.KittieSegmented
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.SectionHeader
import com.mert.paticat.ui.designsystem.StepBars
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.enamel
import com.mert.paticat.ui.designsystem.StageLight
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.rememberNumberFormat
import com.mert.paticat.ui.screens.main.BottomBarSpace
import com.mert.paticat.ui.screens.walk.formatClock
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.contentOn
import com.mert.paticat.ui.theme.formatDistance
import java.time.format.DateTimeFormatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.mert.paticat.ui.designsystem.HoloFoil
import com.mert.paticat.ui.designsystem.KittieFlame
import com.mert.paticat.ui.designsystem.drawPaw
import com.mert.paticat.ui.designsystem.squishable
import com.mert.paticat.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay

@Composable
fun HistoryScreen(
    onOpenWalk: () -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val fmt = rememberNumberFormat()
    val locale = LocalConfiguration.current.locales[0]

    LifecycleResumeEffect(Unit) {
        viewModel.refreshOnResume()
        onPauseOrDispose {}
    }

    var showFreezeDialog by remember { mutableStateOf(false) }
    var inspectedSticker by remember { mutableStateOf<MilestoneSticker?>(null) }
    var walkToDelete by remember { mutableStateOf<WalkSessionItem?>(null) }

    val (totalDistStr, distUnitRes) = formatDistance(s.totalKm, 1)
    val (lifeDistStr, lifeUnitRes) = formatDistance(s.lifetimeKm, 1)
    val shortDf = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Column(Modifier.dropIn(0)) {
            Text(stringResource(R.string.ui_history_kicker).uppercase(locale), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            Text(stringResource(R.string.ui_tab_history), style = MaterialTheme.typography.headlineLarge, color = c.ink)
        }
        Spacer(Modifier.height(16.dp))

        // Day-1 warm empty state
        if (s.isEmptyHistory) {
            StickerSurface(Modifier.fillMaxWidth().dropIn(1), color = c.butter, corner = 30.dp, contentPadding = PaddingValues(22.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box {
                        StageLight(Modifier.matchParentSize(), Color.White)
                        LivingCat(CatState.EXCITED, 90, size = 150.dp, hearts = false)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.history_empty_title), style = MaterialTheme.typography.headlineSmall, color = contentOn(c.butter), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.history_empty_body), style = MaterialTheme.typography.bodyMedium, color = contentOn(c.butter).copy(alpha = 0.85f), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    KittieButton(
                        text = stringResource(R.string.walk_cta),
                        onClick = onOpenWalk,
                        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        color = c.card,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        } else {
            KittieSegmented(
                options = listOf(stringResource(R.string.ui_range_week), stringResource(R.string.ui_range_month)),
                selected = s.range.ordinal,
                onSelect = { viewModel.setRange(HistoryRange.entries[it]) },
                modifier = Modifier.fillMaxWidth().dropIn(1)
            )
            Spacer(Modifier.height(12.dp))

            // Period navigator (< 30 Nov - 6 Dec >)
            Row(Modifier.fillMaxWidth().dropIn(1), verticalAlignment = Alignment.CenterVertically) {
                KittieIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.history_prev_period),
                    onClick = viewModel::previousPeriod,
                    size = 44.dp
                )
                Text(
                    "${s.rangeStart.format(shortDf)} – ${s.rangeEnd.format(shortDf)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                KittieIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.history_next_period),
                    onClick = viewModel::nextPeriod,
                    size = 44.dp,
                    color = if (s.periodOffset < 0) c.card else c.paperDeep
                )
            }
            Spacer(Modifier.height(14.dp))

            // Total + chart
            StickerSurface(Modifier.fillMaxWidth().dropIn(2), corner = 32.dp, elevation = 6.dp, contentPadding = PaddingValues(20.dp)) {
                Column {
                    Text(stringResource(R.string.ui_history_total), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                    RollingNumber(s.totalSteps, MaterialTheme.typography.displayMedium, c.ink)
                    Text(
                        stringResource(R.string.ui_history_avg, fmt.format(s.avgSteps)),
                        style = MaterialTheme.typography.bodyMedium, color = c.inkSoft
                    )
                    Spacer(Modifier.height(18.dp))
                    AnimatedContent(
                        targetState = Triple(s.range, s.periodOffset, s.days),
                        transitionSpec = {
                            val direction = if (targetState.second < initialState.second) -1 else 1
                            (androidx.compose.animation.slideInHorizontally(Motion.slide) { direction * it / 5 } +
                                fadeIn(Motion.fade(260))).togetherWith(
                                androidx.compose.animation.slideOutHorizontally(Motion.slide) { -direction * it / 6 } +
                                    fadeOut(Motion.fade(140)))
                        },
                        contentKey = { it.first to it.second },
                        label = "chart"
                    ) { (range, offset, days) ->
                        if (days.isNotEmpty()) StepBars(days, chartHeight = 170.dp, animationKey = Triple(range, offset, days.size))
                        else Box(Modifier.fillMaxWidth().height(190.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            // Stat grid
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                StatTile(
                    Icons.Rounded.Route, c.sky, stringResource(R.string.ui_stat_distance),
                    totalDistStr, stringResource(distUnitRes),
                    Modifier.weight(1f).dropIn(3)
                )
                StatTile(
                    Icons.Rounded.LocalFireDepartment, c.blush, stringResource(R.string.ui_stat_calories),
                    fmt.format(s.totalCalories), stringResource(R.string.ui_unit_kcal),
                    Modifier.weight(1f).dropIn(4)
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                StatTile(
                    Icons.Rounded.TaskAlt, c.mint, stringResource(R.string.ui_stat_goal_days),
                    "${s.goalDaysHit}", "/ ${s.days.size}",
                    Modifier.weight(1f).dropIn(5)
                )
                StatTile(
                    Icons.Rounded.EmojiEvents, c.butter, stringResource(R.string.ui_stat_best_day),
                    s.bestDay?.let { fmt.format(it.steps) } ?: "—",
                    s.bestDay?.date?.format(shortDf) ?: "",
                    Modifier.weight(1f).dropIn(6)
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        // Streak + Paw Shield (tappable to manage/buy shields)
        StickerSurface(
            Modifier.fillMaxWidth().dropIn(7),
            color = c.tangerine,
            onClick = { showFreezeDialog = true },
            contentPadding = PaddingValues(18.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(c.card).border(2.dp, c.line, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        // The flame grows with the streak; at zero it's a sleepy ember waiting for today.
                        val heat = if (s.currentStreak <= 0) 0f else 0.25f + 0.75f * (s.currentStreak / 10f).coerceAtMost(1f)
                        KittieFlame(heat, size = 38.dp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.ui_streak_title), style = MaterialTheme.typography.labelMedium, color = c.onAccent)
                        AnimatedContent(
                            s.currentStreak,
                            transitionSpec = { (scaleIn(Motion.pop(), 0.6f) + fadeIn()).togetherWith(fadeOut()) },
                            label = "streak"
                        ) { n ->
                            Text(pluralStringResource(R.plurals.ui_streak_days, n, n), style = MaterialTheme.typography.headlineMedium, color = c.onAccent)
                        }
                    }
                    KittieTag(stringResource(R.string.ui_streak_best, s.longestStreak), color = c.card)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KittieTag(
                        stringResource(R.string.freeze_title) + " · " + stringResource(R.string.freeze_count, s.streakFreezes),
                        color = c.butter,
                        icon = Icons.Rounded.Shield
                    )
                }
            }
        }

        // Lifetime stats banner
        if (s.lifetimeSteps > 0L) {
            Spacer(Modifier.height(14.dp))
            StickerSurface(Modifier.fillMaxWidth().dropIn(8), color = c.card, contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.history_lifetime_title).uppercase(locale), style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
                        Text(
                            stringResource(R.string.history_lifetime_steps, fmt.format(s.lifetimeSteps), lifeDistStr, stringResource(lifeUnitRes)),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink
                        )
                    }
                    KittieTag(stringResource(s.bondTier.titleRes), color = c.mint)
                }
            }
        }

        // Hatıra Defteri (Sticker Album)
        Spacer(Modifier.height(18.dp))
        StickerSurface(Modifier.fillMaxWidth().dropIn(8), contentPadding = PaddingValues(16.dp)) {
            Column {
                SectionHeader(stringResource(R.string.album_title)) {
                    KittieTag(
                        stringResource(R.string.album_progress, s.unlockedStickerIds.size, StickerCatalog.ALL.size),
                        color = c.butter
                    )
                }
                Spacer(Modifier.height(12.dp))
                StickerCatalog.ALL.chunked(2).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { sticker ->
                            val unlocked = sticker.id in s.unlockedStickerIds
                            StickerBadgeCard(
                                sticker = sticker,
                                unlocked = unlocked,
                                onClick = { inspectedSticker = sticker },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }

        if (s.sessions.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Text(stringResource(R.string.walk_sessions_title), style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.dropIn(9))
            Spacer(Modifier.height(10.dp))
            s.sessions.forEachIndexed { i, w ->
                SessionRow(
                    w = w,
                    onDeleteClick = { walkToDelete = w },
                    modifier = Modifier.padding(bottom = 10.dp).dropIn(10 + i)
                )
            }
        }

        Spacer(Modifier.height(BottomBarSpace))
    }

    if (showFreezeDialog) {
        val full = s.streakFreezes >= UserPreferencesRepository.MAX_STREAK_FREEZES
        val canAfford = s.coins >= EconomyConfig.STREAK_FREEZE_PRICE
        KittieDialog(
            title = stringResource(R.string.freeze_title) + " (${s.streakFreezes}/${UserPreferencesRepository.MAX_STREAK_FREEZES})",
            onDismiss = { showFreezeDialog = false }
        ) {
            Text(stringResource(R.string.freeze_desc), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KittieButton(stringResource(R.string.ui_ok), { showFreezeDialog = false }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(
                    text = if (full) stringResource(R.string.freeze_max) else stringResource(R.string.freeze_buy, EconomyConfig.STREAK_FREEZE_PRICE),
                    onClick = { viewModel.buyStreakFreeze { if (it) showFreezeDialog = false } },
                    enabled = !full && canAfford,
                    color = c.butter,
                    size = ButtonSize.Medium,
                    modifier = Modifier.weight(1.3f)
                )
            }
        }
    }

    inspectedSticker?.let { st ->
        val unlocked = st.id in s.unlockedStickerIds
        KittieDialog(onDismiss = { inspectedSticker = null }) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { StickerMedallion(unlocked) }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(st.titleRes), style = MaterialTheme.typography.headlineSmall, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text(stringResource(st.descRes), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                KittieTag("+${st.coinReward}", color = c.butter)
                if (st.tokenReward > 0) KittieTag(stringResource(R.string.walk_summary_tokens, st.tokenReward), color = c.teal)
                if (unlocked) KittieTag("✓", color = c.mint)
            }
            Spacer(Modifier.height(16.dp))
            KittieButton(stringResource(R.string.ui_ok), { inspectedSticker = null }, Modifier.fillMaxWidth(), size = ButtonSize.Medium)
        }
    }

    walkToDelete?.let { walk ->
        KittieDialog(title = stringResource(R.string.walk_delete_title), onDismiss = { walkToDelete = null }) {
            Text(stringResource(R.string.walk_delete_body), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KittieButton(stringResource(R.string.ui_cancel), { walkToDelete = null }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(
                    stringResource(R.string.ui_confirm),
                    onClick = { viewModel.deleteWalk(walk.id); walkToDelete = null },
                    color = c.blush,
                    size = ButtonSize.Medium,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StickerBadgeCard(
    sticker: MilestoneSticker,
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Kittie.colors
    if (!unlocked) {
        LockedStickerSlot(sticker, onClick, modifier)
        return
    }
    // Collected: a slightly hand-placed holographic sticker that catches the light as you tilt.
    val placed = remember(sticker.id) { ((sticker.id.hashCode() % 5) - 2) * 0.9f }
    StickerSurface(
        modifier = modifier.graphicsLayer { rotationZ = placed },
        color = c.butter,
        corner = 18.dp,
        elevation = 4.dp,
        onClick = onClick,
    ) {
        HoloFoil(Modifier.matchParentSize(), strength = 0.9f)
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(c.card)
                    .border(1.5.dp, c.line, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.tangerine, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(sticker.titleRes), style = MaterialTheme.typography.titleSmall, color = contentOn(c.butter), maxLines = 2)
                Text("+${sticker.coinReward}", style = MaterialTheme.typography.labelSmall, color = contentOn(c.butter).copy(alpha = 0.8f))
            }
        }
    }
}

/** An empty album slot: dashed die-cut outline waiting for its sticker. */
@Composable
private fun LockedStickerSlot(sticker: MilestoneSticker, onClick: () -> Unit, modifier: Modifier) {
    val c = Kittie.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .squishable(interaction, 0.96f)
            .clip(shape)
            .background(c.paperDeep.copy(alpha = 0.55f))
            .drawBehind {
                drawRoundRect(
                    c.inkFaint,
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())))
                )
            }
            .clickable(interaction, null, role = Role.Button, onClick = onClick)
            .padding(12.dp)
            .padding(bottom = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(c.paper)
                    .drawBehind {
                        drawCircle(c.inkFaint, style = Stroke(1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = c.inkFaint, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(sticker.titleRes), style = MaterialTheme.typography.titleSmall, color = c.inkSoft, maxLines = 2)
                Text("+${sticker.coinReward}", style = MaterialTheme.typography.labelSmall, color = c.inkFaint)
            }
        }
    }
}

/**
 * Big sticker medallion for the detail dialog. It flips over like a card being turned in the
 * hand: the back (paw pattern) first, then the face — holographic when collected.
 */
@Composable
private fun StickerMedallion(unlocked: Boolean) {
    val c = Kittie.colors
    val reduced = LocalReducedMotion.current
    val flip = remember { Animatable(if (reduced) 0f else 180f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            delay(120)
            flip.animateTo(0f, spring(0.55f, 140f))
        }
    }
    val face by remember { androidx.compose.runtime.derivedStateOf { flip.value < 90f } }
    Box(
        Modifier
            .size(112.dp)
            .graphicsLayer {
                rotationY = flip.value
                cameraDistance = 12f * density
            }
            .drawBehind { drawCircle(c.shadow, radius = size.minDimension / 2f, center = center + Offset(0f, 4.dp.toPx())) }
            .clip(CircleShape)
            .enamel(if (!face) c.tangerine else if (unlocked) c.butter else c.paperDeep, 56.dp)
            .border(2.5.dp, c.line, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!face) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                for (i in 0 until 7) {
                    val a = i / 7f * 6.283f
                    drawPaw(center + Offset(kotlin.math.cos(a) * size.width * 0.3f, kotlin.math.sin(a) * size.width * 0.3f), size.width * 0.12f, c.card.copy(alpha = 0.7f))
                }
                drawPaw(center, size.width * 0.2f, c.card)
            }
        } else {
            if (unlocked) HoloFoil(Modifier.matchParentSize())
            Icon(
                if (unlocked) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (unlocked) c.tangerine else c.inkFaint,
                modifier = Modifier.size(48.dp)
            )
        }
    }
}

@Composable
private fun StatTile(icon: ImageVector, tint: Color, label: String, value: String, unit: String, modifier: Modifier) {
    val c = Kittie.colors
    StickerSurface(modifier, contentPadding = PaddingValues(16.dp)) {
        Column {
            Box(
                Modifier.size(36.dp).clip(CircleShape).enamel(tint, 18.dp).border(2.dp, c.line, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.height(12.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.inkSoft, maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, style = MaterialTheme.typography.headlineMedium, color = c.ink, maxLines = 1)
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.bodySmall, color = c.inkSoft, modifier = Modifier.padding(bottom = 4.dp), maxLines = 1)
            }
        }
    }
}

@Composable
private fun SessionRow(w: WalkSessionItem, onDeleteClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val fmt = rememberNumberFormat()
    val locale = LocalConfiguration.current.locales[0]
    val df = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    val deleteLabel = stringResource(R.string.walk_delete_title)
    StickerSurface(
        modifier.fillMaxWidth(),
        corner = 20.dp,
        elevation = 3.dp,
        contentPadding = PaddingValues(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.date.format(df), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                Text(
                    formatClock(w.durationSec) + " · " + fmt.format(w.steps) + " " + stringResource(R.string.walk_steps),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink
                )
            }
            KittieTag("${w.avgCadence} ${stringResource(R.string.walk_cadence)}", color = c.mint)
            Spacer(Modifier.width(6.dp))
            KittieTag("+${w.coins}", color = c.butter)
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(44.dp)
                    .squishable(interaction, 0.8f)
                    .clip(CircleShape)
                    .clickable(interaction, null, role = Role.Button, onClick = onDeleteClick)
                    .semantics { contentDescription = deleteLabel },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = c.inkSoft, modifier = Modifier.size(20.dp))
            }
        }
    }
}
