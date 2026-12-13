package com.mert.paticat.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.mert.paticat.MainActivity
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.designsystem.catDrawable
import com.mert.paticat.ui.designsystem.coatDrawable
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Glance state keys. Written by [WidgetUpdater], read by every WalkKittie widget. */
internal object WidgetKeys {
    val CAT_NAME = stringPreferencesKey("cat_name")
    val CAT_HUNGER = intPreferencesKey("cat_hunger")
    val CAT_MOOD = intPreferencesKey("cat_mood")
    val CAT_STATE = stringPreferencesKey("cat_state")
    val TODAY_STEPS = intPreferencesKey("today_steps")
    val STEP_GOAL = intPreferencesKey("step_goal")
    val CAT_COAT = stringPreferencesKey("cat_coat")
    val CAT_HAT = stringPreferencesKey("cat_hat")
    val CAT_SCENE = stringPreferencesKey("cat_scene")
}

/** The mood a widget is dressed in: drives the card tint, the pill and the cat's lines. */
internal enum class WidgetMood(
    val bgDay: Color,
    val bgNight: Color,
    val accent: Color,
    @androidx.annotation.StringRes val label: Int,
    @androidx.annotation.StringRes val line: Int,
) {
    HAPPY(Color(0xFFFBF4E6), Color(0xFF183139), Color(0xFFA9DCB8), R.string.widget_mood_happy, R.string.widget_line_happy),
    EXCITED(Color(0xFFFFF3CF), Color(0xFF22382F), Color(0xFFF7D468), R.string.widget_mood_excited, R.string.widget_line_excited),
    HUNGRY(Color(0xFFFDE7DF), Color(0xFF33292C), Color(0xFFF2907F), R.string.widget_mood_hungry, R.string.widget_line_hungry),
    SAD(Color(0xFFE5F1F7), Color(0xFF172F3E), Color(0xFFA7D3E8), R.string.widget_mood_sad, R.string.widget_line_sad),
    SLEEPY(Color(0xFFEEEAF7), Color(0xFF1F2A3E), Color(0xFFC9B8E8), R.string.widget_mood_sleepy, R.string.widget_line_sleepy);

    val bg: ColorProvider get() = ColorProvider(day = bgDay, night = bgNight)
}

/** Everything a widget shows, read once from Glance state. */
internal class WidgetSnapshot(
    val catName: String,
    val hunger: Int,
    val mood: Int,
    val state: CatState,
    val steps: Int,
    val goal: Int,
    val coat: CatCoat,
    val hatId: String?,
    val sceneId: String,
) {
    val progress: Float get() = (steps.toFloat() / goal).coerceIn(0f, 1f)
    val percent: Int get() = (steps * 100L / goal).toInt().coerceAtLeast(0)

    val widgetMood: WidgetMood
        get() = when {
            state == CatState.HUNGRY -> WidgetMood.HUNGRY
            state == CatState.SAD -> WidgetMood.SAD
            state == CatState.EXCITED -> WidgetMood.EXCITED
            hunger < 45 -> WidgetMood.SLEEPY
            else -> WidgetMood.HAPPY
        }

    @get:DrawableRes
    val pose: Int get() = catDrawable(state, hunger)

    /** Second pose the cat switches to now and then; null keeps it still. */
    @get:DrawableRes
    val altPose: Int?
        get() = when (pose) {
            R.drawable.cat_happy -> R.drawable.cat_excited
            R.drawable.cat_excited -> R.drawable.cat_happy
            R.drawable.cat_hungry -> R.drawable.cat_sad
            else -> null
        }

    @get:DrawableRes
    val sceneRes: Int
        get() = when (sceneId) {
            "scene_forest_camp" -> R.drawable.scene_forest_camp
            "scene_rainy_window" -> R.drawable.scene_rainy_window
            "scene_pier_sunset" -> R.drawable.scene_pier_sunset
            "scene_night_terrace" -> R.drawable.scene_night_terrace
            else -> R.drawable.scene_cushion
        }

    /** Three lines the cat cycles through: how it feels, the step goal, its meters. */
    fun lines(context: Context): List<String> {
        val fmt = NumberFormat.getIntegerInstance()
        val stepsLine = when {
            steps >= goal -> context.getString(R.string.widget_line_goal_done)
            steps <= 0 -> context.getString(R.string.widget_line_no_steps)
            else -> context.getString(R.string.widget_line_steps_left, fmt.format(goal - steps))
        }
        return listOf(
            context.getString(widgetMood.line),
            stepsLine,
            context.getString(R.string.widget_line_stats, hunger, mood)
        )
    }

    companion object {
        private const val DEFAULT_HUNGER = 60
        private const val DEFAULT_MOOD = 60
        private const val DEFAULT_STEP_GOAL = 8000

        fun from(context: Context, prefs: Preferences) = WidgetSnapshot(
            catName = prefs[WidgetKeys.CAT_NAME] ?: context.getString(R.string.ui_default_cat_name),
            hunger = prefs[WidgetKeys.CAT_HUNGER] ?: DEFAULT_HUNGER,
            mood = prefs[WidgetKeys.CAT_MOOD] ?: DEFAULT_MOOD,
            state = runCatching { CatState.valueOf(prefs[WidgetKeys.CAT_STATE].orEmpty()) }.getOrDefault(CatState.HAPPY),
            steps = (prefs[WidgetKeys.TODAY_STEPS] ?: 0).coerceAtLeast(0),
            goal = (prefs[WidgetKeys.STEP_GOAL] ?: DEFAULT_STEP_GOAL).coerceAtLeast(1),
            coat = CatCoat.fromId(prefs[WidgetKeys.CAT_COAT]),
            hatId = prefs[WidgetKeys.CAT_HAT]?.takeIf { it.isNotBlank() },
            sceneId = prefs[WidgetKeys.CAT_SCENE].orEmpty(),
        )
    }
}

