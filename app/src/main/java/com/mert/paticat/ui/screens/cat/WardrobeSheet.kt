package com.mert.paticat.ui.screens.cat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.CosmeticCategory
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.CatOutfit
import com.mert.paticat.ui.designsystem.CoinIcon
import com.mert.paticat.ui.designsystem.CoinPill
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieDialog
import com.mert.paticat.ui.designsystem.KittieSegmented
import com.mert.paticat.ui.designsystem.KittieSheet
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.KittieToastHost
import com.mert.paticat.ui.designsystem.LocalCatCoat
import com.mert.paticat.ui.designsystem.SceneBackdrop
import com.mert.paticat.ui.designsystem.StickerSurface
import androidx.compose.ui.graphics.Color
import com.mert.paticat.ui.designsystem.StageLight
import com.mert.paticat.ui.designsystem.SceneAmbience
import com.mert.paticat.ui.designsystem.ToastData
import com.mert.paticat.ui.designsystem.coatDrawable
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.contentOn

/** Wardrobe = collection + dressing room. Unowned items confirm before purchase and auto-equip! */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WardrobeSheet(
    state: CatUiState,
    onDismiss: () -> Unit,
    onBuy: (String) -> Unit,
    onEquip: (String) -> Unit,
    coat: CatCoat,
    onCoat: (CatCoat) -> Unit,
    toast: ToastData?,
) {
    val c = Kittie.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirmBuy by remember { mutableStateOf<CosmeticEntry?>(null) }
    val cats = listOf(CosmeticCategory.HAT, CosmeticCategory.SCENE)

    KittieSheet(onDismiss = onDismiss, sheetState = sheetState) {
        Box {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp).navigationBarsPadding()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text(stringResource(R.string.cat_wardrobe), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.weight(1f))
                    CoinPill(state.coins)
                }
                Spacer(Modifier.height(14.dp))
                KittieSegmented(
                    listOf(stringResource(R.string.wardrobe_hats), stringResource(R.string.wardrobe_scenes), stringResource(R.string.wardrobe_coats)),
                    tab, { tab = it }, Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { (fadeIn(Motion.fade(220)) + scaleIn(Motion.pop(), 0.96f)).togetherWith(fadeOut(Motion.fade(120))) },
                    label = "wardrobeTab"
                ) { t ->
                    if (t == cats.size) {
                        CoatGrid(coat, onCoat)
                        return@AnimatedContent
                    }
                    val items = state.cosmeticShop.filter { it.cosmetic.category == cats[t] }.sortedBy { it.cosmetic.price }
                    val perRow = if (cats[t] == CosmeticCategory.SCENE) 2 else 3
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items.chunked(perRow).forEachIndexed { r, row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEachIndexed { k, e ->
                                    CosmeticCard(
                                        e = e,
                                        onClick = {
                                            when {
                                                e.owned -> onEquip(e.cosmetic.id)
                                                e.canAfford -> confirmBuy = e
                                                else -> onBuy(e.cosmetic.id) // triggers friendly NOT_ENOUGH_GOLD toast
                                            }
                                        },
                                        modifier = Modifier.weight(1f).dropIn(r * perRow + k, key = t)
                                    )
                                }
                                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
            KittieToastHost(toast, Modifier.align(Alignment.TopCenter))
        }
    }

    confirmBuy?.let { entry ->
        val itemName = stringResource(entry.cosmetic.nameResId)
        KittieDialog(
            title = stringResource(R.string.wardrobe_buy_title, itemName),
            onDismiss = { confirmBuy = null }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                val isScene = entry.cosmetic.category == CosmeticCategory.SCENE
                Box(
                    Modifier
                        .fillMaxWidth(if (isScene) 1f else 0.55f)
                        .aspectRatio(if (isScene) 1.5f else 1f)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    if (isScene) {
                        SceneBackdrop(entry.cosmetic.id, Modifier.fillMaxSize())
                    } else {
                        Image(painterResource(coatDrawable(R.drawable.cat_happy, LocalCatCoat.current)), null, Modifier.fillMaxSize())
                        CatOutfit(R.drawable.cat_happy, hatId = entry.cosmetic.id)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.wardrobe_buy_body, entry.cosmetic.price),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.inkSoft,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KittieButton(stringResource(R.string.ui_cancel), { confirmBuy = null }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                    KittieButton(
                        stringResource(R.string.wardrobe_buy_confirm, entry.cosmetic.price),
                        onClick = { confirmBuy = null; onBuy(entry.cosmetic.id) },
                        modifier = Modifier.weight(1f),
                        color = c.butter,
                        size = ButtonSize.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun CoatGrid(current: CatCoat, onCoat: (CatCoat) -> Unit) {
    val c = Kittie.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CatCoat.entries.chunked(3).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { k, coat ->
                    val selected = coat == current
                    StickerSurface(
                        Modifier.weight(1f).dropIn(r * 3 + k, key = "coat"),
                        color = if (selected) c.butter else c.card,
                        corner = 20.dp, elevation = 4.dp,
                        onClick = { onCoat(coat) },
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                                if (selected) StageLight(Modifier.matchParentSize(), Color.White)
                                Image(painterResource(coatDrawable(R.drawable.cat_happy, coat)), null,
                                    Modifier.fillMaxSize().padding(4.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(coatName(coat)), style = MaterialTheme.typography.titleSmall,
                                color = if (selected) contentOn(c.butter) else c.ink, textAlign = TextAlign.Center, maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            KittieTag(
                                stringResource(if (selected) R.string.wardrobe_equipped else R.string.wardrobe_wear),
                                color = if (selected) c.card else c.mint
                            )
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun coatName(coat: CatCoat): Int = when (coat) {
    CatCoat.ORANGE -> R.string.coat_orange
    CatCoat.TUXEDO -> R.string.coat_tuxedo
    CatCoat.SILVER -> R.string.coat_silver
    CatCoat.CALICO -> R.string.coat_calico
    CatCoat.SIAMESE -> R.string.coat_siamese
}

@Composable
private fun CosmeticCard(e: CosmeticEntry, onClick: () -> Unit, modifier: Modifier) {
    val c = Kittie.colors
    val lift by animateFloatAsState(if (e.equipped) 1f else 0f, Motion.jelly(), label = "eq")
    val scene = e.cosmetic.category == CosmeticCategory.SCENE
    StickerSurface(
        modifier.graphicsLayer { translationY = -lift * 4.dp.toPx() },
        color = if (e.equipped) c.butter else c.card,
        corner = 20.dp, elevation = (4 + lift * 2).dp,
        onClick = onClick,
        contentPadding = PaddingValues(8.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(if (scene) 1.4f else 1f).clip(RoundedCornerShape(14.dp))
                    .alpha(if (e.owned || e.canAfford) 1f else 0.8f)
            ) {
                if (scene) {
                    SceneBackdrop(e.cosmetic.id, Modifier.fillMaxSize())
                    if (e.equipped) SceneAmbience(e.cosmetic.id, Modifier.fillMaxSize())
                } else {
                    if (e.equipped) StageLight(Modifier.matchParentSize(), Color.White)
                    Box(Modifier.fillMaxSize().padding(bottom = 2.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth(0.86f).aspectRatio(1f)) {
                            Image(painterResource(coatDrawable(R.drawable.cat_happy, LocalCatCoat.current)), null, Modifier.fillMaxSize())
                            CatOutfit(
                                R.drawable.cat_happy,
                                hatId = e.cosmetic.id.takeIf { e.cosmetic.category == CosmeticCategory.HAT },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(e.cosmetic.nameResId), style = MaterialTheme.typography.titleSmall,
                color = if (e.equipped) contentOn(c.butter) else c.ink, textAlign = TextAlign.Center, maxLines = 2,
                modifier = Modifier.height(40.dp)
            )
            when {
                e.equipped && !scene -> KittieTag(stringResource(R.string.wardrobe_remove), color = c.card)
                e.equipped -> KittieTag(stringResource(R.string.wardrobe_equipped), color = c.card)
                e.owned -> KittieTag(stringResource(R.string.wardrobe_wear), color = c.mint)
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CoinIcon(size = 16.dp); Spacer(Modifier.width(4.dp))
                    Text(
                        e.cosmetic.price.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (e.canAfford) c.ink else c.inkSoft
                    )
                }
            }
        }
    }
}
