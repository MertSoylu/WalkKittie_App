package com.mert.paticat.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Widgets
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.MainActivity
import com.mert.paticat.R
import com.mert.paticat.data.local.preferences.DistanceUnit
import com.mert.paticat.data.local.preferences.ThemeMode
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieDialog
import com.mert.paticat.ui.designsystem.KittieIconButton
import com.mert.paticat.ui.designsystem.KittieSegmented
import com.mert.paticat.ui.designsystem.KittieSwitch
import com.mert.paticat.ui.designsystem.PaperBackground
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.enamel
import com.mert.paticat.ui.designsystem.squishable
import com.mert.paticat.ui.designsystem.TextInputDialog
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.rememberNumberFormat
import com.mert.paticat.ui.screens.common.GoalPicker
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.widget.WidgetPinHelper

private enum class EditField { USER, CAT, GOAL }

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onResetDone: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val context = LocalContext.current
    val fmt = rememberNumberFormat()
    var editing by rememberSaveable { mutableStateOf<EditField?>(null) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var askedStepPerm by rememberSaveable { mutableStateOf(false) }
    var askedNotifPerm by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshSystemStatus()
        onPauseOrDispose {}
    }

    val stepPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        askedStepPerm = true
        viewModel.refreshSystemStatus()
        if (granted) viewModel.setStepTracking(true)
    }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        askedNotifPerm = true
        viewModel.refreshSystemStatus()
        if (granted) viewModel.setNotifications(true)
    }

    val mainActivity = context as? MainActivity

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
                KittieIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), onBack, size = 48.dp)
                Spacer(Modifier.width(14.dp))
                Text(stringResource(R.string.ui_settings_title), style = MaterialTheme.typography.headlineLarge, color = c.ink)
            }
            Spacer(Modifier.height(20.dp))

            Group(stringResource(R.string.ui_settings_profile), 1) {
                NavRow(Icons.Rounded.Person, c.sky, stringResource(R.string.ui_settings_your_name), s.userName.ifBlank { "—" }) { editing = EditField.USER }
                Divider()
                NavRow(Icons.Rounded.Pets, c.tangerine, stringResource(R.string.ui_settings_cat_name), s.catName) { editing = EditField.CAT }
            }

            Group(stringResource(R.string.ui_settings_goal), 2) {
                NavRow(Icons.Rounded.Flag, c.butter, stringResource(R.string.ui_settings_daily_goal), stringResource(R.string.ui_steps_value, fmt.format(s.stepGoal))) { editing = EditField.GOAL }
            }

            Group(stringResource(R.string.ui_settings_look), 3) {
                // 3-way Theme Mode (System / Light / Dark)
                Column(Modifier.padding(vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RowIcon(Icons.Rounded.DarkMode, c.sky)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.ui_settings_theme), style = MaterialTheme.typography.titleMedium, color = c.ink)
                    }
                    Spacer(Modifier.height(10.dp))
                    KittieSegmented(
                        options = listOf(
                            stringResource(R.string.ui_theme_system),
                            stringResource(R.string.ui_theme_light),
                            stringResource(R.string.ui_theme_dark)
                        ),
                        selected = s.themeMode.ordinal,
                        onSelect = { viewModel.setThemeMode(ThemeMode.entries[it]) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Divider()
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(Icons.Rounded.Language, c.teal)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.ui_settings_language), style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
                    KittieSegmented(
                        options = listOf("TR", "EN"),
                        selected = if (s.language == "en") 1 else 0,
                        onSelect = { viewModel.setLanguage(if (it == 1) "en" else "tr") },
                        modifier = Modifier.width(120.dp),
                        height = 44.dp
                    )
                }
                Divider()
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(Icons.Rounded.Straighten, c.mint)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.ui_settings_units), style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
                    KittieSegmented(
                        options = listOf(stringResource(R.string.ui_unit_km), stringResource(R.string.ui_unit_mi)),
                        selected = s.distanceUnit.ordinal,
                        onSelect = { viewModel.setDistanceUnit(DistanceUnit.entries[it]) },
                        modifier = Modifier.width(120.dp),
                        height = 44.dp
                    )
                }
                Divider()
                SwitchRow(Icons.AutoMirrored.Rounded.VolumeUp, c.butter, stringResource(R.string.ui_settings_sound), s.soundEnabled, viewModel::setSoundEnabled)
                Divider()
                SwitchRow(Icons.Rounded.Vibration, c.blush, stringResource(R.string.ui_settings_haptics), s.hapticsEnabled, viewModel::setHapticsEnabled)
            }

            Group(stringResource(R.string.ui_settings_tracking), 4) {
                SwitchRow(
                    Icons.AutoMirrored.Rounded.DirectionsWalk,
                    c.tangerine,
                    stringResource(R.string.ui_settings_step_tracking),
                    s.effectiveStepTracking
                ) { turnOn ->
                    if (!turnOn) {
                        viewModel.setStepTracking(false)
                    } else if (!s.hasStepSensor) {
                        Toast.makeText(context, context.getString(R.string.ui_no_sensor_body), Toast.LENGTH_SHORT).show()
                    } else if (s.hasStepPermission) {
                        viewModel.setStepTracking(true)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !askedStepPerm) {
                        stepPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    } else {
                        openAppSettings(context)
                    }
                }
                Divider()
                SwitchRow(
                    Icons.Rounded.Notifications,
                    c.blush,
                    stringResource(R.string.ui_settings_notifications),
                    s.effectiveNotifications
                ) { turnOn ->
                    if (!turnOn) {
                        viewModel.setNotifications(false)
                    } else if (s.hasNotificationPermission) {
                        viewModel.setNotifications(true)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedNotifPerm) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openNotificationSettings(context)
                    }
                }
                Divider()
                SwitchRow(
                    Icons.Rounded.Bedtime,
                    c.sky,
                    stringResource(R.string.ui_settings_quiet_hours),
                    s.quietHoursEnabled,
                    viewModel::setQuietHours
                )
                Divider()
                SubNavRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    tint = if (s.batteryUnrestricted) c.mint else c.butter,
                    label = stringResource(R.string.ui_settings_battery),
                    subtitle = stringResource(if (s.batteryUnrestricted) R.string.ui_settings_battery_ok else R.string.ui_settings_battery_warn),
                    onClick = { openBatterySettings(context) }
                )
                Divider()
                SubNavRow(
                    icon = Icons.Rounded.Widgets,
                    tint = c.teal,
                    label = stringResource(R.string.ui_settings_widget),
                    subtitle = stringResource(R.string.ui_settings_widget_body),
                    onClick = {
                        val supported = WidgetPinHelper.requestPin(context)
                        Toast.makeText(
                            context,
                            context.getString(if (supported) R.string.widget_added_toast else R.string.widget_unsupported_toast),
                            Toast.LENGTH_LONG
                        ).show()
                        viewModel.markWidgetAdded()
                    }
                )
            }

            Group(stringResource(R.string.ui_settings_about), 5) {
                NavRow(Icons.Rounded.PrivacyTip, c.sky, stringResource(R.string.ui_settings_privacy), "") { showPrivacy = true }
                Divider()
                NavRow(Icons.Rounded.Star, c.butter, stringResource(R.string.ui_settings_rate), "") {
                    val pkg = context.packageName
                    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
                    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                    runCatching { context.startActivity(market) }.onFailure { runCatching { context.startActivity(web) } }
                }
            }

            // Separated Danger Zone to prevent accidental taps
            Group(stringResource(R.string.ui_settings_danger), 6) {
                NavRow(Icons.Rounded.DeleteForever, c.blush, stringResource(R.string.ui_settings_reset), "") {
                    confirmReset = true
                }
            }

            Text(
                stringResource(R.string.ui_settings_version, s.appVersion),
                style = MaterialTheme.typography.bodySmall, color = c.inkFaint, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    when (editing) {
        EditField.USER -> TextInputDialog(
            title = stringResource(R.string.ui_settings_your_name),
            initial = s.userName,
            onDismiss = { editing = null },
            onConfirm = { viewModel.setUserName(it); editing = null },
            allowEmpty = true
        )
        EditField.CAT -> TextInputDialog(
            title = stringResource(R.string.ui_settings_cat_name),
            initial = s.catName,
            onDismiss = { editing = null },
            onConfirm = { viewModel.setCatName(it); editing = null }
        )
        EditField.GOAL -> KittieDialog(onDismiss = { editing = null }) {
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

    if (showPrivacy) {
        KittieDialog(title = stringResource(R.string.ui_settings_privacy), onDismiss = { showPrivacy = false }) {
            val sections = listOf(
                R.string.privacy_t1 to R.string.privacy_b1, R.string.privacy_t2 to R.string.privacy_b2,
                R.string.privacy_t3 to R.string.privacy_b3, R.string.privacy_t4 to R.string.privacy_b4,
                R.string.privacy_t5 to R.string.privacy_b5, R.string.privacy_t6 to R.string.privacy_b6,
                R.string.privacy_t7 to R.string.privacy_b7, R.string.privacy_t8 to R.string.privacy_b8,
            )
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(stringResource(R.string.privacy_updated), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                sections.forEach { (title, body) ->
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = c.ink)
                    Spacer(Modifier.height(2.dp))
                    Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
                }
            }
            Spacer(Modifier.height(16.dp))
            KittieButton(stringResource(R.string.ui_ok), { showPrivacy = false }, Modifier.fillMaxWidth(), size = ButtonSize.Medium)
        }
    }

    if (confirmReset) {
        KittieDialog(onDismiss = { confirmReset = false }) {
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

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    runCatching { context.startActivity(intent) }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    runCatching { context.startActivity(intent) }.onFailure { openAppSettings(context) }
}

private fun openBatterySettings(context: Context) {
    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    runCatching { context.startActivity(intent) }.onFailure { openAppSettings(context) }
}

@Composable
private fun Group(title: String, index: Int, content: @Composable ColumnScope.() -> Unit) {
    val c = Kittie.colors
    Column(Modifier.dropIn(index)) {
        Text(title.uppercase(LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelMedium, color = c.inkSoft, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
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
        Modifier.size(36.dp).clip(CircleShape).enamel(tint, 18.dp).border(2.dp, c.line, CircleShape),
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
            .squishable(interaction, 0.974f)
            .clickable(interaction, null, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(icon, tint)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
        if (value.isNotBlank()) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = c.inkSoft, maxLines = 1)
            Spacer(Modifier.width(4.dp))
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.inkFaint)
    }
}

@Composable
private fun SubNavRow(icon: ImageVector, tint: Color, label: String, subtitle: String, onClick: () -> Unit) {
    val c = Kittie.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .squishable(interaction, 0.974f)
            .clickable(interaction, null, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(icon, tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.inkFaint)
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, tint: Color, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Kittie.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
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
