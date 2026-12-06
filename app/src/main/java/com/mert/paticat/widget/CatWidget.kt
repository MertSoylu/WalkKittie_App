package com.mert.paticat.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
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
import androidx.glance.layout.Column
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
import androidx.glance.unit.ColorProvider
import com.mert.paticat.MainViewModel
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import java.text.NumberFormat

/**
 * "Cat card": the resizable everyday widget. Its tint follows the cat's mood, the cat swaps
 * poses now and then, its thoughts tick by, and steps are a trail of paw prints.
 * Compact (3×1) → name + paws; wide → adds the ticker; tall (3×2+) → speech bubble + actions.
 */
class CatWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(COMPACT, WIDE, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetSnapshot.from(context, getAppWidgetState(context, PreferencesGlanceStateDefinition, id))
        val mood = s.widgetMood
        val cat = WidgetArt.cat(context, s.pose, s.coat, s.hatId, CAT_PX, disc = mood.accent)
        val alt = s.altPose?.let { WidgetArt.cat(context, it, s.coat, s.hatId, CAT_PX, disc = mood.accent) }
        val fmt = NumberFormat.getIntegerInstance()
        val ui = CardUi(
            s = s,
            moodLabel = context.getString(mood.label),
            lines = s.lines(context),
            stepsShort = fmt.format(s.steps),
            stepsLong = context.getString(R.string.widget_steps_format, fmt.format(s.steps), fmt.format(s.goal)),
            feedLabel = context.getString(R.string.widget_feed),
            walkLabel = context.getString(R.string.walk_cta),
            cat = cat,
            alt = alt,
            openMain = actionStartActivity(
                deepLink(context, if (s.state == CatState.HUNGRY) MainViewModel.DEEP_LINK_CAT else MainViewModel.DEEP_LINK_TODAY)
            ),
            openCat = actionStartActivity(deepLink(context, MainViewModel.DEEP_LINK_CAT)),
            openWalk = actionStartActivity(deepLink(context, MainViewModel.DEEP_LINK_WALK)),
        )
        provideContent { Card(ui) }
    }

    private class CardUi(
        val s: WidgetSnapshot,
        val moodLabel: String,
        val lines: List<String>,
        val stepsShort: String,
        val stepsLong: String,
        val feedLabel: String,
        val walkLabel: String,
        val cat: Bitmap?,
        val alt: Bitmap?,
        val openMain: Action,
        val openCat: Action,
        val openWalk: Action,
    )

    @Composable
    private fun Card(ui: CardUi) {
        val size = LocalSize.current
        val tall = size.height >= TALL.height
        val compact = size.height < WIDE.height
        val mood = ui.s.widgetMood
        StickerFrame(fill = mood.bg, onClick = ui.openMain) {
            Column(
                GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = if (tall) 12.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val catSize = when { tall -> 86.dp; compact -> 50.dp; else -> 62.dp }
                    CatFlip(
                        ui.cat, if (compact) null else ui.alt, ui.moodLabel,
                        GlanceModifier.size(catSize).clickable(ui.openCat)
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                ui.s.catName, maxLines = 1,
                                style = TextStyle(color = WidgetColors.ink, fontSize = if (tall) 17.sp else 15.sp, fontWeight = FontWeight.Bold)
                            )
                            Spacer(GlanceModifier.width(6.dp))
                            MoodPill(mood, ui.moodLabel)
                        }
                        when {
                            tall -> {
                                Spacer(GlanceModifier.height(6.dp))
                                Ticker(ui.lines, BubbleStyle.LEFT, GlanceModifier.fillMaxWidth())
                            }
                            !compact -> {
                                Spacer(GlanceModifier.height(2.dp))
                                Ticker(ui.lines, BubbleStyle.NONE, GlanceModifier.fillMaxWidth())
                            }
                        }
                        if (!tall) {
                            Spacer(GlanceModifier.height(3.dp))
                            StepsRow(ui.s.progress, ui.stepsShort)
                        }
                    }
                }
                if (tall) {
                    Spacer(GlanceModifier.height(8.dp))
                    StepsRow(ui.s.progress, ui.stepsLong)
                    Spacer(GlanceModifier.height(10.dp))
                    Row(GlanceModifier.fillMaxWidth()) {
                        ActionChip(ui.feedLabel, R.drawable.food_dry_food, null, WidgetColors.card, ui.openCat, GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        ActionChip(
                            ui.walkLabel, R.drawable.ic_paw_small, WidgetColors.inkOnAccent, WidgetColors.tangerine, ui.openWalk,
                            GlanceModifier.defaultWeight()
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun StepsRow(progress: Float, label: String) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PawTrail(progress, GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(6.dp))
            Text(label, maxLines = 1, style = TextStyle(color = WidgetColors.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        }
    }

    @Composable
    private fun ActionChip(label: String, icon: Int, tint: ColorProvider?, fill: ColorProvider, onClick: Action, modifier: GlanceModifier) {
        Box(modifier.background(WidgetColors.line).cornerRadius(14.dp).padding(1.5.dp)) {
            Row(
                GlanceModifier.fillMaxWidth().background(fill).cornerRadius(13.dp).padding(vertical = 7.dp).clickable(onClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(ImageProvider(icon), null, GlanceModifier.size(18.dp), colorFilter = tint?.let { ColorFilter.tint(it) })
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    label, maxLines = 1,
                    style = TextStyle(color = if (tint != null) tint else WidgetColors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
            }
        }
    }

    companion object {
        private val COMPACT = DpSize(160.dp, 56.dp)
        private val WIDE = DpSize(220.dp, 80.dp)
        private val TALL = DpSize(220.dp, 150.dp)
        private const val CAT_PX = 176
    }
}
