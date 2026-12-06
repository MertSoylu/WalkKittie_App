package com.mert.paticat.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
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
import com.mert.paticat.MainActivity
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.designsystem.coatDrawable
import java.util.concurrent.ConcurrentHashMap

/**
 * Glance state keys. Written by [WidgetUpdater], read by [CatWidget].
 */
internal object WidgetKeys {
    val CAT_NAME = stringPreferencesKey("cat_name")
    val CAT_HUNGER = intPreferencesKey("cat_hunger")
    val CAT_STATE = stringPreferencesKey("cat_state")
    val TODAY_STEPS = intPreferencesKey("today_steps")
    val STEP_GOAL = intPreferencesKey("step_goal")
    val CAT_COAT = stringPreferencesKey("cat_coat")
}

class CatWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val catName = prefs[WidgetKeys.CAT_NAME] ?: DEFAULT_CAT_NAME
        val hunger = prefs[WidgetKeys.CAT_HUNGER] ?: DEFAULT_HUNGER
        val stateName = prefs[WidgetKeys.CAT_STATE] ?: CatState.HAPPY.name
        val steps = prefs[WidgetKeys.TODAY_STEPS] ?: 0
        val goal = (prefs[WidgetKeys.STEP_GOAL] ?: DEFAULT_STEP_GOAL).coerceAtLeast(1)

        val catImage = catBitmap(context, coatDrawable(catDrawableFor(stateName), CatCoat.fromId(prefs[WidgetKeys.CAT_COAT])))
            ?.let { ImageProvider(it) }
            ?: ImageProvider(R.drawable.ic_paw_small)

        val content = WidgetData(
            catName = catName,
            moodLabel = moodLabel(context, stateName),
            stepsLabel = context.getString(R.string.widget_steps_format, steps, goal),
            fullnessLabel = context.getString(R.string.widget_fullness_format, hunger),
            filledSegments = (steps * SEGMENTS / goal).coerceIn(0, SEGMENTS),
            catImage = catImage,
            openApp = Intent(context, MainActivity::class.java)
        )
        provideContent { WidgetContent(content) }
    }

    companion object {
        private const val DEFAULT_CAT_NAME = "Mochi"
        private const val DEFAULT_HUNGER = 60
        private const val DEFAULT_STEP_GOAL = 8000
        private const val SEGMENTS = 10
        private const val CAT_IMAGE_PX = 160

        private val CREAM = Color(0xFFFBF4E6)
        private val INK = Color(0xFF1E4148)
        private val INK_MUTED = Color(0xB31E4148)
        private val TANGERINE = Color(0xFFF29A3A)
        private val TRACK = Color(0x2E1E4148)

        private val catBitmapCache = ConcurrentHashMap<Int, Bitmap>()

        /** Decoded once per drawable; the full PNGs are about 1 MB each, far too large for a widget. */
        private fun catBitmap(context: Context, @DrawableRes resId: Int): Bitmap? {
            catBitmapCache[resId]?.let { return it }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= CAT_IMAGE_PX && bounds.outHeight / (sample * 2) >= CAT_IMAGE_PX) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeResource(
                context.resources,
                resId,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null
            catBitmapCache[resId] = decoded
            return decoded
        }

        @DrawableRes
        private fun catDrawableFor(stateName: String): Int = when (stateName) {
            CatState.EXCITED.name -> R.drawable.cat_excited
            CatState.HUNGRY.name -> R.drawable.cat_hungry
            CatState.SAD.name -> R.drawable.cat_sad
            else -> R.drawable.cat_happy
        }

        private fun moodLabel(context: Context, stateName: String): String {
            val res = when (stateName) {
                CatState.EXCITED.name -> R.string.widget_mood_excited
                CatState.HUNGRY.name -> R.string.widget_mood_hungry
                CatState.SAD.name -> R.string.widget_mood_sad
                else -> R.string.widget_mood_happy
            }
            return context.getString(res)
        }
    }

    private class WidgetData(
        val catName: String,
        val moodLabel: String,
        val stepsLabel: String,
        val fullnessLabel: String,
        val filledSegments: Int,
        val catImage: ImageProvider,
        val openApp: Intent
    )

    @Composable
    private fun WidgetContent(data: WidgetData) {
        val ink = androidx.glance.color.ColorProvider(day = INK, night = INK)
        val muted = androidx.glance.color.ColorProvider(day = INK_MUTED, night = INK_MUTED)

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(CREAM)
                .cornerRadius(16.dp)
                .padding(8.dp)
                .clickable(actionStartActivity(data.openApp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = data.catImage,
                contentDescription = data.moodLabel,
                modifier = GlanceModifier.size(56.dp)
            )
            Spacer(modifier = GlanceModifier.width(10.dp))
            Column(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = data.catName,
                    maxLines = 1,
                    style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = data.stepsLabel,
                    maxLines = 1,
                    style = TextStyle(color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                )
                Spacer(modifier = GlanceModifier.height(3.dp))
                SegmentedProgress(filled = data.filledSegments)
                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(
                    text = data.fullnessLabel,
                    maxLines = 1,
                    style = TextStyle(color = muted, fontSize = 11.sp)
                )
            }
        }
    }

    /** Step goal progress as [SEGMENTS] equal cells. Glance has no progress bar primitive. */
    @Composable
    private fun SegmentedProgress(filled: Int) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            repeat(SEGMENTS) { index ->
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(5.dp)
                        .padding(horizontal = 1.dp)
                        .background(if (index < filled) TANGERINE else TRACK)
                ) {}
            }
        }
    }
}
