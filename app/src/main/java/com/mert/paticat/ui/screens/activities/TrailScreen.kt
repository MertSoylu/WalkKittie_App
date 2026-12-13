package com.mert.paticat.ui.screens.activities

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mert.paticat.R
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.Dir
import com.mert.paticat.domain.model.TileType
import com.mert.paticat.domain.model.TrailPuzzle
import com.mert.paticat.ui.designsystem.*
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.LocalReducedMotion
import kotlin.math.abs

/** Walk the connected edges from the left gate to order the lanterns for the finish animation. */
private fun TrailPuzzle.lanterns(turns: List<Int>): List<Int> {
    val edges = tiles.mapIndexed { i, tile -> TrailPuzzle.connections(tile, turns[i]) }
    if (Dir.LEFT !in edges.first()) return emptyList()
    val route = mutableListOf(0)
    var index = 0
    while (index < route.size) {
        val cell = route[index++]
        for (exit in edges[cell]) {
            val row = cell / size + exit.dRow
            val col = cell % size + exit.dCol
            if (row !in 0 until size || col !in 0 until size) continue
            val next = row * size + col
            if (next !in route && exit.opposite() in edges[next]) route.add(next)
        }
    }
    return route
}

@Composable
fun TrailScreen(onBack: () -> Unit, viewModel: ActivitiesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshOnResume()
        onPauseOrDispose {}
    }
    val c = Kittie.colors
    val feedback = LocalHapticFeedback.current
    var round by remember { mutableIntStateOf(0) }
    val practice = round != 0
    val board = remember(round, state.puzzleDay) {
        TrailPuzzle.generate(viewModel.puzzleSeed(if (practice) round * 97L + 13L else 0L, state.puzzleDay))
    }
    val turns = remember(board) { board.initialRotations.toList().toMutableStateList() }
    val route by remember(board) { derivedStateOf { board.lanterns(turns) } }
    var moves by remember(board) { mutableIntStateOf(0) }
    var won by remember(board) { mutableStateOf(false) }
    var daily by remember(board) { mutableStateOf(false) }
    val already = state.puzzleSolvedToday && !practice && !won
    val runner = remember(board) { Animatable(-1f) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(board, won) {
        if (won) {
            feedback.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!reduced) runner.animateTo(route.size.toFloat(), tween(100 * route.size, easing = LinearEasing))
        }
    }

    Box(Modifier.fillMaxSize()) {
        Landscape(Activity.TRAIL, Modifier.matchParentSize())
        Column(Modifier.safeDrawingPadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GameBar(state, onBack)
            StickerSurface(Modifier.fillMaxWidth().dropIn(), contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.act_trail), Modifier.weight(1f), color = c.ink,
                        style = MaterialTheme.typography.headlineSmall)
                    if (!already) KittieTag(stringResource(R.string.trail_moves, moves))
                }
            }
            if (!already) {
                StickerSurface(Modifier.widthIn(max = 460.dp).fillMaxWidth().aspectRatio(1f).dropIn(1, board),
                    color = Color(0xFF204E49), corner = 28.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(Modifier.fillMaxSize()) {
                        repeat(board.size) { row ->
                            Row(Modifier.weight(1f)) {
                                repeat(board.size) { col ->
                                    val i = row * board.size + col
                                    val label = stringResource(R.string.trail_turn, row + 1, col + 1)
                                    Stone(Modifier.weight(1f).fillMaxHeight(), board.tiles[i], turns[i],
                                        route.indexOf(i), runner, i == 0, i == board.tiles.lastIndex,
                                        won, label, c.isDark) {
                                        if (won) return@Stone
                                        feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        viewModel.playPop()
                                        turns[i]++
                                        moves++
                                        if (board.isSolved(turns.toIntArray())) {
                                            won = true
                                            viewModel.puzzleSolved(moves, practice = practice) { daily = it }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else Spacer(Modifier.height(38.dp))
            StickerSurface(Modifier.fillMaxWidth().dropIn(2), contentPadding = PaddingValues(14.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LivingCat(if (won || already) CatState.EXCITED else CatState.HAPPY, 80,
                            size = if (already) 120.dp else 82.dp, hatId = state.equippedHatId,
                            bumpKey = if (won) 1L else 0L)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(when {
                                already -> R.string.trail_already
                                won -> R.string.trail_solved
                                else -> R.string.trail_hint
                            }), style = MaterialTheme.typography.titleMedium, color = c.ink)
                            if (daily) KittieTag(stringResource(R.string.trail_reward_today, EconomyConfig.TRAIL_DAILY_GOLD))
                        }
                    }
                    AnimatedVisibility(already || won) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            KittieButton(stringResource(R.string.trail_practice), { round++ }, Modifier.fillMaxWidth(), c.mint)
                            KittieButton(stringResource(R.string.walk_done), onBack, Modifier.fillMaxWidth(), c.card, size = ButtonSize.Medium)
                        }
                    }
                }
            }
        }
        if (won && !reduced) ConfettiBurst(trigger = board, origin = Offset(0.78f, 0.58f))
    }
}

