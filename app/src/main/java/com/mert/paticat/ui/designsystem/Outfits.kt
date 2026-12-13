package com.mert.paticat.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.mert.paticat.R

/**
 * Where the head top sits in each illustration (fractions of the square image).
 * Coat variants are edits of the same pose, so they share the base pose's anchor.
 */
private data class Anchor(
    val hx: Float, val hy: Float, val hw: Float, val tilt: Float,
)

private fun anchorFor(res: Int): Anchor = when (res) {
    R.drawable.cat_excited -> Anchor(0.595f, 0.190f, 0.34f, -3.5f)
    R.drawable.cat_hungry -> Anchor(0.635f, 0.125f, 0.38f, -4.0f)
    R.drawable.cat_sad -> Anchor(0.630f, 0.135f, 0.38f, 0f)
    R.drawable.cat_sleep -> Anchor(0.635f, 0.145f, 0.36f, -2.5f)
    R.drawable.cat_tired_sad -> Anchor(0.268f, 0.652f, 0.30f, 3.5f)
    R.drawable.cat_walk -> Anchor(0.620f, 0.145f, 0.35f, -4.5f)
    R.drawable.cat_fishing -> Anchor(0.478f, 0.158f, 0.32f, -2.0f)
    R.drawable.cat_leap -> Anchor(0.555f, 0.125f, 0.25f, -8.0f)
    else -> Anchor(0.625f, 0.145f, 0.36f, -4.0f) // cat_happy
}

/**
 * A wearable sticker. Its width is [widthK] × the anchor width; the point [pivotY] (fraction of the
 * sticker's height, from the top) is placed [dropK] anchor-widths below the anchor point.
 */
private class Wear(@DrawableRes val res: Int, val widthK: Float, val pivotY: Float, val dropK: Float)

private fun hatWear(id: String): Wear? = when (id) {
    "hat_explorer" -> Wear(R.drawable.hat_explorer, 1.14f, 0.80f, 0.16f)
    "hat_beanie" -> Wear(R.drawable.hat_beanie, 1.18f, 0.78f, 0.16f)
    "hat_straw" -> Wear(R.drawable.hat_straw, 1.28f, 0.68f, 0.15f)
    "hat_leaf_crown" -> Wear(R.drawable.hat_leaf_crown, 0.96f, 0.58f, 0.13f)
    else -> null
}

/** Hat stickers drawn on top of the cat illustration, inside the cat's own transform. */
@Composable
fun CatOutfit(drawableRes: Int, hatId: String?, modifier: Modifier = Modifier) {
    val hat = hatId?.let(::hatWear) ?: return
    val a = anchorFor(drawableRes)
    val hatPainter = painterResource(hat.res)
    Canvas(modifier.fillMaxSize()) {
        val s = size.minDimension
        val ox = (size.width - s) / 2f
        val oy = (size.height - s) / 2f
        drawWear(hatPainter, hat, ox + a.hx * s, oy + a.hy * s, a.hw * s, a.tilt)
    }
}

private fun DrawScope.drawWear(p: Painter, w: Wear, x: Float, y: Float, base: Float, tilt: Float) {
    val iw = base * w.widthK
    val ih = iw * p.intrinsicSize.height / p.intrinsicSize.width
    translate(x, y + w.dropK * base) {
        rotate(tilt, Offset.Zero) {
            translate(-iw / 2f, -ih * w.pivotY) { with(p) { draw(Size(iw, ih)) } }
        }
    }
}

/** Illustrated backdrop for the cat stage (cropped to fill). */
@Composable
fun SceneBackdrop(sceneId: String, modifier: Modifier = Modifier) {
    val res = when (sceneId) {
        "scene_forest_camp" -> R.drawable.scene_forest_camp
        "scene_rainy_window" -> R.drawable.scene_rainy_window
        "scene_pier_sunset" -> R.drawable.scene_pier_sunset
        "scene_night_terrace" -> R.drawable.scene_night_terrace
        else -> R.drawable.scene_cushion
    }
    Image(painterResource(res), contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.fillMaxSize())
}
