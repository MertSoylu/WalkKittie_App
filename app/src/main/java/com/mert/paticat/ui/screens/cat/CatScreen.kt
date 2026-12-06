package com.mert.paticat.ui.screens.cat

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import com.mert.paticat.ui.theme.contentOn
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.designsystem.CoinPill
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieMeter
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.KittieToastHost
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.SectionHeader
import com.mert.paticat.ui.designsystem.SpeechBubble
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.ToastData
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.designsystem.squishable
import com.mert.paticat.ui.screens.main.BottomBarSpace
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** A food emoji in flight from the pantry to the cat's mouth. */
private data class Flight(val id: Long, val iconRes: Int, val from: Offset, val itemId: String)

@Composable
fun CatScreen(onOpenActivities: () -> Unit = {}, viewModel: CatViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current

    var showShop by rememberSaveable { mutableStateOf(false) }
    var showWardrobe by rememberSaveable { mutableStateOf(false) }
    var hasPetted by rememberSaveable { mutableStateOf(false) }
    var bump by remember { mutableLongStateOf(0L) }
    var catCenter by remember { mutableStateOf(Offset.Zero) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val pantryPositions = remember { mutableStateMapOf<String, Offset>() }
    var flight by remember { mutableStateOf<Flight?>(null) }

    // Reaction → bubble text / toast
    var bubble by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<ToastData?>(null) }
    val texts = reactionTexts()
    LaunchedEffect(state.reactionId) {
        val r = state.reaction ?: return@LaunchedEffect
        val t = texts[r] ?: ""
        when (r) {
            CatReaction.PURR, CatReaction.YUM, CatReaction.PET_LIMIT, CatReaction.ALREADY_FULL -> {
                bubble = t
                if (r == CatReaction.PURR || r == CatReaction.YUM) bump = System.nanoTime()
            }
            CatReaction.BOUGHT, CatReaction.AD_REWARD, CatReaction.COSMETIC_BOUGHT, CatReaction.EQUIPPED ->
                toast = ToastData(System.nanoTime(), t, Icons.Rounded.Favorite, c.mint)
            else -> toast = ToastData(System.nanoTime(), t, null, c.blush)
        }
        viewModel.consumeReaction()
        if (bubble != null) { delay(2600); bubble = null }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOrigin = it.positionInRoot() }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            // Header
            Row(Modifier.fillMaxWidth().dropIn(0), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ui_cat_kicker).uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
                    Text(state.catName, style = MaterialTheme.typography.headlineLarge, color = c.ink)
                }
                CoinPill(state.coins)
            }
            Spacer(Modifier.height(16.dp))

            // STAGE
            StickerSurface(Modifier.fillMaxWidth().dropIn(1), color = stageColor(state.catState), corner = 34.dp, elevation = 6.dp) {
                Box(Modifier.fillMaxWidth().height(340.dp)) {
                    AnimatedContent(
                        targetState = state.sceneId,
                        transitionSpec = { fadeIn(Motion.fade(500)).togetherWith(fadeOut(Motion.fade(500))) },
                        label = "scene"
                    ) { id ->
                        com.mert.paticat.ui.designsystem.SceneBackdrop(id, Modifier.fillMaxSize())
                    }
                    // mood chip
                    AnimatedContent(
                        targetState = state.catState,
                        transitionSpec = { (scaleIn(Motion.pop(), 0.7f) + fadeIn()).togetherWith(scaleOut() + fadeOut()) },
                        modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
                        label = "moodChip"
                    ) { s -> KittieTag(moodLabel(s), color = c.card) }

                    LivingCat(
                        state = state.catState,
                        hunger = state.hunger,
                        size = 250.dp,
                        bumpKey = bump,
                        hatId = state.equippedHatId,
                        collarId = state.equippedCollarId,
                        onTap = {
                            hasPetted = true
                            viewModel.pet()
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                            .onGloballyPositioned {
                                val b = it.boundsInRoot()
                                catCenter = Offset(b.center.x, b.top + b.height * 0.45f)
                            }
                    )

                    // bubble above the cat
                    androidx.compose.animation.AnimatedVisibility(
                        visible = bubble != null,
                        enter = scaleIn(Motion.pop(), 0.5f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.3f, 1f)) + fadeIn(),
                        exit = scaleOut(targetScale = 0.8f) + fadeOut(),
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 14.dp)
                    ) {
                        SpeechBubble(bubble ?: "", Modifier.width(170.dp), tailFraction = 0.25f)
                    }

                    // hint
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !hasPetted,
                        enter = fadeIn(Motion.fade(400, 900)),
                        exit = fadeOut() + scaleOut(targetScale = 0.8f),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
                    ) {
                        Row(
                            Modifier.clip(CircleShape).background(c.card.copy(alpha = 0.92f)).border(1.5.dp, c.line, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.TouchApp, null, tint = c.ink, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.ui_cat_pet_hint), style = MaterialTheme.typography.labelMedium, color = c.ink)
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // METERS
            StickerSurface(Modifier.fillMaxWidth().dropIn(2), contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    MeterRow(stringResource(R.string.ui_hunger), state.hunger, c.tangerine, warn = state.hunger < 25)
                    MeterRow(stringResource(R.string.ui_mood), state.mood, c.teal, warn = state.mood < 35)
                }
            }

            Spacer(Modifier.height(18.dp))

            // PANTRY
            StickerSurface(Modifier.fillMaxWidth().dropIn(3), contentPadding = PaddingValues(vertical = 18.dp)) {
                Column {
                    SectionHeader(stringResource(R.string.ui_pantry_title), Modifier.padding(horizontal = 14.dp)) {
                        Icon(Icons.Rounded.Inventory2, null, tint = c.inkSoft)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.ui_pantry_hint), style = MaterialTheme.typography.bodySmall, color = c.inkSoft,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    AnimatedContent(state.pantry.isEmpty(), label = "pantry") { empty ->
                        if (empty) {
                            EmptyPantry(Modifier.padding(horizontal = 18.dp))
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(state.pantry, key = { _, p -> p.item.id }) { i, p ->
                                    PantryChip(
                                        iconRes = p.item.iconRes,
                                        quantity = p.quantity,
                                        modifier = Modifier
                                            .animateItem()
                                            .dropIn(i, key = p.item.id)
                                            .onGloballyPositioned { pantryPositions[p.item.id] = it.boundsInRoot().center },
                                        onClick = {
                                            if (flight == null) {
                                                val from = pantryPositions[p.item.id] ?: Offset.Zero
                                                if (state.hunger >= 100) viewModel.feed(p.item.id)
                                                else flight = Flight(System.nanoTime(), p.item.iconRes, from, p.item.id)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth().dropIn(4), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KittieButton(
                    text = stringResource(R.string.shop_tab_food),
                    onClick = { showShop = true },
                    icon = Icons.Rounded.Storefront,
                    modifier = Modifier.weight(1f)
                )
                KittieButton(
                    text = stringResource(R.string.cat_wardrobe),
                    onClick = { showWardrobe = true },
                    icon = Icons.Rounded.Checkroom,
                    color = c.teal,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(14.dp))
            StickerSurface(
                Modifier.fillMaxWidth().dropIn(5),
                color = c.sky,
                onClick = onOpenActivities,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.cat_play), style = MaterialTheme.typography.titleLarge, color = contentOn(c.sky))
                        Text(stringResource(R.string.act_subtitle), style = MaterialTheme.typography.bodySmall, color = contentOn(c.sky).copy(alpha = 0.8f))
                    }
                    com.mert.paticat.ui.screens.activities.TokenPill(state.playTokens)
                }
            }
            Spacer(Modifier.height(BottomBarSpace))
        }

        // Food flight overlay
        flight?.let { f ->
            FoodFlight(
                flight = f,
                to = catCenter,
                rootOrigin = rootOrigin,
                onArrive = {
                    viewModel.feed(f.itemId)
                    flight = null
                }
            )
        }

        KittieToastHost(toast, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp))
    }

    if (showWardrobe) {
        WardrobeSheet(
            state = state,
            onDismiss = { showWardrobe = false },
            onBuy = viewModel::buyCosmetic,
            onEquip = viewModel::equip,
            coat = viewModel.coat.collectAsStateWithLifecycle().value,
            onCoat = viewModel::setCoat,
            toast = toast
        )
    }

    if (showShop) {
        ShopSheet(
            state = state,
            onDismiss = { showShop = false },
            onBuy = viewModel::buy,
            onWatchAd = { activity?.let(viewModel::watchAdForGold) },
            toast = toast
        )
    }
}

