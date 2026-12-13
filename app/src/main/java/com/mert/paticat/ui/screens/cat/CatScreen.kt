package com.mert.paticat.ui.screens.cat

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.ShopItem
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.CoinPill
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieDialog
import com.mert.paticat.ui.designsystem.KittieMeter
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.KittieToastHost
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.SceneBackdrop
import com.mert.paticat.ui.designsystem.StageLight
import com.mert.paticat.ui.designsystem.SectionHeader
import com.mert.paticat.ui.designsystem.SpeechBubble
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.ToastData
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.screens.activities.TokenPill
import com.mert.paticat.ui.screens.main.BottomBarSpace
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.contentOn
import com.mert.paticat.ui.designsystem.SceneAmbience
import com.mert.paticat.ui.designsystem.rememberDeviceTilt
import com.mert.paticat.ui.theme.LocalReducedMotion
import androidx.compose.ui.graphics.drawscope.rotate
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class Flight(val id: Long, val iconRes: Int, val from: Offset, val itemId: String)

@Composable
fun CatScreen(onOpenActivities: () -> Unit = {}, viewModel: CatViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val activity = LocalActivity.current
    val haptics = LocalHapticFeedback.current

    LifecycleResumeEffect(Unit) {

        viewModel.refreshOnResume()

        onPauseOrDispose {}

    }


    var showShop by rememberSaveable { mutableStateOf(false) }
    var showWardrobe by rememberSaveable { mutableStateOf(false) }
    var hasPetted by rememberSaveable { mutableStateOf(false) }
    var petCycle by remember { mutableIntStateOf(0) }
    var bump by remember { mutableLongStateOf(0L) }
    var catCenter by remember { mutableStateOf(Offset.Zero) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val pantryPositions = remember { mutableStateMapOf<String, Offset>() }
    var flight by remember { mutableStateOf<Flight?>(null) }
    var overfeedCandidate by remember { mutableStateOf<PantryItem?>(null) }

    var activeBubble by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<ToastData?>(null) }
    var feedBurst by remember { mutableLongStateOf(0L) }
    var feedLabel by remember { mutableStateOf("") }
    val hungerLabel = stringResource(R.string.ui_hunger)
    val tilt by rememberDeviceTilt()
    val density = LocalDensity.current

    // Clear toast cleanly after display so opening Shop/Wardrobe never replays stale toasts!
    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(2600)
            toast = null
        }
    }

    val petLines = listOf(
        stringResource(R.string.cat_pet_1),
        stringResource(R.string.cat_pet_2),
        stringResource(R.string.cat_pet_3)
    )
    val userOrFriend = state.userName.ifBlank { stringResource(R.string.bond_tier_1) }
    val feedLines = mapOf(
        ShopItem.DRY_FOOD.id to stringResource(R.string.cat_feed_dry),
        ShopItem.CANNED_FOOD.id to stringResource(R.string.cat_feed_canned),
        ShopItem.TUNA.id to stringResource(R.string.cat_feed_tuna),
        ShopItem.PREMIUM_FEAST.id to stringResource(R.string.cat_feed_feast, userOrFriend)
    )
    val baseTexts = reactionTexts()

    LaunchedEffect(state.reactionId) {
        val r = state.reaction ?: return@LaunchedEffect
        val text = when (r) {
            CatReaction.PURR -> petLines[petCycle++ % petLines.size]
            CatReaction.YUM -> feedLines[state.lastFedItemId] ?: baseTexts[r].orEmpty()
            else -> baseTexts[r].orEmpty()
        }
        when (r) {
            CatReaction.PURR, CatReaction.YUM, CatReaction.PET_LIMIT, CatReaction.ALREADY_FULL -> {
                activeBubble = text
                if (r == CatReaction.PURR || r == CatReaction.YUM) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    bump = System.nanoTime()
                    if (r == CatReaction.YUM) {
                        val fed = ShopItem.ALL.find { it.id == state.lastFedItemId }
                        if (fed != null) {
                            feedLabel = "+${fed.hungerRestore} $hungerLabel"
                            feedBurst = System.nanoTime()
                        }
                    }
                } else {
                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                }
            }
            CatReaction.BOUGHT, CatReaction.COSMETIC_BOUGHT,
            CatReaction.EQUIPPED, CatReaction.UNEQUIPPED, CatReaction.FREEZE_BOUGHT, CatReaction.TOKEN_BOUGHT ->
                toast = ToastData(System.nanoTime(), text, Icons.Rounded.Favorite, c.mint)
            else -> toast = ToastData(System.nanoTime(), text, null, c.blush)
        }
        viewModel.consumeReaction()
        if (activeBubble != null) {
            delay(2800)
            activeBubble = null
        }
    }

    val idleLine = idleCatLine(state)
    val shownBubble = activeBubble ?: idleLine

    fun launchFeed(p: PantryItem) {
        if (flight != null) return
        val from = pantryPositions[p.item.id] ?: Offset.Zero
        if (state.hunger >= 100) viewModel.feed(p.item.id)
        else flight = Flight(System.nanoTime(), p.item.iconRes, from, p.item.id)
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
            // Header with Bond Tier tag!
            Row(Modifier.fillMaxWidth().dropIn(0), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.ui_cat_kicker).uppercase(LocalConfiguration.current.locales[0]),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkSoft
                        )
                        KittieTag(stringResource(state.bondTier.titleRes), color = c.butter)
                    }
                    Text(state.catName, style = MaterialTheme.typography.headlineLarge, color = c.ink)
                }
                CoinPill(state.coins)
            }
            Spacer(Modifier.height(16.dp))

            // STAGE
            StickerSurface(Modifier.fillMaxWidth().dropIn(1), color = stageColor(state.catState), corner = 34.dp, elevation = 6.dp) {
                Box(Modifier.fillMaxWidth().height(340.dp)) {
                    // Diorama: the painted scene (and its weather) drifts against device tilt
                    // while the cat stays in front — a little window into the cat's world.
                    AnimatedContent(
                        targetState = state.sceneId,
                        transitionSpec = { fadeIn(Motion.fade(500)).togetherWith(fadeOut(Motion.fade(500))) },
                        label = "scene"
                    ) { id ->
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val px = with(density) { 12.dp.toPx() }
                                    scaleX = 1.08f; scaleY = 1.08f
                                    translationX = tilt.x * px
                                    translationY = -tilt.y * px * 0.7f
                                }
                        ) {
                            SceneBackdrop(id, Modifier.fillMaxSize())
                            SceneAmbience(id, Modifier.fillMaxSize())
                        }
                    }
                    StageLight(Modifier.matchParentSize().graphicsLayer {
                        translationX = -tilt.x * 8.dp.toPx()
                    }, c.butter, glints = state.catState == CatState.EXCITED)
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
                        size = 240.dp,
                        bumpKey = bump,
                        hatId = state.equippedHatId,
                        bounceOnTap = false,
                        contentDescription = stringResource(R.string.ui_cat_pet_hint),
                        onTap = {
                            hasPetted = true
                            viewModel.pet()
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                            .graphicsLayer { translationX = -tilt.x * with(density) { 4.dp.toPx() } }
                            .onGloballyPositioned {
                                val b = it.boundsInRoot()
                                catCenter = Offset(b.center.x, b.top + b.height * 0.45f)
                            }
                    )

                    FeedBurst(feedBurst, feedLabel, Modifier.fillMaxSize())

                    // Contextual idle or active reaction bubble cleanly positioned above top-right
                    androidx.compose.animation.AnimatedVisibility(
                        visible = shownBubble.isNotBlank(),
                        enter = scaleIn(Motion.pop(), 0.5f, transformOrigin = TransformOrigin(0.3f, 1f)) + fadeIn(),
                        exit = scaleOut(targetScale = 0.8f) + fadeOut(),
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp, start = 124.dp)
                    ) {
                        SpeechBubble(shownBubble, Modifier.fillMaxWidth(), tailFraction = 0.35f)
                    }

                    // Tap to pet hint
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !hasPetted && activeBubble == null,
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
                            EmptyPantry(
                                onOpenShop = { showShop = true },
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(state.pantry, key = { _, p -> p.item.id }) { i, p ->
                                    PantryChip(
                                        item = p.item,
                                        quantity = p.quantity,
                                        modifier = Modifier
                                            .animateItem()
                                            .dropIn(i, key = p.item.id)
                                            .onGloballyPositioned { pantryPositions[p.item.id] = it.boundsInRoot().center },
                                        onClick = {
                                            if (state.hunger in 88..99 && p.item.hungerRestore >= 25) {
                                                overfeedCandidate = p
                                            } else {
                                                launchFeed(p)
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
                        Text(stringResource(R.string.act_subtitle), style = MaterialTheme.typography.bodySmall, color = contentOn(c.sky).copy(alpha = 0.85f))
                    }
                    Spacer(Modifier.width(10.dp))
                    TokenPill(state.playTokens)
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

        // Only mount screen toast when no modal sheet is open (avoids double-mount!)
        if (!showShop && !showWardrobe) {
            KittieToastHost(toast, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp))
        }
    }

    overfeedCandidate?.let { candidate ->
        KittieDialog(
            title = stringResource(R.string.pantry_overfeed_title, state.catName),
            onDismiss = { overfeedCandidate = null }
        ) {
            Text(
                stringResource(
                    R.string.pantry_overfeed_body,
                    state.hunger,
                    stringResource(candidate.item.nameResId),
                    candidate.item.hungerRestore
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkSoft
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KittieButton(stringResource(R.string.ui_cancel), { overfeedCandidate = null }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(
                    stringResource(R.string.pantry_feed_anyway),
                    onClick = { overfeedCandidate = null; launchFeed(candidate) },
                    modifier = Modifier.weight(1f),
                    size = ButtonSize.Medium
                )
            }
        }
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
            onBuyAndFeed = { id ->
                showShop = false
                viewModel.buyAndFeed(id)
            },
            onBuyFreeze = viewModel::buyStreakFreeze,
            onBuyToken = viewModel::buyPlayToken,
            toast = toast
        )
    }
}

@Composable
private fun idleCatLine(state: CatUiState): String {
    if (state.isLoading) return ""
    val name = state.userName.ifBlank { "" }
    return when {
        state.catState == CatState.HUNGRY -> stringResource(R.string.cat_idle_hungry)
        state.catState == CatState.EXCITED -> stringResource(R.string.cat_idle_excited)
        state.equippedHatId != null && LocalTime.now().minute % 2 == 0 -> stringResource(R.string.cat_idle_hat)
        else -> when (LocalTime.now().hour) {
            in 5..11 -> if (name.isNotBlank()) stringResource(R.string.cat_idle_morning, name) else stringResource(R.string.cat_idle_day)
            in 12..17 -> stringResource(R.string.cat_idle_day)
            in 18..22 -> stringResource(R.string.cat_idle_evening)
            else -> stringResource(R.string.cat_idle_night)
        }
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
    val ctrl = Offset((from.x + dest.x) / 2, minOf(from.y, dest.y) - with(density) { 160.dp.toPx() })
    val p = t.value
    val x = (1 - p) * (1 - p) * from.x + 2 * (1 - p) * p * ctrl.x + p * p * dest.x
    val y = (1 - p) * (1 - p) * from.y + 2 * (1 - p) * p * ctrl.y + p * p * dest.y
    val half = with(density) { 22.dp.toPx() }
    Image(
        painterResource(flight.iconRes), contentDescription = null,
        modifier = Modifier
            .size(44.dp)
            .offset { IntOffset((x - half).roundToInt(), (y - half).roundToInt()) }
            .graphicsLayer {
                rotationZ = p * 540f
                val s = 1f + 0.5f * sin(p * Math.PI).toFloat() - 0.6f * (p * p * p)
                scaleX = s; scaleY = s
                alpha = if (p > 0.92f) (1f - p) / 0.08f else 1f
            }
    )
}

private class Crumb(val angle: Float, val speed: Float, val spin: Float, val color: Int, val size: Float)

/**
 * "Nom!" — when food lands, crumbs spray from the cat's mouth and a "+12 Fullness" tag floats
 * up, so the player sees exactly what the meal did.
 */
@Composable
private fun FeedBurst(key: Long, label: String, modifier: Modifier) {
    if (key == 0L || LocalReducedMotion.current) return
    val c = Kittie.colors
    val t = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { t.animateTo(1f, tween(1400, easing = androidx.compose.animation.core.LinearEasing)) }
    val crumbs = remember(key) {
        List(16) {
            Crumb(
                angle = (-PI * (0.1 + 0.8 * Random.nextDouble())).toFloat(),
                speed = 0.5f + Random.nextFloat() * 0.7f,
                spin = Random.nextFloat() * 540f - 270f,
                color = it % 3,
                size = 6f + Random.nextFloat() * 4f
            )
        }
    }
    val palette = listOf(c.tangerine, c.butter, Color(0xFFB9824F))
    val p = t.value
    if (p >= 1f) return
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val o = Offset(size.width * 0.53f, size.height * 0.5f)
            val reach = size.minDimension * 0.42f
            val k = (p / 0.7f).coerceAtMost(1f)
            crumbs.forEach { cr ->
                val x = o.x + kotlin.math.cos(cr.angle) * reach * cr.speed * k
                val y = o.y + sin(cr.angle) * reach * cr.speed * k + k * k * size.height * 0.35f
                val a = 1f - ((p - 0.45f) / 0.3f).coerceIn(0f, 1f)
                rotate(cr.spin * k, pivot = Offset(x, y)) {
                    val tl = Offset(x - cr.size.dp.toPx() / 2, y - cr.size.dp.toPx() / 2)
                    val sz = androidx.compose.ui.geometry.Size(cr.size.dp.toPx(), cr.size.dp.toPx() * 0.8f)
                    drawRoundRect(palette[cr.color].copy(alpha = a), topLeft = tl, size = sz, cornerRadius = CornerRadius(2.dp.toPx()))
                    drawRoundRect(c.line.copy(alpha = a), topLeft = tl, size = sz, cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(1.2.dp.toPx()))
                }
            }
        }
        val rise = (p / 0.35f).coerceAtMost(1f)
        KittieTag(
            label,
            color = c.butter,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    translationX = 86.dp.toPx()
                    translationY = -rise * 56.dp.toPx() - p * 20.dp.toPx() + 10.dp.toPx()
                    val s = if (p < 0.12f) 0.5f + p / 0.12f * 0.65f else 1.15f - 0.15f * ((p - 0.12f) / 0.2f).coerceAtMost(1f)
                    scaleX = s; scaleY = s
                    alpha = 1f - ((p - 0.75f) / 0.25f).coerceIn(0f, 1f)
                    rotationZ = -4f
                }
        )
    }
}

