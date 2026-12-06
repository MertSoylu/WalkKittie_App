package com.mert.paticat.ui.designsystem

import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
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
        if (toast == null) return@LaunchedEffect
        current = toast
        visible = true
        delay(1900)
        visible = false
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(Motion.slide) { -it * 2 } + scaleIn(Motion.pop(), 0.7f) + fadeIn(),
        exit = slideOutVertically(Motion.fade(220)) { -it * 2 } + fadeOut(Motion.fade(200)),
        modifier = modifier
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
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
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

/** Sticker dialog shell with a pop-in. */
@Composable
fun KittieDialog(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = Kittie.colors
    Dialog(onDismissRequest = onDismiss) {
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        AnimatedVisibility(shown, enter = scaleIn(Motion.pop(), 0.8f) + fadeIn(Motion.fade(160))) {
            StickerSurface(color = c.paper, corner = 30.dp, elevation = 6.dp, contentPadding = PaddingValues(22.dp)) {
                Column(content = content)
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
    maxLength: Int = 20,
) {
    val c = Kittie.colors
    var value by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
    KittieDialog(onDismiss) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = c.ink)
        Spacer(Modifier.height(16.dp))
        KittieTextField(
            value = value,
            onValueChange = { v -> value = (if (numeric) v.filter { it.isDigit() || it == '.' } else v).take(maxLength) },
            numeric = numeric,
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KittieButton(stringResource(R.string.ui_cancel), onDismiss, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
            KittieButton(stringResource(R.string.ui_save), { onConfirm(value.trim()) }, Modifier.weight(1f), enabled = value.isNotBlank(), size = ButtonSize.Medium)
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

/** Native ad in a sticker frame. The AdMob view binding is unchanged from the previous release. */
@Composable
fun NativeAdCard(nativeAd: NativeAd?, modifier: Modifier = Modifier) {
    if (nativeAd == null) return
    val c = Kittie.colors
    val textColor = c.ink.toArgb()
    val secondary = c.inkSoft.toArgb()
    val cta = c.tangerine.toArgb()
    val ctaText = c.onAccent.toArgb()
    val surface = c.card.toArgb()
    StickerSurface(modifier.fillMaxWidth(), corner = 26.dp, contentPadding = PaddingValues(12.dp)) {
        Column {
            KittieTag(stringResource(R.string.ui_ad_label), color = c.paperDeep)
            Spacer(Modifier.height(8.dp))
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.ad_unified_home, null) as NativeAdView).also {
                        populateNativeAdView(nativeAd, it, textColor, secondary, cta, ctaText, surface)
                    }
                },
                update = { populateNativeAdView(nativeAd, it, textColor, secondary, cta, ctaText, surface) }
            )
        }
    }
}

private fun populateNativeAdView(
    nativeAd: NativeAd, adView: NativeAdView,
    textColor: Int, secondaryTextColor: Int, ctaColor: Int, ctaTextColor: Int, surfaceColor: Int,
) {
    adView.setBackgroundColor(surfaceColor)
    adView.mediaView = adView.findViewById(R.id.ad_media)
    adView.headlineView = adView.findViewById(R.id.ad_headline)
    adView.bodyView = adView.findViewById(R.id.ad_body)
    adView.callToActionView = adView.findViewById(R.id.ad_call_to_action)
    adView.iconView = adView.findViewById(R.id.ad_app_icon)
    adView.starRatingView = adView.findViewById(R.id.ad_stars)
    adView.advertiserView = adView.findViewById(R.id.ad_advertiser)

    (adView.headlineView as TextView).apply { text = nativeAd.headline; setTextColor(textColor) }
    nativeAd.mediaContent?.let { adView.mediaView?.setMediaContent(it) }

    if (nativeAd.body == null) adView.bodyView?.visibility = View.INVISIBLE
    else {
        adView.bodyView?.visibility = View.VISIBLE
        (adView.bodyView as TextView).apply { text = nativeAd.body; setTextColor(secondaryTextColor) }
    }
    if (nativeAd.callToAction == null) adView.callToActionView?.visibility = View.INVISIBLE
    else {
        adView.callToActionView?.visibility = View.VISIBLE
        (adView.callToActionView as Button).apply {
            text = nativeAd.callToAction; setTextColor(ctaTextColor); setBackgroundColor(ctaColor)
        }
    }
    if (nativeAd.icon == null) adView.iconView?.visibility = View.GONE
    else {
        (adView.iconView as ImageView).setImageDrawable(nativeAd.icon?.drawable)
        adView.iconView?.visibility = View.VISIBLE
    }
    if (nativeAd.advertiser == null) adView.advertiserView?.visibility = View.INVISIBLE
    else {
        (adView.advertiserView as TextView).apply { text = nativeAd.advertiser; setTextColor(secondaryTextColor) }
        adView.advertiserView?.visibility = View.VISIBLE
    }
    adView.setNativeAd(nativeAd)
}
