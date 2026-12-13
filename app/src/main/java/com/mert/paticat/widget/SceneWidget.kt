package com.mert.paticat.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.mert.paticat.MainViewModel
import com.mert.paticat.R
import java.text.NumberFormat

/**
 * "Cat's corner": the cat in its equipped scene, thinking out loud in a speech bubble,
 * with today's paw trail and a walk button along the bottom.
 */
class SceneWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetSnapshot.from(context, getAppWidgetState(context, PreferencesGlanceStateDefinition, id))
        val cat = WidgetArt.cat(context, s.pose, s.coat, s.hatId, CAT_PX)
        val alt = s.altPose?.let { WidgetArt.cat(context, it, s.coat, s.hatId, CAT_PX) }
        val lines = s.lines(context)
        val moodLabel = context.getString(s.widgetMood.label)
        val fmt = NumberFormat.getIntegerInstance()
        val steps = context.getString(R.string.widget_steps_format, fmt.format(s.steps), fmt.format(s.goal))
        val walk = context.getString(R.string.widget_walk_short)
        val openCat = actionStartActivity(deepLink(context, MainViewModel.DEEP_LINK_CAT))
        val openWalk = actionStartActivity(deepLink(context, MainViewModel.DEEP_LINK_WALK))

        provideContent {
            val size = LocalSize.current
            val bar = 38.dp
            val catSize = minOf(size.height - bar - 8.dp, size.width * 0.42f).coerceAtLeast(24.dp)
            StickerFrame(fill = WidgetColors.card, onClick = openCat, corner = 24.dp) {
                Box(GlanceModifier.fillMaxSize()) {
                    Image(ImageProvider(s.sceneRes), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)

                    Box(GlanceModifier.fillMaxSize().padding(start = 4.dp, bottom = bar - 6.dp), contentAlignment = Alignment.BottomStart) {
                        CatFlip(cat, alt, moodLabel, GlanceModifier.size(catSize))
                    }

                    Box(GlanceModifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.TopStart) {
                        Box(GlanceModifier.background(WidgetColors.line).cornerRadius(12.dp).padding(1.5.dp)) {
                            Text(
                                s.catName, maxLines = 1,
                                modifier = GlanceModifier.background(WidgetColors.card).cornerRadius(11.dp).padding(horizontal = 9.dp, vertical = 2.dp),
                                style = TextStyle(color = WidgetColors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Box(
                        GlanceModifier.fillMaxSize().padding(start = catSize * 0.62f, top = 12.dp, end = 10.dp),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        Ticker(lines, BubbleStyle.DOWN, GlanceModifier.fillMaxWidth())
                    }

                    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                        Box(GlanceModifier.fillMaxWidth().height(bar).background(WidgetColors.line).padding(top = 1.5.dp)) {
                            Row(
                                GlanceModifier.fillMaxSize().background(WidgetColors.card).padding(start = 10.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PawTrail(s.progress, GlanceModifier.defaultWeight(), paw = 11.dp)
                                Spacer(GlanceModifier.width(6.dp))
                                Text(steps, maxLines = 1, style = TextStyle(color = WidgetColors.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                Spacer(GlanceModifier.width(6.dp))
                                Box(GlanceModifier.background(WidgetColors.line).cornerRadius(12.dp).padding(1.5.dp)) {
                                    Row(
                                        GlanceModifier.background(WidgetColors.tangerine).cornerRadius(11.dp)
                                            .padding(horizontal = 9.dp, vertical = 4.dp).clickable(openWalk),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Image(
                                            ImageProvider(R.drawable.ic_paw_small), null, GlanceModifier.size(13.dp),
                                            colorFilter = androidx.glance.ColorFilter.tint(WidgetColors.inkOnAccent)
                                        )
                                        Spacer(GlanceModifier.width(4.dp))
                                        Text(walk, maxLines = 1, style = TextStyle(color = WidgetColors.inkOnAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val CAT_PX = 220
    }
}
