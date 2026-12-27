package com.zensudoku.app

import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.SudokuGenerator
import com.zensudoku.app.engine.SudokuSolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuGeneratorTest {

    @Test
    fun generatedPuzzlesAcrossAllDifficultiesHaveUniqueSolutionsAndValidRanges() {
        for (diff in Difficulty.entries) {
            repeat(3) { trial ->
                val startNs = System.nanoTime()
                val generated = SudokuGenerator.generate(diff, seed = (diff.ordinal * 100L + trial))
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

                assertEquals(SudokuSolver.BOARD_SIZE, generated.puzzle.size)
                assertEquals(SudokuSolver.BOARD_SIZE, generated.solution.size)
                assertTrue("Solution must be valid & complete", SudokuSolver.isSolved(generated.solution.toIntArray()))

                val actualClues = generated.puzzle.count { it != 0 }
                assertEquals(actualClues, generated.clueCount)
                for (i in 0 until SudokuSolver.BOARD_SIZE) {
                    if (generated.puzzle[i] != 0) {
                        assertEquals(generated.solution[i], generated.puzzle[i])
                    }
                }

                // Every generated puzzle MUST have a strictly unique solution
                assertEquals(
                    "Difficulty ${diff.name} trial $trial must have unique solution",
                    1,
                    SudokuSolver.countSolutions(generated.puzzle.toIntArray(), 2)
                )

                assertTrue(
                    "Expected clues around ${diff.minClues}..${diff.maxClues} (got $actualClues)",
                    actualClues in (diff.minClues - 2)..(diff.maxClues + 4)
                )
                assertTrue("Generation for ${diff.name} took too long: ${elapsedMs}ms", elapsedMs < 2000L)
            }
        }
    }

    @Test
    fun dailyGeneratorIsDeterministicPerDateAndVariesAcrossDates() {
        val day1a = SudokuGenerator.generateDaily("2026-12-20")
        val day1b = SudokuGenerator.generateDaily("2026-12-20")
        val day2 = SudokuGenerator.generateDaily("2026-12-21")

        assertEquals(day1a.puzzle, day1b.puzzle)
        assertEquals(day1a.solution, day1b.solution)
        assertEquals(day1a.difficulty, day1b.difficulty)
        assertNotEquals(day1a.puzzle, day2.puzzle)
        assertEquals(1, SudokuSolver.countSolutions(day1a.puzzle.toIntArray(), 2))
        assertEquals(1, SudokuSolver.countSolutions(day2.puzzle.toIntArray(), 2))
    }

    @Test
    fun dailyDifficultyWeekdayMappingIsConsistent() {
        // 2026-12-20 is Sunday -> EXPERT, 2026-12-21 is Monday -> EASY
        assertEquals(Difficulty.EXPERT, SudokuGenerator.dailyDifficultyForDate("2026-12-20"))
        assertEquals(Difficulty.EASY, SudokuGenerator.dailyDifficultyForDate("2026-12-21"))
        assertEquals(Difficulty.MEDIUM, SudokuGenerator.dailyDifficultyForDate("2026-12-22"))
        assertEquals(Difficulty.HARD, SudokuGenerator.dailyDifficultyForDate("2026-12-24"))
    }
}
