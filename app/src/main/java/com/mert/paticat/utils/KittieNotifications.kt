package com.mert.paticat.utils

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.mert.paticat.MainActivity
import com.mert.paticat.R
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.ui.designsystem.catDrawable
import com.mert.paticat.widget.WidgetArt
import kotlinx.coroutines.flow.first
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** How the cat currently looks, so every notification shows *your* cat (coat, hat, mood pose). */
data class CatLook(
    val name: String,
    @DrawableRes val pose: Int,
    val coat: CatCoat,
    val hatId: String?,
) {
    companion object {
        suspend fun load(cats: CatRepository, prefs: UserPreferencesRepository): CatLook {
            val cat: Cat = cats.getCatOnce().let { it.decayedAt(System.currentTimeMillis()) }
            return CatLook(
                name = cat.name,
                pose = catDrawable(cat.state, cat.hunger),
                coat = CatCoat.fromId(prefs.catCoat.first()),
                hatId = cat.equippedHatId,
            )
        }
    }
}

/**
 * Shared look for every WalkKittie notification: tangerine accent, purpose-made status-bar
 * icons, the user's own cat as the large icon, and native progress (Android 16 ProgressStyle
 * with a paw tracker and quarter checkpoints; a classic bar on older versions).
 */
object KittieNotifications {

    val ACCENT: Int = Color(0xFFF29A3A).toArgb()
    private val BUTTER = Color(0xFFF7D468)
    private val INK = Color(0xFF1E4148)
    private const val ICON_PX = 192

    /** The cat as a round sticker for [NotificationCompat.Builder.setLargeIcon]. */
    fun catIcon(context: Context, look: CatLook?, @DrawableRes pose: Int? = null): Bitmap? =
        look?.let { WidgetArt.cat(context, pose ?: it.pose, it.coat, it.hatId, ICON_PX, disc = BUTTER) }

    fun deepLink(context: Context, link: String, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_DEEP_LINK, link)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    /** Today's step goal as progress: quarter checkpoints, a paw riding the bar, a star at the end. */
    fun applyGoalProgress(context: Context, builder: NotificationCompat.Builder, steps: Int, goal: Int) {
        val max = goal.coerceAtLeast(4)
        val progress = steps.coerceIn(0, max)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val quarter = max / 4
            val segments = List(4) { i ->
                NotificationCompat.ProgressStyle.Segment(if (i < 3) quarter else max - quarter * 3).setColor(ACCENT)
            }
            val points = (1..3).map { i ->
                NotificationCompat.ProgressStyle.Point(quarter * i).setColor(BUTTER.toArgb())
            }
            builder.setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgressSegments(segments)
                    .setProgressPoints(points)
                    .setProgress(progress)
                    .setStyledByProgress(true)
                    .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_tracker_paw))
                    .setProgressEndIcon(IconCompat.createWithResource(context, R.drawable.ic_progress_goal))
            )
        } else {
            builder.setProgress(max, progress, false)
        }
    }

    /** Walk progress: time toward a target, or an animated bar for a free walk. */
    fun applyWalkProgress(context: Context, builder: NotificationCompat.Builder, elapsedSec: Int, targetMin: Int?) {
        val target = targetMin?.takeIf { it > 0 }?.times(60)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val style = NotificationCompat.ProgressStyle()
                .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_tracker_paw))
            if (target == null) {
                style.setProgressIndeterminate(true)
            } else {
                style.setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(target).setColor(ACCENT)))
                    .setProgressPoints(listOf(NotificationCompat.ProgressStyle.Point(target / 2).setColor(BUTTER.toArgb())))
                    .setProgress(elapsedSec.coerceIn(0, target))
                    .setStyledByProgress(true)
                    .setProgressEndIcon(IconCompat.createWithResource(context, R.drawable.ic_progress_goal))
            }
            builder.setStyle(style)
        } else if (target == null) {
            builder.setProgress(0, 0, true)
        } else {
            builder.setProgress(target, elapsedSec.coerceIn(0, target), false)
        }
    }

    /** The cat bouncing on a sunny card with rays, stars and confetti, for the goal notification. */
    fun celebration(context: Context, look: CatLook): Bitmap? {
        val cat = WidgetArt.cat(context, R.drawable.cat_excited, look.coat, look.hatId, 420) ?: return null
        val w = 1024
        val h = 512
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(BUTTER.toArgb())

        // Sun rays from behind the cat.
        val cx = w / 2f
        val cy = h * 0.58f
        p.color = Color(0xFFFBE39A).toArgb()
        for (i in 0 until 16) {
            val a0 = i * 2 * PI / 16
            val a1 = a0 + PI / 16
            val ray = Path().apply {
                moveTo(cx, cy)
                lineTo((cx + 900 * cos(a0)).toFloat(), (cy + 900 * sin(a0)).toFloat())
                lineTo((cx + 900 * cos(a1)).toFloat(), (cy + 900 * sin(a1)).toFloat())
                close()
            }
            c.drawPath(ray, p)
        }

        // Confetti.
        val rnd = Random(7)
        val confetti = listOf(0xFFF29A3A, 0xFF68BEB1, 0xFFF2907F, 0xFFA7D3E8, 0xFFFFFDF7).map { it.toInt() }
        repeat(46) {
            p.color = confetti[rnd.nextInt(confetti.size)]
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            if (kotlin.math.abs(x - cx) < 170 && y > h * 0.2f) return@repeat
            c.save()
            c.rotate(rnd.nextFloat() * 180f, x, y)
            c.drawRoundRect(RectF(x - 9, y - 5, x + 9, y + 5), 3f, 3f, p)
            c.restore()
        }

        // Stars with ink outlines.
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f; strokeJoin = Paint.Join.ROUND; color = INK.toArgb()
        }
        p.color = Color(0xFFFFFDF7).toArgb()
        listOf(Triple(170f, 130f, 34f), Triple(860f, 110f, 28f), Triple(905f, 360f, 22f), Triple(120f, 380f, 20f)).forEach { (x, y, r) ->
            val star = Path().apply {
                for (i in 0 until 10) {
                    val rr = if (i % 2 == 0) r else r * 0.45f
                    val a = -PI / 2 + i * PI / 5
                    val px = (x + rr * cos(a)).toFloat()
                    val py = (y + rr * sin(a)).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            c.drawPath(star, p); c.drawPath(star, line)
        }

        // The cat, mid-jump.
        val size = 440f
        c.drawBitmap(cat, null, RectF(cx - size / 2, h - size - 6f, cx + size / 2, h - 6f), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    fun formatSteps(value: Int): String = NumberFormat.getIntegerInstance().format(value)
}
