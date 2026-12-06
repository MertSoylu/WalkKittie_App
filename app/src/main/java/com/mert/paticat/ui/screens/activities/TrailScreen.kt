package com.mert.paticat.ui.screens.activities

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.Dir
import com.mert.paticat.domain.model.TileType
import com.mert.paticat.domain.model.TrailPuzzle
import com.mert.paticat.ui.designsystem.ConfettiBurst
import com.mert.paticat.ui.designsystem.KittieTag
import com.mert.paticat.ui.designsystem.LivingCat
import com.mert.paticat.ui.designsystem.PaperBackground
import com.mert.paticat.ui.designsystem.RollingNumber
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.designsystem.drawPaw
import com.mert.paticat.ui.designsystem.dropIn
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Cells reachable from the entrance (left edge of cell 0) through matching connections, in BFS order. */
private fun litCells(p: TrailPuzzle, rot: List<Int>): List<Int> {
    val n = p.size
    val conns = { i: Int -> TrailPuzzle.connections(p.tiles[i], rot[i]) }
    if (Dir.LEFT !in conns(0)) return emptyList()
    val order = mutableListOf(0); val seen = BooleanArray(n * n).also { it[0] = true }
    var k = 0
    while (k < order.size) {
        val cell = order[k++]; val r = cell / n; val col = cell % n
        for (d in conns(cell)) {
            val nr = r + d.dRow; val nc = col + d.dCol
            if (nr !in 0 until n || nc !in 0 until n) continue
            val nb = nr * n + nc
            if (!seen[nb] && d.opposite() in conns(nb)) { seen[nb] = true; order += nb }
        }
    }
    return order
}

@Composable
fun TrailScreen(onBack: () -> Unit, viewModel: ActivitiesViewModel = hiltViewModel()) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val c = Kittie.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val puzzle = remember { TrailPuzzle.generate(viewModel.puzzleSeed()) }
    val n = puzzle.size
    val rot = remember { mutableStateListOf<Int>().apply { addAll(puzzle.initialRotations.toList()) } }
    val angles = remember { List(n * n) { Animatable(puzzle.initialRotations[it] * 90f) } }
    var moves by remember { mutableIntStateOf(0) }
    var solved by remember { mutableStateOf(false) }
    val lit by remember { derivedStateOf { litCells(puzzle, rot) } }
    val litSet = lit.toSet()

    // celebration: tiles pulse one by one along the path
    val wave = remember { Animatable(-1f) }
    LaunchedEffect(solved) {
        if (!solved) return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.puzzleSolved(moves)
        wave.animateTo(lit.size + 3f, tween(110 * (lit.size + 3)))
    }

    Box(Modifier.fillMaxSize()) {
        PaperBackground()
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ActivityTopBar(onBack, s.tokens, s.coins)
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.act_trail), style = MaterialTheme.typography.headlineMedium, color = c.ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RollingNumber(moves, MaterialTheme.typography.titleMedium, c.inkSoft)
                Text(" " + stringResource(R.string.trail_moves, moves).substringAfter(' '), style = MaterialTheme.typography.titleMedium, color = c.inkSoft)
            }
            Spacer(Modifier.height(16.dp))

            StickerSurface(Modifier.fillMaxWidth().aspectRatio(1f).dropIn(1), color = c.mint, contentPadding = PaddingValues(10.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until n) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (col in 0 until n) {
                            val i = r * n + col
                            val order = lit.indexOf(i)
                            val pulse = if (solved && order >= 0) (1f - kotlin.math.abs(wave.value - order).coerceAtMost(1f)) else 0f
                            Tile(
                                type = puzzle.tiles[i],
                                angle = angles[i].value,
                                lit = i in litSet,
                                pulse = pulse,
                                start = i == 0, end = i == n * n - 1,
                                modifier = Modifier.weight(1f).fillMaxSize(),
                                onTap = {
                                    if (solved || puzzle.tiles[i] == TileType.EMPTY) return@Tile
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    rot[i] = (rot[i] + 1) % 4
                                    moves++
                                    val target = angles[i].targetValue + 90f
                                    scope.launch { angles[i].animateTo(target, Motion.jelly()) }
                                    if (puzzle.isSolved(rot.toIntArray())) scope.launch { delay(260); solved = true }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LivingCat(if (solved) CatState.EXCITED else CatState.HAPPY, 80, size = 110.dp, hearts = solved, bumpKey = if (solved) 1L else 0L)
                    Spacer(Modifier.width(10.dp))
                    StickerSurface(contentPadding = PaddingValues(14.dp), color = if (solved) c.butter else c.card) {
                        Text(
                            when {
                                solved && !s.puzzleSolvedToday -> stringResource(R.string.trail_solved) + "\n" + stringResource(R.string.trail_reward_today)
                                solved || s.puzzleSolvedToday -> if (solved) stringResource(R.string.trail_solved) else stringResource(R.string.trail_already)
                                else -> stringResource(R.string.trail_hint)
                            },
                            style = MaterialTheme.typography.titleSmall, color = c.ink, textAlign = TextAlign.Start
                        )
                    }
                }
            }
        }
        if (solved) ConfettiBurst(trigger = solved, origin = Offset(0.85f, 0.6f))
    }
}

