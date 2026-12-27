package com.zensudoku.app

import com.zensudoku.app.engine.SudokuSolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuSolverTest {

    private val classicPuzzle = intArrayOf(
        5, 3, 0, 0, 7, 0, 0, 0, 0,
        6, 0, 0, 1, 9, 5, 0, 0, 0,
        0, 9, 8, 0, 0, 0, 0, 6, 0,
        8, 0, 0, 0, 6, 0, 0, 0, 3,
        4, 0, 0, 8, 0, 3, 0, 0, 1,
        7, 0, 0, 0, 2, 0, 0, 0, 6,
        0, 6, 0, 0, 0, 0, 2, 8, 0,
        0, 0, 0, 4, 1, 9, 0, 0, 5,
        0, 0, 0, 0, 8, 0, 0, 7, 9
    )

    private val expectedClassicSolution = intArrayOf(
        5, 3, 4, 6, 7, 8, 9, 1, 2,
        6, 7, 2, 1, 9, 5, 3, 4, 8,
        1, 9, 8, 3, 4, 2, 5, 6, 7,
        8, 5, 9, 7, 6, 1, 4, 2, 3,
        4, 2, 6, 8, 5, 3, 7, 9, 1,
        7, 1, 3, 9, 2, 4, 8, 5, 6,
        9, 6, 1, 5, 3, 7, 2, 8, 4,
        2, 8, 7, 4, 1, 9, 6, 3, 5,
        3, 4, 5, 2, 8, 6, 1, 7, 9
    )

    @Test
    fun peersHaveExactSizeAndNoSelf() {
        for (i in 0 until SudokuSolver.BOARD_SIZE) {
            val peers = SudokuSolver.PEERS[i]
            assertEquals(20, peers.size)
            assertFalse(peers.contains(i))
            assertEquals(20, peers.toSet().size)
        }
    }

    @Test
    fun solveClassicPuzzleMatchesExactUniqueSolution() {
        assertTrue(SudokuSolver.isValidBoard(classicPuzzle))
        assertEquals(1, SudokuSolver.countSolutions(classicPuzzle, 2))
        val solved = SudokuSolver.solve(classicPuzzle)
        assertNotNull(solved)
        assertTrue(SudokuSolver.isSolved(solved!!))
        assertTrue(expectedClassicSolution.contentEquals(solved))
    }

    @Test
    fun solveHardPuzzleSucceeds() {
        // Arto Inkala's famous hard puzzle
        val hardPuzzle = intArrayOf(
            8, 0, 0, 0, 0, 0, 0, 0, 0,
            0, 0, 3, 6, 0, 0, 0, 0, 0,
            0, 7, 0, 0, 9, 0, 2, 0, 0,
            0, 5, 0, 0, 0, 7, 0, 0, 0,
            0, 0, 0, 0, 4, 5, 7, 0, 0,
            0, 0, 0, 1, 0, 0, 0, 3, 0,
            0, 0, 1, 0, 0, 0, 0, 6, 8,
            0, 0, 8, 5, 0, 0, 0, 1, 0,
            0, 9, 0, 0, 0, 0, 4, 0, 0
        )
        assertEquals(1, SudokuSolver.countSolutions(hardPuzzle, 2))
        val solved = SudokuSolver.solve(hardPuzzle)
        assertNotNull(solved)
        assertTrue(SudokuSolver.isSolved(solved!!))
    }

    @Test
    fun conflictAndMultipleSolutionDetectionWork() {
        val conflicting = classicPuzzle.copyOf()
        conflicting[2] = 5 // conflicts with row/box 5 at index 0
        assertFalse(SudokuSolver.isValidBoard(conflicting))
        assertNull(SudokuSolver.solve(conflicting))
        assertEquals(0, SudokuSolver.countSolutions(conflicting, 2))
        val conflicts = SudokuSolver.findConflictingIndices(conflicting)
        assertTrue(conflicts.contains(0))
        assertTrue(conflicts.contains(2))

        val emptyBoard = IntArray(SudokuSolver.BOARD_SIZE)
        assertEquals(2, SudokuSolver.countSolutions(emptyBoard, 2))
    }

    @Test
    fun candidateMaskReflectsPeers() {
        val mask = SudokuSolver.getCandidatesMask(classicPuzzle, 2) // (0,2): row has 5,3,7; col has 8; box has 5,3,6,9,8
        // Remaining candidates for (0,2): 1, 2, 4
        assertEquals((1 shl 1) or (1 shl 2) or (1 shl 4), mask)
        assertEquals(0, SudokuSolver.getCandidatesMask(classicPuzzle, 0))
    }
}
