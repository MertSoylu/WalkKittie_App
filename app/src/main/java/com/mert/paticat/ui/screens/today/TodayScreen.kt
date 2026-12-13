package com.mert.paticat.ui.screens.today

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.EconomyConfig
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import com.mert.paticat.ui.designsystem.RewardBurst
import com.mert.paticat.ui.designsystem.InkCheck
import com.mert.paticat.ui.designsystem.inkStrike
import com.mert.paticat.ui.designsystem.nudge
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
import com.mert.paticat.ui.designsystem.enamel
import com.mert.paticat.ui.designsystem.StageLight
import com.mert.paticat.ui.designsystem.drawPaw
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.rememberNumberFormat
import com.mert.paticat.ui.screens.main.BottomBarSpace
import com.mert.paticat.ui.screens.walk.formatClock
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.contentOn
import com.mert.paticat.ui.theme.formatDistance
import com.mert.paticat.widget.WidgetPinHelper
import kotlinx.coroutines.delay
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
    val context = LocalContext.current
    val fmt = rememberNumberFormat()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshOnResume()
        onPauseOrDispose {}
    }

    var askedPermissionOnce by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        askedPermissionOnce = true
        viewModel.enableStepTracking()
    }
    val enableTracking = {
        val perms = viewModel.requiredPermissions()
        when {
            perms.isEmpty() || viewModel.hasStepPermission() -> viewModel.enableStepTracking()
            askedPermissionOnce -> {
                // Permanent denial escape hatch: open App Settings directly
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
                context.startActivity(intent)
            }
            else -> permissionLauncher.launch(perms.toTypedArray())
        }
    }

    var celebrated by rememberSaveable { mutableStateOf("") }
    val todayKey = state.today.toString()
    val goalReached = !state.isLoading && state.progress >= 1f
    var confettiKey by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(goalReached, todayKey) {
        if (goalReached && celebrated != todayKey) {
            delay(1100)
            celebrated = todayKey
            confettiKey = todayKey + System.currentTimeMillis()
            viewModel.playGoalCelebration()
        }
    }

    val (distStr, distUnitRes) = formatDistance(state.distanceKm, 1)

    // Reward fountain: spawned where the claim happened, since the wallet may be scrolled away.
    val density = LocalDensity.current
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    var welcomeAnchor by remember { mutableStateOf(Offset.Zero) }
    var miniAnchor by remember { mutableStateOf(Offset.Zero) }
    var rewardKey by remember { mutableStateOf<Long?>(null) }
    var rewardOrigin by remember { mutableStateOf(Offset.Zero) }
    var rewardLabel by remember { mutableStateOf("") }
    fun burstAt(anchor: Offset, amount: Int) {
        rewardOrigin = anchor - rootPos
        rewardLabel = "+$amount"
        rewardKey = System.nanoTime()
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { rootPos = it.positionInRoot() }) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Header(state.today, state.userName, state.coins, onOpenSettings, Modifier.dropIn(0))
            Spacer(Modifier.height(18.dp))

            // HERO
            StickerSurface(Modifier.fillMaxWidth().dropIn(1), corner = 34.dp, elevation = 6.dp) {
                if (goalReached) StageLight(Modifier.matchParentSize(), c.butter)
                Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    StepGauge(
                        progress = state.progress,
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .aspectRatio(1f)
                            .layout { m, constraints ->
                                val p = m.measure(constraints)
                                layout(p.width, (p.height * 0.8f).toInt()) { p.place(0, 0) }
                            }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 8.dp)) {
                            Text(
                                stringResource(R.string.ui_today_steps_label).uppercase(LocalConfiguration.current.locales[0]),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkSoft
                            )
                            CountUpText(state.steps, MaterialTheme.typography.displayLarge, c.ink)
                            Text(
                                stringResource(R.string.ui_today_goal_of, fmt.format(state.stepGoal)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.inkSoft
                            )
                            Spacer(Modifier.height(10.dp))
                            AnimatedContent(
                                targetState = goalReached,
                                transitionSpec = { (scaleIn(Motion.pop(), 0.6f) + fadeIn()).togetherWith(fadeOut()) },
                                label = "goalTag"
                            ) { done ->
                                if (done) {
                                    KittieTag(
                                        stringResource(R.string.ui_today_goal_done_tag) + " · " +
                                            stringResource(R.string.ui_today_goal_reward_tag, EconomyConfig.DAILY_GOAL_GOLD_REWARD),
                                        color = c.mint,
                                        icon = Icons.Rounded.Whatshot
                                    )
                                } else {
                                    KittieTag(stringResource(R.string.ui_percent, (state.progress * 100).toInt()), color = c.butter)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MiniStat(Icons.Rounded.Route, distStr, stringResource(distUnitRes), c.sky)
                        MiniStat(Icons.Rounded.LocalFireDepartment, fmt.format(state.calories), stringResource(R.string.ui_unit_kcal), c.blush)
                        MiniStat(Icons.Rounded.Timer, fmt.format(state.activeMinutes), stringResource(R.string.ui_unit_min), c.mint)
                    }
                }
            }

            // Tracking problem banner (now also catches missing ACTIVITY_RECOGNITION permission!)
            val showBanner = !state.isLoading && (!state.hasStepSensor || !state.hasStepPermission || !state.stepTrackingEnabled)
            AnimatedVisibility(
                visible = showBanner,
                enter = expandVertically(Motion.pop()) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(Modifier.height(16.dp))
                    TrackingBanner(
                        hasSensor = state.hasStepSensor,
                        hasPermission = state.hasStepPermission,
                        openSettings = askedPermissionOnce && !state.hasStepPermission,
                        onEnable = enableTracking
                    )
                }
            }

            // Day-1 Welcome Checklist (disappears cleanly once claimed!)
            AnimatedVisibility(
                visible = !state.isLoading && state.welcome.visible,
                enter = expandVertically(Motion.pop()) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    Modifier.onGloballyPositioned {
                        val b = it.boundsInRoot()
                        welcomeAnchor = Offset(b.center.x, b.bottom - with(density) { 44.dp.toPx() })
                    }
                ) {
                    Spacer(Modifier.height(16.dp))
                    WelcomeChecklistCard(
                        catName = state.catName,
                        welcome = state.welcome,
                        onFeed = onOpenCat,
                        onWalk = onOpenWalk,
                        onAddWidget = {
                            val supported = WidgetPinHelper.requestPin(context)
                            Toast.makeText(
                                context,
                                context.getString(if (supported) R.string.widget_added_toast else R.string.widget_unsupported_toast),
                                Toast.LENGTH_LONG
                            ).show()
                            viewModel.markWidgetAdded()
                        },
                        onClaim = {
                            viewModel.claimWelcomeReward()
                            burstAt(welcomeAnchor, EconomyConfig.WELCOME_CHECKLIST_GOLD_REWARD)
                        }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // WALK
            WalkCard(active = state.walkActive, elapsedSec = state.walkElapsedSec, onClick = onOpenWalk, modifier = Modifier.dropIn(2))

            // Daily Mini Goal (shown once Day-1 checklist is completed so Today stays calm)
            if (!state.isLoading && !state.welcome.visible) {
                Spacer(Modifier.height(14.dp))
                DailyMiniGoalCard(
                    miniGoal = state.miniGoal,
                    onClaim = {
                        viewModel.claimDailyMiniGoal()
                        burstAt(miniAnchor, state.miniGoal.type.coinReward)
                    },
                    modifier = Modifier
                        .dropIn(3)
                        .onGloballyPositioned {
                            val b = it.boundsInRoot()
                            miniAnchor = Offset(b.right - with(density) { 60.dp.toPx() }, b.center.y)
                        }
                )
            }

            Spacer(Modifier.height(18.dp))

            // CAT COMPANION (now wears equipped hat!)
            CompanionCard(
                catName = state.catName,
                catState = state.catState,
                hunger = state.hunger,
                hatId = state.equippedHatId,
                message = companionMessage(state),
                onClick = onOpenCat,
                modifier = Modifier.dropIn(3)
            )

            Spacer(Modifier.height(18.dp))

            // WEEK
            StickerSurface(Modifier.fillMaxWidth().dropIn(4), contentPadding = PaddingValues(18.dp)) {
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

            // Gentle one-time Play Store review prompt after positive engagement (3+ streak or 3+ walks)
            AnimatedVisibility(visible = state.showReviewPrompt, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column {
                    Spacer(Modifier.height(16.dp))
                    ReviewPromptCard(
                        onRate = {
                            viewModel.dismissReviewPrompt()
                            val pkg = context.packageName
                            val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
                            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                            runCatching { context.startActivity(marketIntent) }
                                .onFailure { runCatching { context.startActivity(webIntent) } }
                        },
                        onDismiss = viewModel::dismissReviewPrompt
                    )
                }
            }

            Spacer(Modifier.height(BottomBarSpace))
        }

        ConfettiBurst(confettiKey, Modifier.fillMaxSize(), origin = Offset(0.5f, 0.3f))
        RewardBurst(rewardKey, rewardOrigin, rewardLabel, Modifier.fillMaxSize())
    }
}

