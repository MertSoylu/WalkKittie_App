package com.mert.paticat.ui.screens.activities

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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
                Triple(Activity.FISHING, R.string.act_fishing to stringResource(R.string.act_fishing_body), c.sky),
                Triple(Activity.TRAIL, R.string.act_trail to stringResource(R.string.act_trail_body, EconomyConfig.TRAIL_DAILY_GOLD), c.mint),
                Triple(Activity.FIREFLY, R.string.act_firefly to stringResource(R.string.act_firefly_body, 45, EconomyConfig.FIREFLY_DAILY_GOLD_CAP), Color(0xFF2E3F66)),
                Triple(Activity.PURR, R.string.act_purr to stringResource(R.string.act_purr_body), c.blush),
            )
            cards.forEachIndexed { i, (act, txt, col) ->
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
                            Modifier.fillMaxWidth().height(118.dp).padding(10.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            Vignette(act, col)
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

/** Small looping illustration per activity. */
@Composable
private fun Vignette(act: Activity, base: Color) {
    val c = Kittie.colors
    val t = rememberInfiniteTransition(label = "vig")
    val loop by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "l")
    val bob by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "b")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        when (act) {
            Activity.FISHING -> {
                drawRect(Brush.verticalGradient(listOf(c.sky.copy(alpha = 0.55f), c.sky)))
                for (i in 0..3) {
                    val y = h * (0.35f + i * 0.17f); val o = sin(loop * 6.28f + i) * 12.dp.toPx()
                    drawLine(Color.White.copy(alpha = 0.6f), Offset(w * 0.1f + o, y), Offset(w * 0.4f + o, y), 2.dp.toPx())
                }
                val bob0 = Offset(w * 0.62f, h * 0.55f + bob * 4.dp.toPx())
                drawLine(c.line, Offset(w * 0.9f, h * 0.05f), bob0, 1.5.dp.toPx())
                drawCircle(Color(0xFFE2574C), 7.dp.toPx(), bob0)
                drawCircle(c.line, 7.dp.toPx(), bob0, style = Stroke(1.5.dp.toPx()))
                drawCircle(Color.White.copy(alpha = 0.5f * (1 - loop)), 10.dp.toPx() + loop * 22.dp.toPx(), bob0.copy(y = h * 0.58f), style = Stroke(1.5.dp.toPx()))
            }
            Activity.TRAIL -> {
                drawRect(c.mint.copy(alpha = 0.7f))
                val cell = h / 3
                val cols = (w / cell).toInt() + 1
                for (r in 0 until 3) for (k in 0 until cols) {
                    val tl = Offset(k * cell + 4, r * cell + 4)
                    drawRoundRect(c.card.copy(alpha = 0.7f), tl, Size(cell - 8, cell - 8), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
                }
                val lit = (loop * cols).toInt()
                for (k in 0..lit.coerceAtMost(cols - 1)) {
                    drawLine(c.tangerine, Offset(k * cell, h * 0.5f), Offset((k + 1) * cell, h * 0.5f), 7.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                }
                drawPaw(Offset((lit + 0.5f) * cell, h * 0.5f), 16.dp.toPx(), c.ink)
            }
            Activity.FIREFLY -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF14233F), base)))
                for (i in 0 until 9) {
                    val x = ((i * 0.13f + loop * (0.05f + i % 3 * 0.02f)) % 1f) * w
                    val y = h * (0.2f + 0.6f * ((sin(loop * 6.28f + i * 1.7f) + 1) / 2))
                    val g = 0.4f + 0.6f * ((sin(loop * 12.56f + i) + 1) / 2)
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFF7E27A).copy(alpha = 0.55f * g), Color.Transparent), Offset(x, y), 16.dp.toPx()), 16.dp.toPx(), Offset(x, y))
                    drawCircle(Color(0xFFFFF4B0).copy(alpha = g), 3.dp.toPx(), Offset(x, y))
                }
            }
            Activity.PURR -> {
                drawRect(c.blush.copy(alpha = 0.55f))
                val r = h * (0.22f + 0.1f * bob)
                for (k in 3 downTo 1) drawCircle(Color.White.copy(alpha = 0.18f * k), r * (1 + k * 0.35f), Offset(w / 2, h / 2))
                drawCircle(c.card, r, Offset(w / 2, h / 2))
                drawCircle(c.line, r, Offset(w / 2, h / 2), style = Stroke(2.dp.toPx()))
                zzz(Offset(w / 2 + r, h / 2 - r), loop, c.ink)
            }
        }
    }
}

private fun DrawScope.zzz(origin: Offset, t: Float, col: Color) {
    for (i in 0..2) {
        val p = (t + i / 3f) % 1f
        val s = (6 + i * 3).dp.toPx() * (0.6f + p)
        val o = origin + Offset(p * 26.dp.toPx(), -p * 30.dp.toPx())
        val a = 1f - p
        drawPath(Path().apply {
            moveTo(o.x, o.y); lineTo(o.x + s, o.y); lineTo(o.x, o.y + s); lineTo(o.x + s, o.y + s)
        }, col.copy(alpha = a), style = Stroke(2.dp.toPx()))
    }
}