@Composable
private fun MeterRow(label: String, value: Int, color: Color, warn: Boolean) {
    val c = Kittie.colors
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
            val trPercent = LocalConfiguration.current.locales[0].language == "tr"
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
private fun PantryChip(item: ShopItem, quantity: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    Box(modifier) {
        StickerSurface(color = c.paperDeep, corner = 22.dp, elevation = 4.dp, onClick = onClick, contentAlignment = Alignment.Center) {
            Column(
                Modifier.width(82.dp).padding(top = 8.dp, bottom = 6.dp, start = 6.dp, end = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painterResource(item.iconRes),
                    contentDescription = stringResource(item.nameResId),
                    modifier = Modifier.size(54.dp)
                )
                Text("+${item.hungerRestore}", style = MaterialTheme.typography.labelSmall, color = c.inkSoft)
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
private fun EmptyPantry(onOpenShop: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kittie.colors
    Box(
        modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.paperDeep.copy(alpha = 0.6f))
            .clickable(onClick = onOpenShop),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(
                c.inkFaint, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))),
                cornerRadius = CornerRadius(20.dp.toPx())
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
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
    return animateColorAsState(target, Motion.fade(600), label = "stage").value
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
    CatReaction.UNEQUIPPED to stringResource(R.string.react_unequipped),
    CatReaction.YUM to stringResource(R.string.ui_react_yum),
    CatReaction.PET_LIMIT to stringResource(R.string.ui_react_pet_limit),
    CatReaction.ALREADY_FULL to stringResource(R.string.ui_react_full),
    CatReaction.BOUGHT to stringResource(R.string.ui_react_bought),
    CatReaction.NOT_ENOUGH_GOLD to stringResource(R.string.ui_react_no_gold),
    CatReaction.PANTRY_FULL to stringResource(R.string.ui_react_pantry_full),
    CatReaction.FREEZE_BOUGHT to stringResource(R.string.freeze_bought),
    CatReaction.TOKEN_BOUGHT to stringResource(R.string.token_bought),
    CatReaction.TOKEN_LIMIT to stringResource(R.string.token_limit_reached),
)
