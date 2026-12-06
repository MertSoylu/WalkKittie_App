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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.ui.designsystem.KittieSegmented
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.NativeAdCard
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.StepBars
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.rememberNumberFormat
import com.mert.paticat.ui.screens.main.BottomBarSpace
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(viewModel: HistoryViewModel = hiltViewModel()) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val nativeAd by viewModel.nativeAd.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val fmt = rememberNumberFormat()
    val locale = LocalConfiguration.current.locales[0]

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Column(Modifier.dropIn(0)) {
            Text(stringResource(R.string.ui_history_kicker).uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            Text(stringResource(R.string.ui_tab_history), style = MaterialTheme.typography.headlineLarge, color = c.ink)
        }
        Spacer(Modifier.height(16.dp))
        KittieSegmented(
            options = listOf(stringResource(R.string.ui_range_week), stringResource(R.string.ui_range_month)),
            selected = s.range.ordinal,
            onSelect = { viewModel.setRange(HistoryRange.entries[it]) },
            modifier = Modifier.fillMaxWidth().dropIn(1)
        )
        Spacer(Modifier.height(18.dp))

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
                    targetState = s.range to s.days,
                    transitionSpec = { fadeIn(Motion.fade(220)).togetherWith(fadeOut(Motion.fade(120))) },
                    contentKey = { it.first },
                    label = "chart"
                ) { (range, days) ->
                    if (days.isNotEmpty()) StepBars(days, chartHeight = 170.dp, animationKey = range to days.size)
                    else Box(Modifier.fillMaxWidth().height(190.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // Stat grid
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            StatTile(
                Icons.Rounded.Route, c.sky, stringResource(R.string.ui_stat_distance),
                String.format(locale, "%.1f", s.totalKm), stringResource(R.string.ui_unit_km),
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
                s.bestDay?.date?.format(DateTimeFormatter.ofPattern("d MMM", locale)) ?: "",
                Modifier.weight(1f).dropIn(6)
            )
        }
        Spacer(Modifier.height(16.dp))

        // Streak
        StickerSurface(Modifier.fillMaxWidth().dropIn(7), color = c.tangerine, contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(c.card).border(2.dp, c.line, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Whatshot, null, tint = c.tangerine, modifier = Modifier.size(32.dp)) }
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
        }

        if (s.sessions.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Text(stringResource(R.string.walk_sessions_title), style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.dropIn(8))
            Spacer(Modifier.height(10.dp))
            s.sessions.forEachIndexed { i, w -> SessionRow(w, Modifier.padding(bottom = 10.dp).dropIn(9 + i)) }
        }

        if (nativeAd != null) {
            Spacer(Modifier.height(18.dp))
            NativeAdCard(nativeAd)
        }
        Spacer(Modifier.height(BottomBarSpace))
    }
}

@Composable
private fun StatTile(icon: ImageVector, tint: Color, label: String, value: String, unit: String, modifier: Modifier) {
    val c = Kittie.colors
    StickerSurface(modifier, contentPadding = PaddingValues(16.dp)) {
        Column {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(tint).border(2.dp, c.line, CircleShape),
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
private fun SessionRow(w: WalkSessionItem, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val df = remember(locale) { java.time.format.DateTimeFormatter.ofPattern("d MMM", locale) }
    StickerSurface(modifier.fillMaxWidth(), corner = 20.dp, elevation = 3.dp, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.date.format(df), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                Text(com.mert.paticat.ui.screens.walk.formatClock(w.durationSec) + "  ·  " + w.steps + " " + stringResource(R.string.walk_steps),
                    style = MaterialTheme.typography.titleMedium, color = c.ink)
            }
            KittieTag(w.avgCadence.toString() + " " + stringResource(R.string.walk_cadence), color = c.mint)
            Spacer(Modifier.width(8.dp))
            KittieTag("+" + w.coins, color = c.butter)
        }
    }
}