internal object WidgetColors {
    val INK = Color(0xFF1E4148)
    val INK_NIGHT = Color(0xFFF6EBD5)
    val LINE_NIGHT = Color(0xFF456F79)
    val SHADOW_NIGHT = Color(0xFF050E11)
    val MUTED = Color(0xFF5D747A)
    val MUTED_NIGHT = Color(0xFF8CA6AA)
    val CARD = Color(0xFFFFFDF7)
    val CARD_NIGHT = Color(0xFF1F3B44)
    val TANGERINE = Color(0xFFF29A3A)
    val PAPER_DEEP = Color(0xFFF1E4CB)
    val TRACK = Color(0x2E1E4148)
    val TRACK_NIGHT = Color(0x40F6EBD5)

    val ink = ColorProvider(day = INK, night = INK_NIGHT)
    val muted = ColorProvider(day = MUTED, night = MUTED_NIGHT)
    val line = ColorProvider(day = INK, night = LINE_NIGHT)
    val shadow = ColorProvider(day = INK, night = SHADOW_NIGHT)
    val card = ColorProvider(day = CARD, night = CARD_NIGHT)
    val track = ColorProvider(day = TRACK, night = TRACK_NIGHT)
    val inkOnAccent = ColorProvider(day = INK, night = INK)
    val tangerine = ColorProvider(day = TANGERINE, night = TANGERINE)
}

internal fun deepLink(context: Context, link: String): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = "com.mert.paticat.WIDGET_DEEP_LINK.$link"
        putExtra(MainActivity.EXTRA_DEEP_LINK, link)
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

// ------------------------------------------------------------------ shared pieces

/**
 * The app's die-cut sticker, rebuilt from stacked boxes: a hard shadow, an ink outline and
 * the fill. (Corner rounding is applied on Android 12+, where widgets can clip.)
 */
@Composable
internal fun StickerFrame(
    fill: ColorProvider,
    onClick: Action?,
    corner: Dp = 22.dp,
    content: @Composable () -> Unit,
) {
    Box(GlanceModifier.fillMaxSize()) {
        Box(GlanceModifier.fillMaxSize().padding(top = 4.dp)) {
            Box(GlanceModifier.fillMaxSize().background(WidgetColors.shadow).cornerRadius(corner)) {}
        }
        Box(GlanceModifier.fillMaxSize().padding(bottom = 4.dp)) {
            Box(GlanceModifier.fillMaxSize().background(WidgetColors.line).cornerRadius(corner).padding(2.dp)) {
                val inner = GlanceModifier.fillMaxSize().background(fill).cornerRadius(corner - 2.dp)
                Box(if (onClick != null) inner.clickable(onClick) else inner) { content() }
            }
        }
    }
}

