package com.mert.paticat.ui.screens.activities

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.CoinPill
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.KittieDialog
import com.mert.paticat.ui.designsystem.KittieIconButton
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.PaperBackground
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.drawPaw
import com.mert.paticat.ui.designsystem.rememberFrameSeconds
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.domain.model.CatState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.StrokeCap
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.contentOn
import kotlin.math.sin

enum class Activity { FISHING, TRAIL, FIREFLY, PURR }

/** Hub: four postcard-like stickers, each with its own tiny living vignette. */
@Composable
fun ActivitiesScreen(
    onBack: () -> Unit,
    onOpen: (Activity) -> Unit,
    onOpenWalk: () -> Unit = {},
    viewModel: ActivitiesViewModel = hiltViewModel()
) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshOnResume()
        onPauseOrDispose {}
    }
    val c = Kittie.colors
    var showTokenInfo by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        PaperBackground()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().navigationBarsPadding().padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KittieIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), onBack)
                Spacer(Modifier.weight(1f))
                TokenPill(s.tokens, onClick = { showTokenInfo = true })
                Spacer(Modifier.width(8.dp))
                CoinPill(s.coins)
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.act_title), style = MaterialTheme.typography.displaySmall, color = c.ink, modifier = Modifier.dropIn(0))
            Text(stringResource(R.string.act_subtitle), style = MaterialTheme.typography.bodyLarge, color = c.inkSoft, modifier = Modifier.dropIn(1))
            Spacer(Modifier.height(18.dp))

            val cards = listOf(
                Activity.FISHING to (R.string.act_fishing to stringResource(R.string.act_fishing_body)),
                Activity.TRAIL to (R.string.act_trail to stringResource(R.string.act_trail_body, EconomyConfig.TRAIL_DAILY_GOLD)),
                Activity.FIREFLY to (R.string.act_firefly to stringResource(R.string.act_firefly_body, 45, EconomyConfig.FIREFLY_DAILY_GOLD_CAP)),
                Activity.PURR to (R.string.act_purr to stringResource(R.string.act_purr_body)),
            )
            cards.forEachIndexed { i, (act, txt) ->
                val cost = when (act) {
                    Activity.FISHING -> stringResource(R.string.act_cost_token)
                    Activity.TRAIL -> if (s.puzzleSolvedToday) "✓" else stringResource(R.string.act_daily, EconomyConfig.TRAIL_DAILY_GOLD)
                    else -> stringResource(R.string.act_free)
                }
                StickerSurface(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp).dropIn(2 + i),
                    onClick = { onOpen(act) }
                ) {
                    Column {
                        Box(
                            Modifier.fillMaxWidth().height(144.dp).padding(10.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            Vignette(act, s.equippedHatId)
                            KittieTag(cost, Modifier.align(Alignment.TopEnd).padding(8.dp), color = c.card)
                        }
                        Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
                            Text(stringResource(txt.first), style = MaterialTheme.typography.titleLarge, color = c.ink)
                            Text(txt.second, style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
                        }
                    }
                }
            }
        }
    }

    if (showTokenInfo) {
        KittieDialog(
            title = stringResource(R.string.tokens_explain_title),
            onDismiss = { showTokenInfo = false }
        ) {
            Text(stringResource(R.string.tokens_explain_body, EconomyConfig.PLAY_TOKEN_PRICE, EconomyConfig.PLAY_TOKEN_DAILY_LIMIT), style = MaterialTheme.typography.bodyMedium, color = c.inkSoft)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KittieButton(stringResource(R.string.ui_ok), { showTokenInfo = false }, Modifier.weight(1f), color = c.card, size = ButtonSize.Medium)
                KittieButton(stringResource(R.string.tokens_go_walk), { showTokenInfo = false; onOpenWalk() }, Modifier.weight(1f), size = ButtonSize.Medium)
            }
        }
    }
}

