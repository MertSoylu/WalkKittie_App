package com.mert.paticat.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieSegmented
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.KittieTextField
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.PaperBackground
import com.mert.paticat.ui.designsystem.SpeechBubble
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.squishable
import com.mert.paticat.ui.screens.common.GoalPicker
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import com.mert.paticat.ui.designsystem.BouncyTitle
import com.mert.paticat.ui.designsystem.StageLight
import com.mert.paticat.ui.designsystem.enamel
import com.mert.paticat.ui.designsystem.CoinIcon
import com.mert.paticat.ui.designsystem.coatDrawable
import kotlinx.coroutines.delay

private const val PAGES = 5

@Composable
fun OnboardingScreen(onFinished: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    var userName by rememberSaveable { mutableStateOf("") }
    var catName by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableIntStateOf(8000) }
    val defaultCat = stringResource(R.string.ui_default_cat_name)

    LaunchedEffect(ui.completed) { if (ui.completed) onFinished() }

    fun go(to: Int) { forward = to > page; page = to.coerceIn(0, PAGES - 1) }
    BackHandler(enabled = page > 0) { go(page - 1) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.complete(userName.trim(), catName.trim().ifBlank { defaultCat }, goal)
    }
    val finish = {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Manifest.permission.ACTIVITY_RECOGNITION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (perms.isEmpty()) viewModel.complete(userName.trim(), catName.trim().ifBlank { defaultCat }, goal)
        else permissionLauncher.launch(perms.toTypedArray())
    }

    Box(Modifier.fillMaxSize()) {
        val drift by animateFloatAsState(page * 0.35f, Motion.gauge(), label = "pageDrift")
        PaperBackground { drift }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            TopRow(page = page, onBack = { go(page - 1) })
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(Motion.slide) { it * dir / 2 } + fadeIn(Motion.fade(260, 80)) + scaleIn(Motion.pop(), 0.94f))
                        .togetherWith(slideOutHorizontally(Motion.slide) { -it * dir / 3 } + fadeOut(Motion.fade(160)) + scaleOut(targetScale = 0.96f))
                },
                modifier = Modifier.weight(1f),
                label = "onboarding"
            ) { p ->
                Column(Modifier.fillMaxSize()) {
                    when (p) {
                        0 -> WelcomePage(ui.language, viewModel::setLanguage, viewModel::playWelcomePurr)
                        1 -> NamePage(userName, onName = { userName = it.take(20) }, onSkip = { userName = ""; go(2) })
                        2 -> CatAdoptPage(
                            language = ui.language,
                            selectedCoat = ui.coat,
                            onSelectCoat = viewModel::setCoat,
                            name = catName,
                            onName = { catName = it.take(16) }
                        )
                        3 -> GoalPage(goal) { goal = it }
                        else -> PermissionPage()
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            KittieButton(
                text = stringResource(
                    when (page) {
                        0 -> R.string.ui_onb_start
                        PAGES - 1 -> R.string.ui_onb_finish
                        else -> R.string.ui_continue
                    }
                ),
                onClick = { if (page == PAGES - 1) finish() else go(page + 1) },
                enabled = !ui.isSaving,
                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                modifier = Modifier.fillMaxWidth()
            )
            if (ui.saveFailed) {
                Text(
                    stringResource(R.string.ui_onb_save_failed), style = MaterialTheme.typography.bodySmall,
                    color = Kittie.colors.blush, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TopRow(page: Int, onBack: () -> Unit) {
    val c = Kittie.colors
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        val backAlpha by animateFloatAsState(if (page > 0) 1f else 0f, Motion.fade(), label = "back")
        val interaction = remember { MutableInteractionSource() }
        Box(
            Modifier
                .size(48.dp)
                .graphicsLayer { alpha = backAlpha }
                .squishable(interaction)
                .clip(CircleShape)
                .clickable(interaction, null, enabled = page > 0, onClick = onBack),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), tint = c.ink) }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(PAGES) { i ->
                val w by animateDpAsState(if (i == page) 28.dp else 10.dp, Motion.jelly(), label = "dot")
                val color by animateColorAsState(if (i <= page) c.tangerine else c.paperDeep, Motion.fade(), label = "dotc")
                Box(Modifier.size(width = w, height = 14.dp).clip(CircleShape).enamel(color, 7.dp, 1.5.dp).border(1.5.dp, c.line, CircleShape))
            }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun ColumnTitle(title: String, body: String, index: Int = 1) {
    val c = Kittie.colors
    Text(title, style = MaterialTheme.typography.headlineLarge, color = c.ink, modifier = Modifier.dropIn(index))
    Spacer(Modifier.height(8.dp))
    Text(body, style = MaterialTheme.typography.bodyLarge, color = c.inkSoft, modifier = Modifier.dropIn(index + 1))
}

@Composable
private fun WelcomePage(language: String, onLanguage: (String) -> Unit, onPurr: () -> Unit) {
    val c = Kittie.colors
    var bump by remember { mutableLongStateOf(0L) }
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(700); bump = System.nanoTime() }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        KittieSegmented(
            options = listOf("Türkçe", "English"),
            selected = if (language == "en") 1 else 0,
            onSelect = { onLanguage(if (it == 1) "en" else "tr") },
            modifier = Modifier.width(220.dp).dropIn(0)
        )
        Spacer(Modifier.weight(0.5f))
        SpeechBubble(
            stringResource(if (tapped) R.string.ui_onb_cat_tap_reply else R.string.ui_onb_cat_hello),
            Modifier.zIndex(1f).dropIn(2),
            tailFraction = 0.5f,
            textAlign = TextAlign.Center
        )
        Box(contentAlignment = Alignment.Center) {
            StageLight(Modifier.matchParentSize(), c.butter)
            LivingCat(
                state = CatState.EXCITED,
                hunger = 100,
                size = 230.dp,
                bumpKey = bump,
                onTap = {
                    tapped = true
                    bump = System.nanoTime()
                    onPurr()
                },
                modifier = Modifier.dropIn(1)
            )
        }
        Spacer(Modifier.height(10.dp))
        BouncyTitle(stringResource(R.string.app_name), MaterialTheme.typography.displayMedium, c.ink, startDelayMs = 350)
        Text(
            stringResource(R.string.ui_onb_tagline), style = MaterialTheme.typography.bodyLarge, color = c.inkSoft,
            textAlign = TextAlign.Center, modifier = Modifier.dropIn(4)
        )
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun NamePage(name: String, onName: (String) -> Unit, onSkip: () -> Unit) {
    val c = Kittie.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 20.dp, bottom = 12.dp)
    ) {
        ColumnTitle(stringResource(R.string.ui_onb_name_title), stringResource(R.string.ui_onb_name_body))
        Spacer(Modifier.height(24.dp))
        KittieTextField(name, onName, Modifier.fillMaxWidth().dropIn(3), placeholder = stringResource(R.string.ui_onb_name_hint))
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.ui_skip),
            style = MaterialTheme.typography.labelLarge,
            color = c.inkSoft,
            modifier = Modifier
                .clickable(onClick = onSkip)
                .padding(vertical = 8.dp, horizontal = 4.dp)
                .dropIn(4)
        )
        Spacer(Modifier.height(20.dp))
        // The cat reacts live: it waits, then greets you by name (and hops) once you pause typing.
        var greetName by remember { mutableStateOf(name.trim()) }
        var bump by remember { mutableLongStateOf(0L) }
        LaunchedEffect(name) {
            delay(450)
            val n = name.trim()
            if (n != greetName) {
                greetName = n
                if (n.isNotEmpty()) bump = System.nanoTime()
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            SpeechBubble(
                if (greetName.isEmpty()) stringResource(R.string.ui_onb_name_wait)
                else stringResource(R.string.ui_onb_name_greet, greetName),
                Modifier.zIndex(1f).padding(end = 24.dp).dropIn(4),
                tailFraction = 0.72f
            )
            LivingCat(CatState.HAPPY, 90, size = 155.dp, bumpKey = bump, modifier = Modifier.dropIn(4))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatAdoptPage(
    language: String,
    selectedCoat: CatCoat,
    onSelectCoat: (CatCoat) -> Unit,
    name: String,
    onName: (String) -> Unit
) {
    val c = Kittie.colors
    val suggestions = remember(language) {
        if (language == "en") listOf("Mochi", "Luna", "Milo", "Cleo", "Oliver", "Pumpkin")
        else listOf("Mochi", "Pamuk", "Tarçın", "Zeytin", "Fıstık", "Boncuk")
    }
    var bump by remember { mutableLongStateOf(0L) }
    LaunchedEffect(name, selectedCoat) {
        if (name.isNotBlank() || selectedCoat != CatCoat.ORANGE) bump = System.nanoTime()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 16.dp, bottom = 12.dp)
    ) {
        ColumnTitle(stringResource(R.string.ui_onb_cat_title), stringResource(R.string.ui_onb_cat_body))
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            LivingCat(CatState.HAPPY, 100, size = 160.dp, bumpKey = bump, modifier = Modifier.dropIn(3))
        }
        // Coat adoption selector — all 5 coats live previewed!
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).dropIn(3),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            CatCoat.entries.forEach { coat ->
                CoatFace(coat, coat == selectedCoat) { onSelectCoat(coat) }
            }
        }
        Spacer(Modifier.height(8.dp))
        KittieTextField(name, onName, Modifier.fillMaxWidth().dropIn(4), placeholder = stringResource(R.string.ui_default_cat_name))
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.dropIn(5)) {
            suggestions.forEach { s ->
                val sel = s == name
                val interaction = remember { MutableInteractionSource() }
                Text(
                    s, style = MaterialTheme.typography.titleSmall, color = if (sel) c.onAccent else c.ink,
                    modifier = Modifier
                        .squishable(interaction)
                        .clip(CircleShape)
                        .background(if (sel) c.tangerine else c.card)
                        .border(2.dp, c.line, CircleShape)
                        .clickable(interaction, null) { onName(s) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

/**
 * Coat picker chip showing the real face of that coat (cropped from the art), not a flat swatch.
 * The chosen one lifts on a jelly spring and gets a tangerine ring.
 */
@Composable
private fun CoatFace(coat: CatCoat, selected: Boolean, onClick: () -> Unit) {
    val c = Kittie.colors
    val lift by animateFloatAsState(if (selected) 1f else 0f, Motion.jelly(), label = "coatLift")
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(52.dp)
            .graphicsLayer {
                translationY = -lift * 6.dp.toPx()
                val s = 1f + 0.08f * lift
                scaleX = s; scaleY = s
            }
            .squishable(interaction)
            .clip(CircleShape)
            .background(if (selected) c.butter else c.paperDeep)
            .clickable(interaction, null, role = Role.RadioButton) { onClick() }
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painterResource(coatDrawable(R.drawable.cat_happy, coat)),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.6f, 0.31f)
                    scaleX = 1.8f; scaleY = 1.8f
                    translationX = (0.5f - 0.6f) * size.width
                    translationY = (0.5f - 0.31f) * size.height
                }
        )
        Box(
            Modifier
                .matchParentSize()
                .border(if (selected) 3.5.dp else 2.dp, if (selected) c.tangerine else c.line, CircleShape)
        )
    }
}

@Composable
private fun GoalPage(goal: Int, onGoal: (Int) -> Unit) {
    val c = Kittie.colors
    val estimatedGold = goal / EconomyConfig.STEPS_PER_COIN + EconomyConfig.DAILY_GOAL_GOLD_REWARD
    // The coin flips whenever the estimate changes, tying the slider to the reward.
    val coinSpin = remember { Animatable(0f) }
    LaunchedEffect(estimatedGold) {
        coinSpin.snapTo(0f)
        coinSpin.animateTo(360f, tween(560, easing = Motion.EmphasizedDecelerate))
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 20.dp, bottom = 12.dp)
    ) {
        ColumnTitle(stringResource(R.string.ui_onb_goal_title), stringResource(R.string.ui_onb_goal_body))
        Spacer(Modifier.height(22.dp))
        StickerSurface(Modifier.fillMaxWidth().dropIn(3), contentPadding = PaddingValues(20.dp)) {
            GoalPicker(goal, onGoal)
        }
        Spacer(Modifier.height(14.dp))
        StickerSurface(
            Modifier.fillMaxWidth().dropIn(4),
            color = c.butter,
            corner = 20.dp,
            elevation = 4.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoinIcon(size = 30.dp, spin = coinSpin.value)
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(R.string.ui_onb_goal_preview, estimatedGold),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.onAccent
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.ui_onb_goal_hint), style = MaterialTheme.typography.bodySmall, color = c.inkSoft,
            modifier = Modifier.dropIn(5)
        )
    }
}

