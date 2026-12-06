package com.mert.paticat.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.layout.size
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.mert.paticat.MainViewModel
import com.mert.paticat.R
import java.text.NumberFormat

/** "Step ring": a square sticker with the Today gauge and the cat sitting inside it. */
class RingWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetSnapshot.from(context, getAppWidgetState(context, PreferencesGlanceStateDefinition, id))
        val ring = WidgetArt.ring(s.progress, RING_PX)
        val cat = WidgetArt.cat(context, s.pose, s.coat, s.hatId, CAT_PX)
        val alt = s.altPose?.let { WidgetArt.cat(context, it, s.coat, s.hatId, CAT_PX) }
        val steps = NumberFormat.getIntegerInstance().format(s.steps)
        val unit = context.getString(R.string.widget_steps_unit)
        val moodLabel = context.getString(s.widgetMood.label)
        val open = actionStartActivity(deepLink(context, MainViewModel.DEEP_LINK_TODAY))

        provideContent {
            val size = LocalSize.current
            // The cat sits inside the ring's hole, which is ~60% of the shorter side.
            val side = minOf(size.width, size.height)
            val catSize = side * 0.5f
            StickerFrame(fill = s.widgetMood.bg, onClick = open, corner = 26.dp) {
                Box(GlanceModifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                    Image(ImageProvider(ring), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    Box(GlanceModifier.fillMaxSize().padding(bottom = side * 0.1f), contentAlignment = Alignment.Center) {
                        CatFlip(cat, alt, moodLabel, GlanceModifier.size(catSize))
                    }
                    Box(GlanceModifier.fillMaxSize().padding(bottom = 4.dp), contentAlignment = Alignment.BottomCenter) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                steps, maxLines = 1,
                                style = TextStyle(color = WidgetColors.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            )
                            Text(
                                unit, maxLines = 1,
                                style = TextStyle(color = WidgetColors.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            )
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val RING_PX = 360
        const val CAT_PX = 200
    }
}