@Composable
fun TokenPill(tokens: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = Kittie.colors
    val desc = stringResource(R.string.tokens_label) + ": " + tokens
    StickerSurface(
        modifier = modifier.height(44.dp).semantics(mergeDescendants = true) { contentDescription = desc },
        color = c.card,
        corner = 22.dp,
        elevation = 3.dp,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TokenGlyph(Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            RollingNumber(tokens, MaterialTheme.typography.titleMedium, c.ink)
        }
    }
}

/** The paw token coin used wherever play tokens appear. */
@Composable
fun TokenGlyph(modifier: Modifier = Modifier) {
    val c = Kittie.colors
    Canvas(modifier) {
        drawCircle(c.teal); drawCircle(c.line, style = Stroke(1.6.dp.toPx()))
        drawPaw(center, size.width * 0.66f, contentOn(c.teal))
    }
}


/** Each postcard previews the actual stage material and moving game pieces. */
@Composable
private fun Vignette(game: Activity, hat: String?) {
    val t by rememberFrameSeconds()
    Landscape(game, Modifier.fillMaxSize())
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (game) {
            Activity.PURR -> {
                Lotus(Modifier.size(118.dp), 0f, false) { 0.5f + 0.5f * sin(t) }
                LivingCat(CatState.HAPPY, 30, size = 72.dp, hatId = hat)
            }
            Activity.FIREFLY -> Canvas(Modifier.fillMaxSize()) {
                repeat(5) { i ->
                    val p = Offset(size.width * (0.12f + i * 0.185f), size.height * (0.56f + 0.15f * sin(i * 3f + t)))
                    lantern(p, if (i == 2) 3 else 1, t + i)
                }
            }
            Activity.FISHING -> Canvas(Modifier.fillMaxSize()) {
                val p = Offset(center.x, size.height * 0.65f + 3.dp.toPx() * sin(t * 2))
                val f = (t * 0.7f) % 1f
                val r = (18f + 34 * f).dp.toPx()
                drawOval(Color.White.copy(alpha = 1f - f), p - Offset(r, r * 0.26f),
                    Size(r * 2, r * 0.52f), style = Stroke(2.dp.toPx()))
                drawLine(Color(0xFF163549), Offset(size.width * 0.29f, 0f), p, 1.6.dp.toPx())
                drawCircle(Color(0xFF163549), 13.dp.toPx(), p)
                drawCircle(Color.White, 11.dp.toPx(), p)
                drawArc(Color(0xFFFF6457), 180f, 180f, true, p - Offset(11.dp.toPx(), 11.dp.toPx()),
                    Size(22.dp.toPx(), 22.dp.toPx()))
                flower(Offset(center.x * 1.55f, size.height * 0.8f), 10.dp.toPx(), Color.White)
            }
            Activity.TRAIL -> Canvas(Modifier.fillMaxSize()) {
                val side = minOf(size.width / 6f, size.height * 0.38f)
                val ink = Color(0xFF174345)
                repeat(5) { i ->
                    val p = center + Offset((i - 2f) * side, side * 0.24f)
                    val box = Size(side * 0.92f, side * 0.92f)
                    val top = p - Offset(box.width / 2, box.height / 2)
                    val lit = (t * 1.3f) % 6 >= i
                    drawRoundRect(ink, top + Offset(0f, 3.dp.toPx()), box, CornerRadius(10.dp.toPx()))
                    drawRoundRect(if (lit) Color(0xFFFFDB85) else Color(0xFF9CCDAD), top, box, CornerRadius(10.dp.toPx()))
                    drawLine(ink, p - Offset(side * 0.5f, 0f), p + Offset(side * 0.5f, 0f), side * 0.18f, StrokeCap.Round)
                    drawCircle(ink, side * 0.28f, p)
                    if (lit) drawPaw(p, side * 0.38f, Color(0xFFFFDB85))
                }
            }
        }
    }
}