/** One stone tile; the path is drawn in base orientation and the whole canvas rotates with spring overshoot. */
@Composable
private fun Tile(
    type: TileType, angle: Float, lit: Boolean, pulse: Float, start: Boolean, end: Boolean,
    modifier: Modifier, onTap: () -> Unit,
) {
    val c = Kittie.colors
    val pathColor by animateColorAsState(if (lit) c.tangerine else c.inkFaint, tween(260), label = "path")
    val lift by animateFloatAsState(if (lit) 1f else 0f, Motion.pop(), label = "lift")
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .graphicsLayer { scaleX = 1f + pulse * 0.12f; scaleY = 1f + pulse * 0.12f }
            .clickable(interaction, null, onClick = onTap)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = CornerRadius(10.dp.toPx())
            val sh = (2 + lift * 1.5f).dp.toPx()
            if (type != TileType.EMPTY) {
                drawRoundRect(c.shadow, Offset(0f, sh), size, r)
                drawRoundRect(if (pulse > 0f) c.butter else c.card, Offset.Zero, size, r)
                drawRoundRect(c.line, Offset.Zero, size, r, style = Stroke(1.8.dp.toPx()))
            } else {
                drawRoundRect(Color.White.copy(alpha = 0.25f), Offset.Zero, size, r)
                for (k in 0..2) drawCircle(c.ink.copy(alpha = 0.12f), size.width * 0.06f, Offset(size.width * (0.3f + k * 0.2f), size.height * (0.35f + (k % 2) * 0.3f)))
            }
            if (start) drawPaw(Offset(size.width * 0.18f, size.height * 0.2f), size.width * 0.22f, c.ink.copy(alpha = 0.6f))
            if (end) {
                // little house marker at the exit
                val hx = size.width * 0.82f; val hy = size.height * 0.2f; val hs = size.width * 0.13f
                drawPath(Path().apply { moveTo(hx - hs, hy); lineTo(hx, hy - hs); lineTo(hx + hs, hy); close() }, c.blush)
                drawRect(c.blush, Offset(hx - hs * 0.7f, hy), Size(hs * 1.4f, hs))
            }
        }
        if (type != TileType.EMPTY) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle }) {
                val ctr = center; val w = 9.dp.toPx() * (1f + 0.25f * lift)
                for (d in TrailPuzzle.connections(type, 0)) {
                    val edge = Offset(ctr.x + d.dCol * size.width / 2, ctr.y + d.dRow * size.height / 2)
                    drawLine(c.line, ctr, edge, w + 3.dp.toPx(), StrokeCap.Butt)
                    drawLine(pathColor, ctr, edge, w, StrokeCap.Butt)
                }
                drawCircle(c.line, w * 0.5f + 1.5.dp.toPx(), ctr)
                drawCircle(pathColor, w * 0.5f, ctr)
            }
        }
    }
}