/** Step progress as a trail of paw prints, alternating left/right like real footsteps. */
@Composable
internal fun PawTrail(progress: Float, modifier: GlanceModifier, count: Int = 10, paw: Dp = 12.dp) {
    val filled = (progress * count).roundToInt().coerceIn(0, count)
    val on = ColorFilter.tint(WidgetColors.tangerine)
    val off = ColorFilter.tint(WidgetColors.track)
    Row(modifier.height(paw + 5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            Box(
                GlanceModifier.defaultWeight().height(paw + 5.dp),
                contentAlignment = if (i % 2 == 0) Alignment.BottomCenter else Alignment.TopCenter
            ) {
                Image(ImageProvider(R.drawable.ic_paw_small), null, GlanceModifier.size(paw), colorFilter = if (i < filled) on else off)
            }
        }
    }
}

/** Small rounded label in the mood's accent colour. */
@Composable
internal fun MoodPill(mood: WidgetMood, text: String) {
    Box(GlanceModifier.background(WidgetColors.line).cornerRadius(10.dp).padding(1.dp)) {
        Box(
            GlanceModifier.background(ColorProvider(day = mood.accent, night = mood.accent)).cornerRadius(9.dp)
                .padding(horizontal = 7.dp, vertical = 1.dp)
        ) {
            Text(text, maxLines = 1, style = TextStyle(color = WidgetColors.inkOnAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold))
        }
    }
}

internal enum class BubbleStyle(val layout: Int) {
    NONE(R.layout.widget_ticker),
    LEFT(R.layout.widget_bubble_left),
    DOWN(R.layout.widget_bubble_down),
}

/** The cat's thoughts, sliding up one after another (a ViewFlipper, so it animates on the home screen). */
@Composable
internal fun Ticker(lines: List<String>, style: BubbleStyle, modifier: GlanceModifier = GlanceModifier) {
    val rv = RemoteViews(LocalContext.current.packageName, style.layout).apply {
        setTextViewText(R.id.ticker_1, lines.getOrElse(0) { "" })
        setTextViewText(R.id.ticker_2, lines.getOrElse(1) { "" })
        setTextViewText(R.id.ticker_3, lines.getOrElse(2) { "" })
    }
    AndroidRemoteViews(rv, modifier)
}

/** The cat, swapping to [alt] every few seconds with a little landing squash. */
@Composable
internal fun CatFlip(main: Bitmap?, alt: Bitmap?, description: String, modifier: GlanceModifier) {
    when {
        main == null -> Image(ImageProvider(R.drawable.ic_paw_small), description, modifier)
        alt == null -> Image(ImageProvider(main), description, modifier)
        else -> {
            val rv = RemoteViews(LocalContext.current.packageName, R.layout.widget_cat_flip).apply {
                setImageViewBitmap(R.id.cat_a, main)
                setImageViewBitmap(R.id.cat_b, alt)
                setContentDescription(R.id.cat_a, description)
                setContentDescription(R.id.cat_b, description)
            }
            AndroidRemoteViews(rv, modifier)
        }
    }
}

// ------------------------------------------------------------------ bitmaps