@Composable
private fun FoodFlight(flight: Flight, to: Offset, rootOrigin: Offset, onArrive: () -> Unit) {
    val t = remember(flight.id) { Animatable(0f) }
    val density = LocalDensity.current
    LaunchedEffect(flight.id) {
        t.animateTo(1f, tween(620, easing = Motion.Emphasized))
        onArrive()
    }
    val from = flight.from - rootOrigin
    val dest = to - rootOrigin
    // quadratic bezier with a high control point → a lob
    val ctrl = Offset((from.x + dest.x) / 2, minOf(from.y, dest.y) - with(density) { 160.dp.toPx() })
    val p = t.value
    val x = (1 - p) * (1 - p) * from.x + 2 * (1 - p) * p * ctrl.x + p * p * dest.x
    val y = (1 - p) * (1 - p) * from.y + 2 * (1 - p) * p * ctrl.y + p * p * dest.y
    val half = with(density) { 22.dp.toPx() }
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(flight.iconRes), contentDescription = null,
        modifier = Modifier
            .size(44.dp)
            .offset { IntOffset((x - half).roundToInt(), (y - half).roundToInt()) }
            .graphicsLayer {
                rotationZ = p * 540f
                val s = 1f + 0.5f * kotlin.math.sin(p * Math.PI).toFloat() - 0.6f * (p * p * p)
                scaleX = s; scaleY = s
                alpha = if (p > 0.92f) (1f - p) / 0.08f else 1f
            }
    )
}

