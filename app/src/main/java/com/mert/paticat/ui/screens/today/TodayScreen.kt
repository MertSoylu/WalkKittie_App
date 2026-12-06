package com.mert.paticat.ui.screens.today

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloat
import com.mert.paticat.ui.theme.contentOn
import com.mert.paticat.ui.designsystem.drawPaw
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.CoinPill
import com.mert.paticat.ui.designsystem.ConfettiBurst
import com.mert.paticat.ui.designsystem.CountUpText
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieIconButton
import com.mert.paticat.ui.designsystem.KittieMeter
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.SectionHeader
import com.mert.paticat.ui.designsystem.SpeechBubble
import com.mert.paticat.ui.designsystem.StepBars
import com.mert.paticat.ui.designsystem.StepGauge
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.rememberNumberFormat
import com.mert.paticat.ui.screens.main.BottomBarSpace
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
    onOpenSettings: () -> Unit,
    onOpenCat: () -> Unit,
    onOpenWalk: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val fmt = rememberNumberFormat()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.enableStepTracking()
    }
    val enableTracking = {
        val perms = viewModel.requiredPermissions()
        if (perms.isEmpty() || viewModel.hasStepPermission()) viewModel.enableStepTracking()
        else permissionLauncher.launch(perms.toTypedArray())
    }

    var celebrated by rememberSaveable { mutableStateOf("") }
    val today = LocalDate.now().toString()
    val goalReached = !state.isLoading && state.progress >= 1f
    var confettiKey by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(goalReached) {
        if (goalReached && celebrated != today) {
            kotlinx.coroutines.delay(1100) // let the gauge finish filling first
            celebrated = today
            confettiKey = today + System.currentTimeMillis()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Header(state.userName, state.coins, onOpenSettings, Modifier.dropIn(0))
            Spacer(Modifier.height(18.dp))

            // HERO
            StickerSurface(Modifier.fillMaxWidth().dropIn(1), corner = 34.dp, elevation = 6.dp) {
                Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    StepGauge(
                        progress = state.progress,
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .aspectRatio(1f)
                            // the 260° arc leaves the bottom open: tuck the stats into that gap
                            .layout { m, c ->
                                val p = m.measure(c)
                                layout(p.width, (p.height * 0.8f).toInt()) { p.place(0, 0) }
                            }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 8.dp)) {
                            Text(stringResource(R.string.ui_today_steps_label).uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
                            CountUpText(state.steps, MaterialTheme.typography.displayLarge, c.ink)
                            Text(
                                stringResource(R.string.ui_today_goal_of, fmt.format(state.stepGoal)),
                                style = MaterialTheme.typography.bodyMedium, color = c.inkSoft
                            )
                            Spacer(Modifier.height(10.dp))
                            AnimatedContent(
                                targetState = goalReached,
                                transitionSpec = { (scaleIn(Motion.pop(), 0.6f) + fadeIn()).togetherWith(fadeOut()) },
                                label = "goalTag"
                            ) { done ->
                                if (done) KittieTag(stringResource(R.string.ui_today_goal_done_tag), color = c.mint, icon = Icons.Rounded.Whatshot)
                                else KittieTag(stringResource(R.string.ui_percent, (state.progress * 100).toInt()), color = c.butter)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MiniStat(Icons.Rounded.Route, String.format(LocalConfiguration.current.locales[0], "%.1f", state.distanceKm), stringResource(R.string.ui_unit_km), c.sky)
                        MiniStat(Icons.Rounded.LocalFireDepartment, fmt.format(state.calories), stringResource(R.string.ui_unit_kcal), c.blush)
                        MiniStat(Icons.Rounded.Timer, fmt.format(state.activeMinutes), stringResource(R.string.ui_unit_min), c.mint)
                    }
                }
            }

            // Tracking problem banner
            AnimatedVisibility(
                visible = !state.isLoading && (!state.stepTrackingEnabled || !state.hasStepSensor),
                enter = expandVertically(Motion.pop()) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(Modifier.height(16.dp))
                    TrackingBanner(hasSensor = state.hasStepSensor, onEnable = enableTracking)
                }
            }

            Spacer(Modifier.height(18.dp))

            // WALK
            WalkCard(active = state.walkActive, elapsedSec = state.walkElapsedSec, onClick = onOpenWalk, modifier = Modifier.dropIn(2))
            Spacer(Modifier.height(18.dp))

            // CAT COMPANION
            CompanionCard(
                catName = state.catName,
                catState = state.catState,
                hunger = state.hunger,
                message = companionMessage(state),
                onClick = onOpenCat,
                modifier = Modifier.dropIn(2)
            )

            Spacer(Modifier.height(18.dp))

            // WEEK
            StickerSurface(Modifier.fillMaxWidth().dropIn(3), contentPadding = PaddingValues(18.dp)) {
                Column {
                    SectionHeader(stringResource(R.string.ui_today_this_week)) {
                        if (state.streak > 0) KittieTag(
                            pluralStringResource(R.plurals.ui_streak_days, state.streak, state.streak),
                            color = c.tangerine, icon = Icons.Rounded.LocalFireDepartment
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    if (state.week.isNotEmpty()) StepBars(state.week, chartHeight = 130.dp)
                }
            }
            Spacer(Modifier.height(BottomBarSpace))
        }

        ConfettiBurst(confettiKey, Modifier.fillMaxSize(), origin = androidx.compose.ui.geometry.Offset(0.5f, 0.3f))
    }
}

