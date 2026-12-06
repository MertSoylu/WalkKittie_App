package com.mert.paticat.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieDialog
import com.mert.paticat.ui.designsystem.KittieIconButton
import com.mert.paticat.ui.designsystem.KittieSegmented
import com.mert.paticat.ui.designsystem.KittieSwitch
import com.mert.paticat.ui.designsystem.PaperBackground
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.TextInputDialog
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.rememberNumberFormat
import com.mert.paticat.ui.screens.common.GoalPicker
import com.mert.paticat.ui.theme.Kittie

private enum class EditField { USER, CAT, WEIGHT, GOAL }

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onResetDone: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val fmt = rememberNumberFormat()
    var editing by rememberSaveable { mutableStateOf<EditField?>(null) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        PaperBackground()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.dropIn(0)) {
                KittieIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), onBack, size = 44.dp)
                Spacer(Modifier.width(14.dp))
                Text(stringResource(R.string.ui_settings_title), style = MaterialTheme.typography.headlineLarge, color = c.ink)
            }
            Spacer(Modifier.height(20.dp))

            Group(stringResource(R.string.ui_settings_profile), 1) {
                NavRow(Icons.Rounded.Person, c.sky, stringResource(R.string.ui_settings_your_name), s.userName.ifBlank { "—" }) { editing = EditField.USER }
                Divider()
                NavRow(Icons.Rounded.Pets, c.tangerine, stringResource(R.string.ui_settings_cat_name), s.catName) { editing = EditField.CAT }
                Divider()
                NavRow(Icons.Rounded.MonitorWeight, c.mint, stringResource(R.string.ui_settings_weight), stringResource(R.string.ui_kg_value, s.weightKg.toInt())) { editing = EditField.WEIGHT }
            }
            Group(stringResource(R.string.ui_settings_goal), 2) {
                NavRow(Icons.Rounded.Flag, c.butter, stringResource(R.string.ui_settings_daily_goal), stringResource(R.string.ui_steps_value, fmt.format(s.stepGoal))) { editing = EditField.GOAL }
            }
            Group(stringResource(R.string.ui_settings_look), 3) {
                SwitchRow(Icons.Rounded.DarkMode, c.sky, stringResource(R.string.ui_settings_dark), s.isDarkMode, viewModel::setDarkMode)
                Divider()
                Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(Icons.Rounded.Language, c.teal)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.ui_settings_language), style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
                    KittieSegmented(
                        options = listOf("TR", "EN"),
                        selected = if (s.language == "en") 1 else 0,
                        onSelect = { viewModel.setLanguage(if (it == 1) "en" else "tr") },
                        modifier = Modifier.width(120.dp),
                        height = 38.dp
                    )
                }
            }
            Group(stringResource(R.string.ui_settings_tracking), 4) {
                SwitchRow(Icons.AutoMirrored.Rounded.DirectionsWalk, c.tangerine, stringResource(R.string.ui_settings_step_tracking), s.stepTrackingEnabled, viewModel::setStepTracking)
                Divider()
                SwitchRow(Icons.Rounded.Notifications, c.blush, stringResource(R.string.ui_settings_notifications), s.notificationsEnabled, viewModel::setNotifications)
            }

            Spacer(Modifier.height(8.dp))
            KittieButton(
                stringResource(R.string.ui_settings_reset), { confirmReset = true },
                Modifier.fillMaxWidth().dropIn(5), color = c.blush, icon = Icons.Rounded.DeleteForever, size = ButtonSize.Medium
            )
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.ui_settings_version, s.appVersion),
                style = MaterialTheme.typography.bodySmall, color = c.inkFaint, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    when (editing) {
        EditField.USER -> TextInputDialog(stringResource(R.string.ui_settings_your_name), s.userName, { editing = null }, { viewModel.setUserName(it); editing = null })
        EditField.CAT -> TextInputDialog(stringResource(R.string.ui_settings_cat_name), s.catName, { editing = null }, { viewModel.setCatName(it); editing = null })
        EditField.WEIGHT -> TextInputDialog(
            stringResource(R.string.ui_settings_weight), s.weightKg.toInt().toString(), { editing = null },
            { v -> v.toFloatOrNull()?.takeIf { it in 25f..300f }?.let(viewModel::setWeight); editing = null },
            numeric = true, maxLength = 5
        )
        EditField.GOAL -> KittieDialog({ editing = null }) {
            var goal by remember { mutableStateOf(s.stepGoal) }
            Text(stringResource(R.string.ui_settings_daily_goal), style = MaterialTheme.typography.headlineSmall, color = c.ink)
            Spacer(Modifier.height(12.dp))
            GoalPicker(goal, { goal = it })
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KittieButton(stringResource(R.string.ui_cancel), { editing = null }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(stringResource(R.string.ui_save), { viewModel.setStepGoal(goal); editing = null }, Modifier.weight(1f), size = ButtonSize.Medium)
            }
        }
        null -> Unit
    }

    if (confirmReset) {
        KittieDialog({ confirmReset = false }) {
            Text(stringResource(R.string.ui_reset_title), style = MaterialTheme.typography.headlineSmall, color = c.ink)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.ui_reset_body), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KittieButton(stringResource(R.string.ui_cancel), { confirmReset = false }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(
                    stringResource(R.string.ui_reset_confirm),
                    { confirmReset = false; viewModel.resetAllData(onResetDone) },
                    Modifier.weight(1f), color = c.blush, size = ButtonSize.Medium
                )
            }
        }
    }
}

@Composable
private fun Group(title: String, index: Int, content: @Composable ColumnScope.() -> Unit) {
    val c = Kittie.colors
    Column(Modifier.dropIn(index)) {
        Text(title.uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelMedium, color = c.inkSoft, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
        StickerSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            Column(content = content)
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun RowIcon(icon: ImageVector, tint: Color) {
    val c = Kittie.colors
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(tint).border(2.dp, c.line, CircleShape),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(19.dp)) }
}

@Composable
private fun NavRow(icon: ImageVector, tint: Color, label: String, value: String, onClick: () -> Unit) {
    val c = Kittie.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(interaction, null, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(icon, tint)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = c.inkSoft, maxLines = 1)
        Icon(Icons.Rounded.ChevronRight, null, tint = c.inkFaint)
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, tint: Color, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Kittie.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        RowIcon(icon, tint)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
        KittieSwitch(checked, onChange)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.5.dp).background(Kittie.colors.paperDeep))
}