@Composable
private fun Header(today: LocalDate, userName: String, coins: Int, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val locale = LocalConfiguration.current.locales[0]
    val date = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)).uppercase(locale)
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
        KittieIconButton(Icons.Rounded.Settings, stringResource(R.string.ui_settings_title), onOpenSettings, size = 48.dp)
    }
}

@Composable
private fun MiniStat(icon: ImageVector, value: String, unit: String, tint: Color) {
    val c = Kittie.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).enamel(tint, 19.dp).border(2.dp, c.line, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = c.ink)
        Text(unit, style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
    }
}

@Composable
private fun TrackingBanner(hasSensor: Boolean, hasPermission: Boolean, openSettings: Boolean, onEnable: () -> Unit) {
    val c = Kittie.colors
    val titleRes = when {
        !hasSensor -> R.string.ui_no_sensor_title
        !hasPermission -> R.string.ui_perm_needed_title
        else -> R.string.ui_tracking_off_title
    }
    val bodyRes = when {
        !hasSensor -> R.string.ui_no_sensor_body
        !hasPermission -> R.string.ui_perm_needed_body
        else -> R.string.ui_tracking_off_body
    }
    StickerSurface(Modifier.fillMaxWidth(), color = c.blush, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SensorsOff, null, tint = contentOn(c.blush), modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium, color = contentOn(c.blush))
                Text(stringResource(bodyRes), style = MaterialTheme.typography.bodySmall, color = contentOn(c.blush))
            }
            if (hasSensor) {
                Spacer(Modifier.width(8.dp))
                KittieButton(
                    text = stringResource(if (openSettings) R.string.ui_open_settings else R.string.ui_turn_on),
                    onClick = onEnable,
                    color = c.card,
                    size = ButtonSize.Small
                )
            }
        }
    }
}

