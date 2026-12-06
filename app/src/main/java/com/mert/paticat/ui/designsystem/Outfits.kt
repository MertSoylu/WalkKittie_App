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
 * Where the head top and the neck sit in each illustration (fractions of the square image).
 * Coat variants are edits of the same pose, so they share the base pose's anchor.
 * [nw] = 0 hides collars (the lying pose has its chin on the floor).
 */
private data class Anchor(
    val hx: Float, val hy: Float, val hw: Float, val tilt: Float,
    val nx: Float, val ny: Float, val nw: Float, val nTilt: Float,
)

private fun anchorFor(res: Int): Anchor = when (res) {
    R.drawable.cat_excited -> Anchor(0.60f, 0.185f, 0.40f, 3f, 0.62f, 0.56f, 0.30f, 0f)
    R.drawable.cat_hungry -> Anchor(0.61f, 0.13f, 0.46f, 0f, 0.62f, 0.485f, 0.34f, 0f)
    R.drawable.cat_sad -> Anchor(0.62f, 0.135f, 0.46f, 0f, 0.63f, 0.555f, 0.34f, 0f)
    R.drawable.cat_sleep -> Anchor(0.655f, 0.145f, 0.40f, 4f, 0.68f, 0.52f, 0.30f, 0f)
    R.drawable.cat_tired_sad -> Anchor(0.27f, 0.645f, 0.34f, -6f, 0f, 0f, 0f, 0f)
    R.drawable.cat_walk -> Anchor(0.655f, 0.155f, 0.40f, 2f, 0.665f, 0.535f, 0.30f, 0f)
    else -> Anchor(0.63f, 0.16f, 0.40f, 4f, 0.64f, 0.545f, 0.32f, 0f) // cat_happy
}

/**
 * A wearable sticker. Its width is [widthK] × the anchor width; the point [pivotY] (fraction of the
 * sticker's height, from the top) is placed [dropK] anchor-widths below the anchor point.
 */
private class Wear(@DrawableRes val res: Int, val widthK: Float, val pivotY: Float, val dropK: Float)

private fun hatWear(id: String): Wear? = when (id) {
    "hat_explorer" -> Wear(R.drawable.hat_explorer, 1.15f, 0.92f, 0.06f)
    "hat_beanie" -> Wear(R.drawable.hat_beanie, 0.9f, 0.92f, 0.08f)
    "hat_straw" -> Wear(R.drawable.hat_straw, 1.35f, 0.88f, 0.06f)
    "hat_leaf_crown" -> Wear(R.drawable.hat_leaf_crown, 1.0f, 0.95f, 0.10f)
    else -> null
}

private fun collarWear(id: String): Wear? = when (id) {
    "collar_red_scarf" -> Wear(R.drawable.collar_red_scarf, 1.0f, 0.2f, 0.10f)
    "collar_bell" -> Wear(R.drawable.collar_bell, 1.2f, 0.15f, 0.02f)
    "collar_bowtie" -> Wear(R.drawable.collar_bowtie, 0.85f, 0.5f, 0.03f)
    "collar_bandana" -> Wear(R.drawable.collar_bandana, 1.0f, 0.15f, 0.05f)
    else -> null
}

/** Hat and collar stickers drawn on top of the cat illustration, inside the cat's own transform. */
@Composable
fun CatOutfit(drawableRes: Int, hatId: String?, collarId: String?, modifier: Modifier = Modifier) {
    if (hatId == null && collarId == null) return
    val a = anchorFor(drawableRes)
    val hat = hatId?.let(::hatWear)
    val collar = collarId?.let(::collarWear)?.takeIf { a.nw > 0f }
    val hatPainter = hat?.let { painterResource(it.res) }
    val collarPainter = collar?.let { painterResource(it.res) }
    Canvas(modifier.fillMaxSize()) {
        val s = size.width
        if (collar != null && collarPainter != null) drawWear(collarPainter, collar, a.nx * s, a.ny * s, a.nw * s, a.nTilt)
        if (hat != null && hatPainter != null) drawWear(hatPainter, hat, a.hx * s, a.hy * s, a.hw * s, a.tilt)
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