/** Bitmaps drawn for widgets (cat with hat, step ring), cached per look. */
internal object WidgetArt {
    private val cache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 24
    }

    @Synchronized private fun cached(key: String, make: () -> Bitmap?): Bitmap? =
        cache[key] ?: make()?.also { cache[key] = it }

    private class HatAnchor(val hx: Float, val hy: Float, val hw: Float, val tilt: Float)
    private class HatSpec(@DrawableRes val res: Int, val widthK: Float, val pivotY: Float, val dropK: Float)

    private fun anchorFor(@DrawableRes pose: Int): HatAnchor = when (pose) {
        R.drawable.cat_excited -> HatAnchor(0.595f, 0.190f, 0.34f, -3.5f)
        R.drawable.cat_hungry -> HatAnchor(0.635f, 0.125f, 0.38f, -4.0f)
        R.drawable.cat_sad -> HatAnchor(0.630f, 0.135f, 0.38f, 0f)
        R.drawable.cat_sleep -> HatAnchor(0.635f, 0.145f, 0.36f, -2.5f)
        R.drawable.cat_tired_sad -> HatAnchor(0.268f, 0.652f, 0.30f, 3.5f)
        R.drawable.cat_walk -> HatAnchor(0.620f, 0.145f, 0.35f, -4.5f)
        else -> HatAnchor(0.625f, 0.145f, 0.36f, -4.0f)
    }

    private fun hatSpec(id: String?): HatSpec? = when (id) {
        "hat_explorer" -> HatSpec(R.drawable.hat_explorer, 1.14f, 0.80f, 0.16f)
        "hat_beanie" -> HatSpec(R.drawable.hat_beanie, 1.18f, 0.78f, 0.16f)
        "hat_straw" -> HatSpec(R.drawable.hat_straw, 1.28f, 0.68f, 0.15f)
        "hat_leaf_crown" -> HatSpec(R.drawable.hat_leaf_crown, 0.96f, 0.58f, 0.13f)
        else -> null
    }

    private fun decodeSampled(context: Context, @DrawableRes resId: Int, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetPx && bounds.outHeight / (sample * 2) >= targetPx) sample *= 2
        return BitmapFactory.decodeResource(context.resources, resId, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /**
     * The cat in [pose] and [coat], with the equipped hat, on a [px] square. With [disc] a soft
     * spotlight in that colour sits behind it, plus a contact shadow so it stands on something.
     */
    fun cat(context: Context, @DrawableRes pose: Int, coat: CatCoat, hatId: String?, px: Int, disc: Color? = null): Bitmap? =
        cached("cat_${pose}_${coat}_${hatId}_${px}_${disc?.toArgb()}") {
            val src = decodeSampled(context, coatDrawable(pose, coat), px) ?: return@cached null
            val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            if (disc != null) {
                paint.color = disc.copy(alpha = 0.55f).toArgb()
                canvas.drawCircle(px * 0.5f, px * 0.55f, px * 0.44f, paint)
            }
            paint.color = WidgetColors.INK.copy(alpha = 0.16f).toArgb()
            canvas.drawOval(RectF(px * 0.2f, px * 0.86f, px * 0.8f, px * 0.95f), paint)

            val scale = px / max(src.width, src.height).toFloat()
            val left = (px - src.width * scale) / 2f
            val top = (px - src.height * scale) / 2f
            canvas.save()
            canvas.translate(left, top)
            canvas.scale(scale, scale)
            paint.color = android.graphics.Color.BLACK
            canvas.drawBitmap(src, 0f, 0f, paint)
            hatSpec(hatId)?.let { hat ->
                decodeSampled(context, hat.res, px / 2)?.let { hatBmp ->
                    val a = anchorFor(pose)
                    val s = minOf(src.width, src.height).toFloat()
                    val ox = (src.width - s) / 2f
                    val oy = (src.height - s) / 2f
                    val baseW = a.hw * s
                    val iw = baseW * hat.widthK
                    val ih = iw * hatBmp.height / hatBmp.width.coerceAtLeast(1)
                    canvas.save()
                    canvas.translate(ox + a.hx * s, oy + a.hy * s + hat.dropK * baseW)
                    canvas.rotate(a.tilt)
                    canvas.drawBitmap(hatBmp, null, RectF(-iw / 2f, -ih * hat.pivotY, iw / 2f, -ih * hat.pivotY + ih), paint)
                    canvas.restore()
                    hatBmp.recycle()
                }
            }
            canvas.restore()
            src.recycle()
            out
        }

    /**
     * The step gauge from the Today screen as a sticker: a 270° arc open at the bottom, ink
     * outline, paper track, tangerine fill with a gloss line, quarter checkpoints that turn
     * into stars once passed, and a paw badge riding the tip.
     */
    fun ring(progress: Float, px: Int): Bitmap = cached("ring_${(progress * 200).roundToInt()}_$px") {
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val stroke = px * 0.1f
        val outline = px * 0.014f
        val inset = stroke / 2f + outline + px * 0.075f
        val rect = RectF(inset, inset, px - inset, px - inset - px * 0.012f)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = rect.width() / 2f
        val start = 135f
        val sweepAll = 270f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

        fun arc(color: Color, width: Float, sweep: Float, dy: Float = 0f, bounds: RectF = rect) {
            p.color = color.toArgb(); p.strokeWidth = width
            if (dy != 0f) { c.save(); c.translate(0f, dy) }
            c.drawArc(bounds, start, sweep, false, p)
            if (dy != 0f) c.restore()
        }

        arc(WidgetColors.INK.copy(alpha = 0.22f), stroke + outline * 2, sweepAll, dy = px * 0.016f)
        arc(WidgetColors.INK, stroke + outline * 2, sweepAll)
        arc(WidgetColors.PAPER_DEEP, stroke, sweepAll)

        val sweep = sweepAll * progress
        if (progress > 0.004f) {
            arc(WidgetColors.INK, stroke + outline * 2, sweep)
            arc(WidgetColors.TANGERINE, stroke, sweep)
            if (sweep > 14f) {
                val g = stroke * 0.22f
                val gloss = RectF(rect.left - g, rect.top - g, rect.right + g, rect.bottom + g)
                p.color = Color.White.copy(alpha = 0.45f).toArgb(); p.strokeWidth = stroke * 0.18f
                c.drawArc(gloss, start + 5f, sweep - 10f, false, p)
            }
        }

        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = outline; strokeJoin = Paint.Join.ROUND; color = WidgetColors.INK.toArgb()
        }
        fun at(frac: Float): Pair<Float, Float> {
            val a = Math.toRadians((start + sweepAll * frac).toDouble())
            return (cx + r * cos(a)).toFloat() to (cy + r * sin(a)).toFloat()
        }
        for (q in 1..3) {
            val f = q / 4f
            val (x, y) = at(f)
            if (progress >= f) {
                val star = starPath(x, y, stroke * 0.42f, stroke * 0.19f)
                fill.color = Color(0xFFF7D468).toArgb()
                c.drawPath(star, fill); c.drawPath(star, line)
            } else {
                fill.color = WidgetColors.INK.copy(alpha = 0.3f).toArgb()
                c.drawCircle(x, y, stroke * 0.11f, fill)
            }
        }

        // Paw badge on the tip (or waiting at the start).
        val (tx, ty) = at(progress)
        val badge = stroke * 0.82f
        fill.color = WidgetColors.CARD.toArgb()
        c.drawCircle(tx, ty, badge, fill)
        line.strokeWidth = outline * 1.1f
        c.drawCircle(tx, ty, badge, line)
        fill.color = WidgetColors.TANGERINE.toArgb()
        drawPaw(c, tx, ty + badge * 0.05f, badge * 0.62f, fill)

        if (progress >= 1f) {
            fill.color = Color(0xFFF7D468).toArgb()
            line.strokeWidth = outline * 0.8f
            listOf(0.18f to 0.14f, 0.84f to 0.2f, 0.9f to 0.62f).forEachIndexed { i, (fx, fy) ->
                val s = starPath(px * fx, px * fy, px * (0.045f - i * 0.008f), px * (0.018f - i * 0.003f))
                c.drawPath(s, fill); c.drawPath(s, line)
            }
        }
        out
    }!!

    private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float) = Path().apply {
        for (i in 0 until 10) {
            val rr = if (i % 2 == 0) outer else inner
            val a = -PI / 2 + i * PI / 5
            val x = (cx + rr * cos(a)).toFloat()
            val y = (cy + rr * sin(a)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun drawPaw(c: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        c.drawOval(RectF(cx - r * 0.5f, cy - r * 0.02f, cx + r * 0.5f, cy + r * 0.62f), paint)
        listOf(-0.62f to -0.2f, -0.23f to -0.55f, 0.23f to -0.55f, 0.62f to -0.2f).forEach { (dx, dy) ->
            c.drawCircle(cx + dx * r, cy + dy * r, r * 0.21f, paint)
        }
    }
}