@Composable
private fun WelcomeChecklistCard(
    catName: String,
    welcome: WelcomeChecklistState,
    onFeed: () -> Unit,
    onWalk: () -> Unit,
    onAddWidget: () -> Unit,
    onClaim: () -> Unit
) {
    val c = Kittie.colors
    StickerSurface(Modifier.fillMaxWidth(), color = c.mint, contentPadding = PaddingValues(16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.titleLarge, color = contentOn(c.mint), modifier = Modifier.weight(1f))
                KittieTag(stringResource(R.string.welcome_progress, welcome.completedCount), color = c.card)
            }
            Spacer(Modifier.height(10.dp))
            WelcomeStepRow(stringResource(R.string.welcome_step_feed, catName), welcome.fed, onFeed)
            Spacer(Modifier.height(6.dp))
            WelcomeStepRow(stringResource(R.string.welcome_step_walk), welcome.walked, onWalk)
            Spacer(Modifier.height(6.dp))
            WelcomeStepRow(stringResource(R.string.welcome_step_widget), welcome.widgetDone, onAddWidget)
            if (welcome.allDone) {
                Spacer(Modifier.height(12.dp))
                KittieButton(
                    text = stringResource(R.string.welcome_claim, EconomyConfig.WELCOME_CHECKLIST_GOLD_REWARD),
                    onClick = onClaim,
                    color = c.butter,
                    size = ButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth().nudge()
                )
            }
        }
    }
}