@Composable
private fun PermissionPage() {
    val c = Kittie.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 20.dp, bottom = 12.dp)
    ) {
        ColumnTitle(stringResource(R.string.ui_onb_perm_title), stringResource(R.string.ui_onb_perm_body))
        Spacer(Modifier.height(22.dp))
        PermRow(Icons.AutoMirrored.Rounded.DirectionsWalk, c.tangerine, stringResource(R.string.ui_onb_perm_steps), stringResource(R.string.ui_onb_perm_steps_body), 3)
        Spacer(Modifier.height(12.dp))
        PermRow(Icons.Rounded.Notifications, c.teal, stringResource(R.string.ui_onb_perm_notif), stringResource(R.string.ui_onb_perm_notif_body), 4)
        Spacer(Modifier.height(12.dp))
        PermRow(Icons.Rounded.Favorite, c.blush, stringResource(R.string.ui_onb_perm_privacy), stringResource(R.string.ui_onb_perm_privacy_body), 5)
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            LivingCat(CatState.HAPPY, 100, size = 150.dp, hearts = false, poseRes = R.drawable.cat_sleep, modifier = Modifier.dropIn(6))
        }
    }
}

@Composable
private fun PermRow(icon: ImageVector, tint: Color, title: String, body: String, index: Int) {
    val c = Kittie.colors
    StickerSurface(Modifier.fillMaxWidth().dropIn(index), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(tint).border(2.dp, c.line, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = c.onAccent) }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink)
                Text(body, style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
            }
        }
    }
}