@Composable
private fun MeterRow(label: String, value: Int, color: Color, warn: Boolean) {
    val c = Kittie.colors
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
            val trPercent = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "tr"
            RollingNumber(
                value, MaterialTheme.typography.titleMedium, if (warn) c.blush else c.ink,
                prefix = if (trPercent) "%" else "", suffix = if (trPercent) "" else "%"
            )
        }
        Spacer(Modifier.height(8.dp))
        KittieMeter(value / 100f, color, warn = warn)
    }
}

@Composable
private fun PantryChip(iconRes: Int, quantity: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    Box(modifier) {
        StickerSurface(color = c.paperDeep, corner = 22.dp, elevation = 4.dp, onClick = onClick, contentAlignment = Alignment.Center) {
            Box(Modifier.size(72.dp).padding(8.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(iconRes), contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        }
        AnimatedContent(
            targetState = quantity,
            transitionSpec = { (scaleIn(Motion.pop(), 0.4f) + fadeIn()).togetherWith(scaleOut(targetScale = 1.4f) + fadeOut()) },
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp),
            label = "qty"
        ) { q ->
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(c.tangerine).border(2.dp, c.line, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("$q", style = MaterialTheme.typography.labelMedium, color = c.onAccent) }
        }
    }
}

@Composable
private fun EmptyPantry(modifier: Modifier = Modifier) {
    val c = Kittie.colors
    Box(
        modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.paperDeep.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(
                c.inkFaint, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx())
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LunchDining, null, tint = c.inkSoft)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.ui_pantry_empty), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun stageColor(s: CatState): Color {
    val c = Kittie.colors
    val target = when (s) {
        CatState.EXCITED -> c.butter
        CatState.HAPPY -> c.sky
        CatState.HUNGRY -> c.blush
        CatState.SAD -> c.paperDeep
    }
    return androidx.compose.animation.animateColorAsState(target, Motion.fade(600), label = "stage").value
}

@Composable
private fun moodLabel(s: CatState): String = stringResource(
    when (s) {
        CatState.EXCITED -> R.string.ui_mood_excited
        CatState.HAPPY -> R.string.ui_mood_happy
        CatState.HUNGRY -> R.string.ui_mood_hungry
        CatState.SAD -> R.string.ui_mood_sad
    }
)

@Composable
private fun reactionTexts(): Map<CatReaction, String> = mapOf(
    CatReaction.PURR to stringResource(R.string.ui_react_purr),
    CatReaction.COSMETIC_BOUGHT to stringResource(R.string.react_cosmetic_bought),
    CatReaction.EQUIPPED to stringResource(R.string.react_equipped),
    CatReaction.YUM to stringResource(R.string.ui_react_yum),
    CatReaction.PET_LIMIT to stringResource(R.string.ui_react_pet_limit),
    CatReaction.ALREADY_FULL to stringResource(R.string.ui_react_full),
    CatReaction.BOUGHT to stringResource(R.string.ui_react_bought),
    CatReaction.NOT_ENOUGH_GOLD to stringResource(R.string.ui_react_no_gold),
    CatReaction.PANTRY_FULL to stringResource(R.string.ui_react_pantry_full),
    CatReaction.AD_REWARD to stringResource(R.string.ui_react_ad_reward),
    CatReaction.AD_FAILED to stringResource(R.string.ui_react_ad_failed),
)