@Composable
private fun WelcomeStepRow(label: String, done: Boolean, onClick: () -> Unit) {
    val c = Kittie.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .background(c.card.copy(alpha = if (done) 0.55f else 0.92f))
            .border(1.5.dp, c.line, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .clickable(enabled = !done, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InkCheck(done, size = 24.dp)
        Spacer(Modifier.width(10.dp))
        val strike by animateFloatAsState(
            if (done) 1f else 0f,
            tween(if (done) 420 else 0, delayMillis = if (done) 380 else 0, easing = Motion.Emphasized),
            label = "strike"
        )
        Box(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (done) c.inkSoft else c.ink,
                modifier = Modifier.inkStrike(strike, c.inkSoft)
            )
        }
        if (!done) Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = c.inkSoft, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun DailyMiniGoalCard(miniGoal: DailyMiniGoalState, onClaim: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val fill = when {
        miniGoal.claimed -> c.paperDeep
        miniGoal.met -> c.mint
        else -> c.card
    }
    StickerSurface(modifier.fillMaxWidth(), color = fill, corner = 22.dp, elevation = 3.dp, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.mini_goal_kicker), style = MaterialTheme.typography.labelSmall, color = if (miniGoal.met && !miniGoal.claimed) contentOn(fill) else c.inkSoft)
                Text(
                    if (miniGoal.claimed) stringResource(R.string.mini_goal_done) else stringResource(miniGoal.type.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (miniGoal.met && !miniGoal.claimed) contentOn(fill) else c.ink
                )
            }
            if (miniGoal.met && !miniGoal.claimed) {
                Spacer(Modifier.width(10.dp))
                KittieButton(
                    text = stringResource(R.string.mini_goal_claim, miniGoal.type.coinReward),
                    onClick = onClaim,
                    color = c.butter,
                    size = ButtonSize.Small,
                    modifier = Modifier.nudge()
                )
            } else if (miniGoal.claimed) {
                InkCheck(true, size = 26.dp)
            } else {
                KittieTag("+${miniGoal.type.coinReward}", color = c.butter)
            }
        }
    }
}

@Composable
private fun ReviewPromptCard(onRate: () -> Unit, onDismiss: () -> Unit) {
    val c = Kittie.colors
    StickerSurface(Modifier.fillMaxWidth(), color = c.card, contentPadding = PaddingValues(16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Star, null, tint = c.tangerine, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.review_prompt_title), style = MaterialTheme.typography.titleMedium, color = c.ink)
            }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.review_prompt_body), style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KittieButton(stringResource(R.string.review_prompt_no), onDismiss, Modifier.weight(1f), color = c.paperDeep, size = ButtonSize.Small)
                KittieButton(stringResource(R.string.review_prompt_yes), onRate, Modifier.weight(1f), size = ButtonSize.Small)
            }
        }
    }
}

@Composable
private fun CompanionCard(
    catName: String,
    catState: CatState,
    hunger: Int,
    hatId: String?,
    message: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Kittie.colors
    StickerSurface(modifier.fillMaxWidth(), color = c.butter, onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Column {
            SpeechBubble(message, Modifier.fillMaxWidth(), tailFraction = 0.14f)
            Row(verticalAlignment = Alignment.Bottom) {
                Box {
                    StageLight(Modifier.matchParentSize(), Color.White, glints = catState == CatState.EXCITED)
                    LivingCat(catState, hunger, size = 108.dp, hatId = hatId, hearts = false)
                }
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

@Composable
private fun WalkCard(active: Boolean, elapsedSec: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    val t = rememberInfiniteTransition(label = "walkCard")
    val loop by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "l")
    val fill = if (active) c.teal else c.tangerine
    StickerSurface(modifier.fillMaxWidth(), color = fill, onClick = onClick, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(52.dp)) {
                drawCircle(c.card)
                drawCircle(c.line, style = Stroke(2.dp.toPx()))
                if (active) {
                    drawArc(
                        contentOn(fill), -90f, 360f * loop, false,
                        topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
                        size = Size(size.width - 12.dp.toPx(), size.height - 12.dp.toPx()),
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                val a = 0.675f + 0.325f * kotlin.math.sin(loop * 6.283f)
                drawPaw(center + Offset(-8.dp.toPx(), 8.dp.toPx()), 13.dp.toPx(), c.tangerine.copy(alpha = a))
                drawPaw(center + Offset(8.dp.toPx(), -8.dp.toPx()), 13.dp.toPx(), c.tangerine.copy(alpha = 1.35f - a))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (active) stringResource(R.string.walk_active_bar, formatClock(elapsedSec)) else stringResource(R.string.walk_cta),
                    style = MaterialTheme.typography.titleLarge, color = contentOn(fill)
                )
                if (!active) Text(stringResource(R.string.walk_cta_body), style = MaterialTheme.typography.bodySmall, color = contentOn(fill).copy(alpha = 0.85f))
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = contentOn(fill))
        }
    }
}