@Composable
private fun Header(userName: String, coins: Int, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val locale = LocalConfiguration.current.locales[0]
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)).uppercase(locale)
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> R.string.ui_greet_morning
        in 12..17 -> R.string.ui_greet_day
        in 18..22 -> R.string.ui_greet_evening
        else -> R.string.ui_greet_night
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(date, style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            Text(
                if (userName.isBlank()) stringResource(greeting) else stringResource(R.string.ui_greet_named, stringResource(greeting), userName),
                style = MaterialTheme.typography.headlineMedium, color = c.ink, maxLines = 2
            )
        }
        Spacer(Modifier.width(10.dp))
        CoinPill(coins)
        Spacer(Modifier.width(10.dp))
        KittieIconButton(Icons.Rounded.Settings, stringResource(R.string.ui_settings_title), onOpenSettings, size = 44.dp)
    }
}

@Composable
private fun MiniStat(icon: ImageVector, value: String, unit: String, tint: Color) {
    val c = Kittie.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(tint).border(2.dp, c.line, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = c.ink)
        Text(unit, style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
    }
}

@Composable
private fun TrackingBanner(hasSensor: Boolean, onEnable: () -> Unit) {
    val c = Kittie.colors
    StickerSurface(Modifier.fillMaxWidth(), color = c.blush, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SensorsOff, null, tint = c.onAccent, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (hasSensor) R.string.ui_tracking_off_title else R.string.ui_no_sensor_title),
                    style = MaterialTheme.typography.titleMedium, color = c.onAccent
                )
                Text(
                    stringResource(if (hasSensor) R.string.ui_tracking_off_body else R.string.ui_no_sensor_body),
                    style = MaterialTheme.typography.bodySmall, color = c.onAccent
                )
            }
            if (hasSensor) {
                Spacer(Modifier.width(8.dp))
                KittieButton(stringResource(R.string.ui_turn_on), onEnable, color = c.card, size = ButtonSize.Small)
            }
        }
    }
}

@Composable
private fun CompanionCard(
    catName: String,
    catState: CatState,
    hunger: Int,
    message: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Kittie.colors
    StickerSurface(modifier.fillMaxWidth(), color = c.butter, onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Column {
            SpeechBubble(message, Modifier.fillMaxWidth(), tailFraction = 0.14f)
            Row(verticalAlignment = Alignment.Bottom) {
                LivingCat(catState, hunger, size = 108.dp, hearts = false, showShadow = false)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(catName, style = MaterialTheme.typography.headlineSmall, color = c.onAccent, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = c.onAccent)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.ui_hunger), style = MaterialTheme.typography.labelMedium, color = c.onAccent)
                    Spacer(Modifier.height(4.dp))
                    KittieMeter(hunger / 100f, c.tangerine, height = 14.dp, warn = hunger < 25)
                }
            }
        }
    }
}

@Composable
private fun companionMessage(s: TodayUiState): String {
    val fmt = rememberNumberFormat()
    val left = fmt.format((s.stepGoal - s.steps).coerceAtLeast(0))
    return when {
        s.isLoading -> stringResource(R.string.ui_msg_loading)
        !s.hasStepSensor -> stringResource(R.string.ui_msg_no_sensor)
        s.catState == CatState.HUNGRY -> stringResource(R.string.ui_msg_hungry)
        s.progress >= 1f -> stringResource(R.string.ui_msg_goal_done)
        s.catState == CatState.SAD -> stringResource(R.string.ui_msg_sad, left)
        s.steps == 0 -> stringResource(R.string.ui_msg_start)
        s.progress >= 0.75f -> stringResource(R.string.ui_msg_almost, left)
        s.progress >= 0.4f -> stringResource(R.string.ui_msg_halfway, left)
        else -> stringResource(R.string.ui_msg_keep_going, left)
    }
}

/** Walk entry. Idle: an inviting tangerine sticker with a striding paw trail. Active: a live, pulsing timer bar. */
@Composable
private fun WalkCard(active: Boolean, elapsedSec: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "walkCard")
    val loop by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1600, easing = androidx.compose.animation.core.LinearEasing)), label = "l")
    val fill = if (active) c.teal else c.tangerine
    StickerSurface(modifier.fillMaxWidth(), color = fill, onClick = onClick, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Canvas(Modifier.size(52.dp)) {
                drawCircle(c.card)
                drawCircle(c.line, style = Stroke(2.dp.toPx()))
                if (active) {
                    drawArc(contentOn(fill), -90f, 360f * loop, false, topLeft = androidx.compose.ui.geometry.Offset(6.dp.toPx(), 6.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width - 12.dp.toPx(), size.height - 12.dp.toPx()), style = Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                // two alternating paw prints = a stride
                val a = if (loop < 0.5f) 1f else 0.35f
                drawPaw(center + androidx.compose.ui.geometry.Offset(-8.dp.toPx(), 8.dp.toPx()), 13.dp.toPx(), c.tangerine.copy(alpha = a))
                drawPaw(center + androidx.compose.ui.geometry.Offset(8.dp.toPx(), -8.dp.toPx()), 13.dp.toPx(), c.tangerine.copy(alpha = 1.35f - a))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (active) stringResource(R.string.walk_active_bar, com.mert.paticat.ui.screens.walk.formatClock(elapsedSec)) else stringResource(R.string.walk_cta),
                    style = MaterialTheme.typography.titleLarge, color = contentOn(fill)
                )
                if (!active) Text(stringResource(R.string.walk_cta_body), style = MaterialTheme.typography.bodySmall, color = contentOn(fill).copy(alpha = 0.85f))
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = contentOn(fill))
        }
    }
}
