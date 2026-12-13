package com.mert.paticat.domain.model

import kotlin.random.Random

/** Tile shapes. Rotation 0 of each shape is listed in [TrailPuzzle.connections]. */
enum class TileType { EMPTY, STRAIGHT, CORNER, TEE }

/**
 * Grid directions in clockwise order, so quarter turns are index arithmetic.
 * [dRow]/[dCol] are the neighbour offset in that direction.
 */
enum class Dir(val dRow: Int, val dCol: Int) {
    UP(-1, 0),
    RIGHT(0, 1),
    DOWN(1, 0),
    LEFT(0, -1);

    /** Direction after [quarterTurns] clockwise quarter turns. */
    fun turned(quarterTurns: Int): Dir = entries[Math.floorMod(ordinal + quarterTurns, 4)]

    fun opposite(): Dir = turned(2)
}

/**
 * Pipe-style trail puzzle on a [size] x [size] grid.
 *
 * Cell index = row * size + col. [tiles] and [initialRotations] are index-aligned.
 * A rotation is a count of clockwise quarter turns (0..3).
 * The trail enters at the LEFT side of cell 0 (top-left) and must leave at the RIGHT side
 * of the last cell (bottom-right).
 */
class TrailPuzzle private constructor(
    val size: Int,
    val tiles: List<TileType>,
    /** Scrambled starting rotations, never already solved. Copy before mutating. */
    val initialRotations: IntArray,
    /** One rotation set that solves the puzzle. Internal so the UI cannot reveal it by accident. */
    internal val solution: IntArray
) {

    /** True if the trail from the entrance reaches the exit with the given rotations. */
    fun isSolved(rotations: IntArray): Boolean = trailReaches(size, tiles, rotations)

    companion object {

        private const val MAX_REROLLS = 1000

        /**
         * Builds a puzzle deterministically from [seed]: a random trail from entrance to exit,
         * filler tiles off the trail, then random rotations (re-rolled while already solved).
         */
        fun generate(seed: Long, size: Int = 5): TrailPuzzle {
            require(size >= 2) { "size must be at least 2" }
            val random = Random(seed)
            val cellCount = size * size
            val path = randomTrail(size, random)
            val onPath = BooleanArray(cellCount)
            path.forEach { onPath[it] = true }

            val tiles = MutableList(cellCount) { TileType.EMPTY }
            val solution = IntArray(cellCount)

            for ((i, cell) in path.withIndex()) {
                val inDir = if (i == 0) Dir.LEFT else directionBetween(size, cell, path[i - 1])
                val outDir = if (i == path.lastIndex) Dir.RIGHT else directionBetween(size, cell, path[i + 1])
                val needed = setOf(inDir, outDir)
                val type = if (inDir.opposite() == outDir) TileType.STRAIGHT else TileType.CORNER
                tiles[cell] = type
                solution[cell] = (0..3).first { connections(type, it) == needed }
            }

            for (cell in 0 until cellCount) {
                if (onPath[cell]) continue
                tiles[cell] = when (random.nextInt(10)) {
                    0, 1, 2 -> TileType.EMPTY
                    3, 4, 5 -> TileType.STRAIGHT
                    6, 7 -> TileType.CORNER
                    else -> TileType.TEE
                }
                // Off-trail tiles may connect to the trail, which only adds routes; any rotation solves.
                solution[cell] = 0
            }

            val initial = IntArray(cellCount) { random.nextInt(4) }
            var attempts = 0
            while (trailReaches(size, tiles, initial) && attempts < MAX_REROLLS) {
                initial[random.nextInt(cellCount)] = random.nextInt(4)
                attempts++
            }
            if (trailReaches(size, tiles, initial)) {
                initial[0] = (0..3).first { Dir.LEFT !in connections(tiles[0], it) }
            }
            return TrailPuzzle(size, tiles, initial, solution)
        }

        /** Sides a tile of type [tile] connects after [rotation] clockwise quarter turns. */
        fun connections(tile: TileType, rotation: Int): Set<Dir> {
            val base = when (tile) {
                TileType.EMPTY -> emptySet()
                TileType.STRAIGHT -> setOf(Dir.LEFT, Dir.RIGHT)
                TileType.CORNER -> setOf(Dir.UP, Dir.RIGHT)
                TileType.TEE -> setOf(Dir.UP, Dir.RIGHT, Dir.DOWN)
            }
            val quarterTurns = Math.floorMod(rotation, 4)
            return base.mapTo(mutableSetOf()) { it.turned(quarterTurns) }
        }

        /** Flood fill from the entrance; true if the exit's RIGHT side is reached. */
        private fun trailReaches(size: Int, tiles: List<TileType>, rotations: IntArray): Boolean {
            require(rotations.size == tiles.size) { "rotations must match tile count" }
            fun sides(index: Int): Set<Dir> = connections(tiles[index], rotations[index])

            if (Dir.LEFT !in sides(0)) return false

            val exitCell = size * size - 1
            val visited = BooleanArray(tiles.size)
            val queue = ArrayDeque<Int>()
            visited[0] = true
            queue.add(0)

            while (queue.isNotEmpty()) {
                val cell = queue.removeFirst()
                val row = cell / size
                val col = cell % size
                for (dir in sides(cell)) {
                    if (cell == exitCell && dir == Dir.RIGHT) return true
                    val nRow = row + dir.dRow
                    val nCol = col + dir.dCol
                    if (nRow !in 0 until size || nCol !in 0 until size) continue
                    val next = nRow * size + nCol
                    if (visited[next] || dir.opposite() !in sides(next)) continue
                    visited[next] = true
                    queue.add(next)
                }
            }
            return false
        }

        /** Random self-avoiding walk from cell 0 to the last cell, as cell indices. */
        private fun randomTrail(size: Int, random: Random): List<Int> {
            val target = size * size - 1
            val visited = BooleanArray(size * size)
            val path = ArrayList<Int>()

            fun search(cell: Int): Boolean {
                visited[cell] = true
                path.add(cell)
                if (cell == target) return true
                val row = cell / size
                val col = cell % size
                for (dir in Dir.entries.shuffled(random)) {
                    val nRow = row + dir.dRow
                    val nCol = col + dir.dCol
                    if (nRow !in 0 until size || nCol !in 0 until size) continue
                    val next = nRow * size + nCol
                    if (!visited[next] && search(next)) return true
                }
                path.removeAt(path.lastIndex)
                return false
            }

            search(0)
            return path
        }

        /** Direction from cell [from] to its orthogonal neighbour [to]. */
        private fun directionBetween(size: Int, from: Int, to: Int): Dir {
            val rowDelta = to / size - from / size
            val colDelta = to % size - from % size
            return Dir.entries.first { it.dRow == rowDelta && it.dCol == colDelta }
        }
    }
}
