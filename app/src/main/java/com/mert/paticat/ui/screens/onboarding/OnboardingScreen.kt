package com.mert.paticat.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieSegmented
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
        PaperBackground(parallax = page * 0.35f)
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
                        0 -> WelcomePage(ui.language, viewModel::setLanguage)
                        1 -> NamePage(userName) { userName = it.take(20) }
                        2 -> CatNamePage(catName, { catName = it.take(16) })
                        3 -> GoalPage(goal) { goal = it }
                        else -> PermissionPage()
                    }
                }
            }
            val canContinue = when (page) {
                1 -> userName.isNotBlank()
                else -> true
            }
            KittieButton(
                text = stringResource(
                    when (page) {
                        0 -> R.string.ui_onb_start
                        PAGES - 1 -> R.string.ui_onb_finish
                        else -> R.string.ui_continue
                    }
                ),
                onClick = { if (page == PAGES - 1) finish() else go(page + 1) },
                enabled = canContinue && !ui.isSaving,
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
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        val backAlpha by animateFloatAsState(if (page > 0) 1f else 0f, Motion.fade(), label = "back")
        val interaction = remember { MutableInteractionSource() }
        Box(
            Modifier
                .size(40.dp)
                .graphicsLayer { alpha = backAlpha }
                .squishable(interaction)
                .clip(CircleShape)
                .clickable(interaction, null, enabled = page > 0, onClick = onBack),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), tint = c.ink) }
        Spacer(Modifier.weight(1f))
        // paw-dot progress: the active dot stretches into a pill
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(PAGES) { i ->
                val w by androidx.compose.animation.core.animateDpAsState(if (i == page) 28.dp else 10.dp, Motion.jelly(), label = "dot")
                val color = androidx.compose.animation.animateColorAsState(
                    if (i <= page) c.tangerine else c.paperDeep, Motion.fade(), label = "dotc"
                ).value
                Box(Modifier.size(width = w, height = 10.dp).clip(CircleShape).background(color).border(1.5.dp, c.line, CircleShape))
            }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(40.dp))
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
private fun WelcomePage(language: String, onLanguage: (String) -> Unit) {
    val c = Kittie.colors
    var bump by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(700); bump = System.nanoTime() }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        KittieSegmented(
            options = listOf("Türkçe", "English"),
            selected = if (language == "en") 1 else 0,
            onSelect = { onLanguage(if (it == 1) "en" else "tr") },
            modifier = Modifier.width(220.dp).dropIn(0)
        )
        Spacer(Modifier.weight(0.6f))
        SpeechBubble(stringResource(R.string.ui_onb_cat_hello), Modifier.dropIn(2), tailFraction = 0.5f, textAlign = TextAlign.Center)
        LivingCat(CatState.EXCITED, 100, size = 240.dp, bumpKey = bump, onTap = {}, modifier = Modifier.dropIn(1))
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium, color = c.ink,
            modifier = Modifier.dropIn(3)
        )
        Text(
            stringResource(R.string.ui_onb_tagline), style = MaterialTheme.typography.bodyLarge, color = c.inkSoft,
            textAlign = TextAlign.Center, modifier = Modifier.dropIn(4)
        )
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun NamePage(name: String, onName: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        ColumnTitle(stringResource(R.string.ui_onb_name_title), stringResource(R.string.ui_onb_name_body))
        Spacer(Modifier.height(24.dp))
        KittieTextField(name, onName, Modifier.fillMaxWidth().dropIn(3), placeholder = stringResource(R.string.ui_onb_name_hint))
        Spacer(Modifier.weight(1f))
        Image(
            painterResource(R.drawable.cat_happy), null,
            modifier = Modifier.size(150.dp).align(Alignment.End).dropIn(4).graphicsLayer { rotationZ = -6f }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatNamePage(name: String, onName: (String) -> Unit) {
    val c = Kittie.colors
    val suggestions = listOf("Mochi", "Pamuk", "Tarçın", "Zeytin", "Fıstık", "Boncuk")
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        ColumnTitle(stringResource(R.string.ui_onb_cat_title), stringResource(R.string.ui_onb_cat_body))
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            var bump by remember { mutableStateOf(0L) }
            LaunchedEffect(name) { if (name.isNotBlank()) bump = System.nanoTime() }
            LivingCat(CatState.HAPPY, 100, size = 170.dp, bumpKey = bump, modifier = Modifier.dropIn(3))
        }
        KittieTextField(name, onName, Modifier.fillMaxWidth().dropIn(4), placeholder = stringResource(R.string.ui_default_cat_name))
        Spacer(Modifier.height(14.dp))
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
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun GoalPage(goal: Int, onGoal: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        ColumnTitle(stringResource(R.string.ui_onb_goal_title), stringResource(R.string.ui_onb_goal_body))
        Spacer(Modifier.height(28.dp))
        StickerSurface(Modifier.fillMaxWidth().dropIn(3), contentPadding = PaddingValues(20.dp)) {
            GoalPicker(goal, onGoal)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.ui_onb_goal_hint), style = MaterialTheme.typography.bodySmall, color = Kittie.colors.inkSoft,
            modifier = Modifier.dropIn(4)
        )
    }
}

@Composable
private fun PermissionPage() {
    val c = Kittie.colors
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        ColumnTitle(stringResource(R.string.ui_onb_perm_title), stringResource(R.string.ui_onb_perm_body))
        Spacer(Modifier.height(24.dp))
        PermRow(Icons.AutoMirrored.Rounded.DirectionsWalk, c.tangerine, stringResource(R.string.ui_onb_perm_steps), stringResource(R.string.ui_onb_perm_steps_body), 3)
        Spacer(Modifier.height(12.dp))
        PermRow(Icons.Rounded.Notifications, c.teal, stringResource(R.string.ui_onb_perm_notif), stringResource(R.string.ui_onb_perm_notif_body), 4)
        Spacer(Modifier.height(12.dp))
        PermRow(Icons.Rounded.Favorite, c.blush, stringResource(R.string.ui_onb_perm_privacy), stringResource(R.string.ui_onb_perm_privacy_body), 5)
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
