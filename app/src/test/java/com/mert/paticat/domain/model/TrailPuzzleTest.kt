package com.mert.paticat.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailPuzzleTest {

    @Test
    fun `generated puzzles are solvable and the solution solves them`() {
        for (seed in 0L until 200L) {
            for (size in listOf(2, 3, 5)) {
                val puzzle = TrailPuzzle.generate(seed, size)
                assertTrue("seed=$seed size=$size solution must solve", puzzle.isSolved(puzzle.solution))
            }
        }
    }

    @Test
    fun `initial rotations are never already solved`() {
        for (seed in 0L until 200L) {
            val puzzle = TrailPuzzle.generate(seed)
            assertFalse("seed=$seed starts solved", puzzle.isSolved(puzzle.initialRotations))
        }
    }

    @Test
    fun `same seed gives the same puzzle`() {
        val a = TrailPuzzle.generate(42L)
        val b = TrailPuzzle.generate(42L)
        assertEquals(a.tiles, b.tiles)
        assertEquals(a.initialRotations.toList(), b.initialRotations.toList())
        assertEquals(a.solution.toList(), b.solution.toList())
    }

    @Test
    fun `grid has size squared tiles and rotations in range`() {
        val puzzle = TrailPuzzle.generate(7L, size = 5)
        assertEquals(25, puzzle.tiles.size)
        assertEquals(25, puzzle.initialRotations.size)
        assertTrue(puzzle.initialRotations.all { it in 0..3 })
    }

    @Test
    fun `disconnecting the entrance breaks the solution`() {
        val puzzle = TrailPuzzle.generate(11L, size = 3)
        val rotations = puzzle.solution.copyOf()
        rotations[0] = (0..3).first { Dir.LEFT !in TrailPuzzle.connections(puzzle.tiles[0], it) }
        assertFalse(puzzle.isSolved(rotations))
    }

    @Test
    fun `disconnecting the exit breaks the solution`() {
        val puzzle = TrailPuzzle.generate(11L, size = 3)
        val last = puzzle.tiles.size - 1
        val rotations = puzzle.solution.copyOf()
        rotations[last] = (0..3).first { Dir.RIGHT !in TrailPuzzle.connections(puzzle.tiles[last], it) }
        assertFalse(puzzle.isSolved(rotations))
    }

    @Test
    fun `isSolved rejects a rotation array of the wrong length`() {
        val puzzle = TrailPuzzle.generate(5L, size = 4)
        assertThrows(IllegalArgumentException::class.java) {
            puzzle.isSolved(IntArray(3))
        }
    }

    @Test
    fun `straight tile connects opposite sides`() {
        assertEquals(setOf(Dir.LEFT, Dir.RIGHT), TrailPuzzle.connections(TileType.STRAIGHT, 0))
        assertEquals(setOf(Dir.UP, Dir.DOWN), TrailPuzzle.connections(TileType.STRAIGHT, 1))
        assertEquals(setOf(Dir.LEFT, Dir.RIGHT), TrailPuzzle.connections(TileType.STRAIGHT, 2))
    }

    @Test
    fun `corner and tee rotate clockwise and wrap`() {
        assertEquals(setOf(Dir.UP, Dir.RIGHT), TrailPuzzle.connections(TileType.CORNER, 0))
        assertEquals(setOf(Dir.RIGHT, Dir.DOWN), TrailPuzzle.connections(TileType.CORNER, 1))
        assertEquals(setOf(Dir.UP, Dir.LEFT), TrailPuzzle.connections(TileType.CORNER, 3))
        assertEquals(setOf(Dir.UP, Dir.RIGHT, Dir.DOWN), TrailPuzzle.connections(TileType.TEE, 0))
        assertEquals(setOf(Dir.LEFT, Dir.UP, Dir.RIGHT), TrailPuzzle.connections(TileType.TEE, 3))
        assertEquals(emptySet<Dir>(), TrailPuzzle.connections(TileType.EMPTY, 2))
    }
}