@Composable
private fun Stone(
    modifier: Modifier, type: TileType, turns: Int, order: Int, runner: Animatable<Float, *>,
    entry: Boolean, home: Boolean, locked: Boolean, label: String, dark: Boolean, tap: () -> Unit
) {
    val angle by animateFloatAsState(turns * 90f, Motion.jelly(), label = "stone")
    val heat by animateFloatAsState(if (order >= 0) 1f else 0f, tween(220), label = "amber")
    val track = remember { Path() }
    val ends = remember(type) { TrailPuzzle.connections(type, 0) }
    val action = if (type == TileType.EMPTY) Modifier else Modifier
        .semantics { contentDescription = label }
        .clickable(enabled = !locked, role = Role.Button, onClick = tap)
    Canvas(modifier.then(action)) {
        val side = size.minDimension
        val ink = Color(0xFF143836)
        if (type == TileType.EMPTY) {
            drawCircle(ink.copy(alpha = 0.35f), side * 0.38f)
            repeat(5) { petal(center, side * 0.17f, 20f + it * 72, Color(0xFF418168)) }
            flower(center, side * 0.17f, Color(0xFFFFC6AA))
            return@Canvas
        }
        val flare = if (order < 0 || !locked) 0f else (1f - abs(runner.value - order)).coerceAtLeast(0f)
        val pad = side * 0.055f
        val face = Size(size.width - pad * 2, size.height - pad * 2)
        val corner = CornerRadius(side * 0.21f)
        val top = Offset(pad, pad)
        drawRoundRect(ink, top + Offset(0f, pad), face, corner)
        val base = if (dark) Color(0xFF538686) else Color(0xFFA9CEC0)
        drawRoundRect(Brush.verticalGradient(listOf(lerp(base, Color(0xFFFFE7A6), heat),
            lerp(base, Color(0xFFEB9756), heat))), top, face, corner)
        drawRoundRect(Color.White.copy(alpha = 0.45f), top, face, corner, style = Stroke(side * 0.026f))
        val channel = lerp(Color(0xFF386462), Color(0xFFFF922E), heat)
        rotate(angle) {
            track.reset()
            ends.forEachIndexed { i, d ->
                val edge = center + Offset(d.dCol * size.width, d.dRow * size.height) * 0.5f
                if (type == TileType.TEE) {
                    track.moveTo(center.x, center.y)
                    track.lineTo(edge.x, edge.y)
                } else if (i == 0) track.moveTo(edge.x, edge.y)
                else track.quadraticTo(center.x, center.y, edge.x, edge.y)
            }
            drawPath(track, ink, style = Stroke(side * 0.32f))
            drawPath(track, channel, style = Stroke(side * 0.23f))
            drawPath(track, Color.White.copy(alpha = 0.46f), style = Stroke(side * 0.045f))
        }
        if (order >= 0) {
            val r = side * (0.14f + flare * 0.09f)
            bloom(center, r * 2.5f, Color(0xFFFFEA87))
            drawCircle(ink, r)
            drawPaw(center, r * 1.42f, Color(0xFFFFE297))
            if (flare > 0f) drawSparkle(center, side * flare * 0.45f, Color.White)
        }
        if (entry || home) {
            val gate = Offset(if (entry) 0f else size.width, center.y)
            drawCircle(ink, side * 0.2f, gate)
            drawCircle(Color(0xFFFFCB66), side * 0.165f, gate)
            val d = side * 0.09f
            if (entry) {
                for (sign in -1..1 step 2) drawLine(ink, gate + Offset(-d / 2, sign * d),
                    gate + Offset(d / 2, 0f), d * 0.62f, StrokeCap.Round)
            } else {
                drawRect(ink, gate - Offset(d, 0f), Size(d * 2, d))
                drawPath(Path().apply {
                    moveTo(gate.x - d * 1.4f, gate.y)
                    lineTo(gate.x, gate.y - d * 1.25f)
                    lineTo(gate.x + d * 1.4f, gate.y)
                }, ink)
                drawCircle(Color.White, d * 0.34f, gate + Offset(0f, d * 0.5f))
            }
        }
    }
}
