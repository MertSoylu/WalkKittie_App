package com.mert.paticat.ui.designsystem

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.mert.paticat.R
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import kotlinx.coroutines.delay

/** Transient sticker toast that drops from the top and bounces. Auto-hides. */
data class ToastData(val id: Long, val text: String, val icon: ImageVector? = null, val color: Color? = null)

@Composable
fun KittieToastHost(toast: ToastData?, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    var visible by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf(toast) }
    LaunchedEffect(toast?.id) {
        if (toast == null) {
            visible = false
            return@LaunchedEffect
        }
        current = toast
        visible = true
        delay(2100)
        visible = false
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(Motion.slide) { -it * 2 } + scaleIn(Motion.pop(), 0.7f) + fadeIn(),
        exit = slideOutVertically(Motion.fade(220)) { -it * 2 } + fadeOut(Motion.fade(200)),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        val t = current ?: return@AnimatedVisibility
        StickerSurface(color = t.color ?: c.butter, corner = 22.dp, elevation = 4.dp, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.icon != null) {
                    Icon(t.icon, null, tint = c.onAccent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(t.text, style = MaterialTheme.typography.titleSmall, color = c.onAccent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KittieSheet(
    onDismiss: () -> Unit,
    sheetState: SheetState,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Kittie.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.paper,
        contentColor = c.ink,
        scrimColor = c.shadow.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 44.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(c.inkFaint)
            )
        },
        content = content
    )
}

/** Sticker dialog shell with optional [title] header and pop-in animation. */
@Composable
fun KittieDialog(
    onDismiss: () -> Unit,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = Kittie.colors
    Dialog(onDismissRequest = onDismiss) {
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        AnimatedVisibility(shown, enter = scaleIn(Motion.pop(), 0.8f) + fadeIn(Motion.fade(160))) {
            StickerSurface(color = c.paper, corner = 30.dp, elevation = 6.dp, contentPadding = PaddingValues(22.dp)) {
                Column {
                    if (!title.isNullOrBlank()) {
                        Text(title, style = MaterialTheme.typography.headlineSmall, color = c.ink)
                        Spacer(Modifier.height(10.dp))
                    }
                    content()
                }
            }
        }
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    numeric: Boolean = false,
    allowEmpty: Boolean = false,
    maxLength: Int = 20,
    validator: ((String) -> String?)? = null,
) {
    val c = Kittie.colors
    var value by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
    KittieDialog(onDismiss = onDismiss) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = c.ink)
        Spacer(Modifier.height(16.dp))
        KittieTextField(
            value = value,
            onValueChange = { v ->
                error = null
                value = (if (numeric) v.filter { it.isDigit() || it == '.' || it == ',' } else v).take(maxLength)
            },
            numeric = numeric,
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = c.blush)
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KittieButton(stringResource(R.string.ui_cancel), onDismiss, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
            KittieButton(
                stringResource(R.string.ui_save),
                onClick = {
                    val cleaned = value.trim().let { if (numeric) it.replace(',', '.') else it }
                    val err = validator?.invoke(cleaned)
                    if (err != null) {
                        error = err
                    } else {
                        onConfirm(cleaned)
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = allowEmpty || value.isNotBlank(),
                size = ButtonSize.Medium
            )
        }
    }
}

@Composable
fun KittieTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    numeric: Boolean = false,
) {
    val c = Kittie.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.titleLarge, color = c.inkFaint) },
        textStyle = MaterialTheme.typography.titleLarge.copy(color = c.ink),
        shape = RoundedCornerShape(20.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.tangerine,
            unfocusedBorderColor = c.line,
            focusedContainerColor = c.card,
            unfocusedContainerColor = c.card,
            cursorColor = c.tangerine,
        ),
        modifier = modifier.border(0.dp, Color.Transparent)
    )
}
