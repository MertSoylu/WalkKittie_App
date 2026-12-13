package com.mert.paticat.ui.screens.cat

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mert.paticat.R
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.CoinIcon
import com.mert.paticat.ui.designsystem.CoinPill
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieSheet
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.KittieToastHost
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.StageLight
import com.mert.paticat.ui.designsystem.ToastData
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.screens.activities.TokenGlyph
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.contentOn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopSheet(
    state: CatUiState,
    onDismiss: () -> Unit,
    onBuy: (String) -> Unit,
    onBuyAndFeed: (String) -> Unit,
    onBuyFreeze: () -> Unit,
    onBuyToken: () -> Unit,
    toast: ToastData?,
) {
    val c = Kittie.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val catHungry = state.hunger < 80
    KittieSheet(onDismiss = onDismiss, sheetState = sheetState) {
        Box {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.ui_shop_title), style = MaterialTheme.typography.headlineMedium, color = c.ink)
                        Text(stringResource(R.string.ui_shop_subtitle), style = MaterialTheme.typography.bodySmall, color = c.inkSoft)
                    }
                    CoinPill(state.coins)
                }
                Spacer(Modifier.height(18.dp))
                state.shop.forEachIndexed { i, e ->
                    ShopRow(
                        e = e,
                        showQuickFeed = catHungry && e.canAfford && !e.isFull,
                        onBuy = { onBuy(e.item.id) },
                        onBuyAndFeed = { onBuyAndFeed(e.item.id) },
                        modifier = Modifier.dropIn(i, key = "shop")
                    )
                    Spacer(Modifier.height(12.dp))
                }

                // Paw Shield (Streak Freeze) item
                val freezeFull = state.streakFreezes >= UserPreferencesRepository.MAX_STREAK_FREEZES
                val canAffordFreeze = state.coins >= EconomyConfig.STREAK_FREEZE_PRICE
                StickerSurface(
                    Modifier.fillMaxWidth().dropIn(state.shop.size, key = "shop"),
                    color = c.sky,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, null, tint = contentOn(c.sky), modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.freeze_title) + " · " + stringResource(R.string.freeze_count, state.streakFreezes),
                                style = MaterialTheme.typography.titleMedium,
                                color = contentOn(c.sky)
                            )
                            Text(stringResource(R.string.freeze_desc), style = MaterialTheme.typography.bodySmall, color = contentOn(c.sky).copy(alpha = 0.85f))
                        }
                        Spacer(Modifier.width(8.dp))
                        KittieButton(
                            text = if (freezeFull) stringResource(R.string.ui_shop_full) else "${EconomyConfig.STREAK_FREEZE_PRICE}",
                            onClick = onBuyFreeze,
                            enabled = !freezeFull && canAffordFreeze,
                            color = c.card,
                            size = ButtonSize.Small
                        )
                    }
                }

                // Paw token: the repeatable gold sink, a few per day
                Spacer(Modifier.height(12.dp))
                val tokensLeft = (EconomyConfig.PLAY_TOKEN_DAILY_LIMIT - state.tokensBoughtToday).coerceAtLeast(0)
                val canAffordToken = state.coins >= EconomyConfig.PLAY_TOKEN_PRICE
                StickerSurface(
                    Modifier.fillMaxWidth().dropIn(state.shop.size + 1, key = "shop"),
                    color = c.mint,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TokenGlyph(Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.tokens_label) + " · " + stringResource(R.string.token_buy_left, tokensLeft),
                                style = MaterialTheme.typography.titleMedium,
                                color = contentOn(c.mint)
                            )
                            Text(
                                stringResource(R.string.token_buy_desc, EconomyConfig.PLAY_TOKEN_DAILY_LIMIT),
                                style = MaterialTheme.typography.bodySmall,
                                color = contentOn(c.mint).copy(alpha = 0.85f)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        KittieButton(
                            text = if (tokensLeft == 0) stringResource(R.string.token_buy_limit) else "${EconomyConfig.PLAY_TOKEN_PRICE}",
                            onClick = onBuyToken,
                            enabled = tokensLeft > 0 && canAffordToken,
                            color = c.card,
                            size = ButtonSize.Small
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))
            }
            KittieToastHost(toast, Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
private fun ShopRow(
    e: ShopEntry,
    showQuickFeed: Boolean,
    onBuy: () -> Unit,
    onBuyAndFeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Kittie.colors
    StickerSurface(modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StickerSurface(color = c.paperDeep, corner = 18.dp, elevation = 0.dp, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(60.dp).padding(4.dp), contentAlignment = Alignment.Center) {
                        StageLight(Modifier.matchParentSize(), c.butter, glints = false)
                        Image(painterResource(e.item.iconRes), contentDescription = stringResource(e.item.nameResId), modifier = Modifier.fillMaxSize())
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(e.item.nameResId), style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KittieTag("+${e.item.hungerRestore}", color = c.tangerine, icon = Icons.Rounded.Restaurant)
                        KittieTag("+${e.item.moodBoost}", color = c.teal, icon = Icons.Rounded.Favorite)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.ui_shop_owned, e.owned, EconomyConfig.MAX_INVENTORY_PER_ITEM),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSoft
                    )
                }
                Spacer(Modifier.width(10.dp))
                StickerSurface(
                    color = if (e.canAfford && !e.isFull) c.butter else c.paperDeep,
                    corner = 16.dp, elevation = if (e.canAfford && !e.isFull) 4.dp else 1.dp,
                    onClick = onBuy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoinIcon(size = 18.dp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (e.isFull) stringResource(R.string.ui_shop_full) else "${e.item.price}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (e.canAfford && !e.isFull) c.onAccent else c.inkSoft
                        )
                    }
                }
            }
            if (showQuickFeed) {
                Spacer(Modifier.height(8.dp))
                KittieButton(
                    text = stringResource(R.string.shop_buy_and_feed) + " · ${e.item.price}",
                    onClick = onBuyAndFeed,
                    color = c.tangerine,
                    size = ButtonSize.Small,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
