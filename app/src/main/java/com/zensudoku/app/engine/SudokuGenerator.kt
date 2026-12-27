package com.zensudoku.app.engine

import kotlin.math.abs
import kotlin.random.Random

data class GeneratedPuzzle(
    val puzzle: List<Int>,
    val solution: List<Int>,
    val difficulty: Difficulty,
    val clueCount: Int
)

object SudokuGenerator {

    fun generate(difficulty: Difficulty, seed: Long? = null): GeneratedPuzzle {
        val rng = if (seed != null) Random(seed) else Random.Default
        val maxAttempts = when (difficulty) {
            Difficulty.EASY -> 1
            Difficulty.MEDIUM -> 3
            Difficulty.HARD -> 5
            Difficulty.EXPERT -> 6
        }

        var bestPuzzle: GeneratedPuzzle? = null
        var bestDistance = Int.MAX_VALUE

        for (attempt in 0 until maxAttempts) {
            val candidate = generateSingleAttempt(difficulty, rng)
            if (candidate.clueCount in difficulty.minClues..difficulty.maxClues) {
                return candidate
            }
            val distance = abs(candidate.clueCount - difficulty.targetClues)
            if (distance < bestDistance) {
                bestDistance = distance
                bestPuzzle = candidate
            }
        }
        return bestPuzzle!!
    }

    private fun generateSingleAttempt(difficulty: Difficulty, rng: Random): GeneratedPuzzle {
        val seedBoard = IntArray(SudokuSolver.BOARD_SIZE)
        for (box in 0 until 3) {
            val digits = (1..9).toMutableList().apply { shuffle(rng) }
            val startRow = box * 3
            val startCol = box * 3
            var k = 0
            for (dr in 0 until 3) {
                for (dc in 0 until 3) {
                    seedBoard[SudokuSolver.indexOf(startRow + dr, startCol + dc)] = digits[k++]
                }
            }
        }
        val solution = SudokuSolver.solve(seedBoard, rng)
            ?: throw IllegalStateException("Failed to solve seeded diagonal board")

        val puzzle = solution.copyOf()
        var clues = SudokuSolver.BOARD_SIZE

        // Pass 1: symmetric pairs (i, 80 - i) for aesthetically balanced boards
        val pairIndices = (0..40).toMutableList().apply { shuffle(rng) }
        for (i in pairIndices) {
            if (clues <= difficulty.targetClues) break
            val sym = SudokuSolver.BOARD_SIZE - 1 - i
            if (puzzle[i] == 0) continue

            if (i == sym) {
                if (clues - 1 < difficulty.minClues) continue
                val saved = puzzle[i]
                puzzle[i] = 0
                if (SudokuSolver.countSolutions(puzzle, 2) == 1) {
                    clues -= 1
                } else {
                    puzzle[i] = saved
                }
            } else {
                if (clues - 2 < difficulty.minClues) continue
                val savedA = puzzle[i]
                val savedB = puzzle[sym]
                puzzle[i] = 0
                puzzle[sym] = 0
                if (SudokuSolver.countSolutions(puzzle, 2) == 1) {
                    clues -= 2
                } else {
                    puzzle[i] = savedA
                    puzzle[sym] = savedB
                }
            }
        }

        // Pass 2: single-cell removal if still above targetClues
        if (clues > difficulty.targetClues) {
            val singles = (0 until SudokuSolver.BOARD_SIZE).toMutableList().apply { shuffle(rng) }
            for (i in singles) {
                if (clues <= difficulty.targetClues) break
                if (puzzle[i] == 0) continue
                val saved = puzzle[i]
                puzzle[i] = 0
                if (SudokuSolver.countSolutions(puzzle, 2) == 1) {
                    clues -= 1
                } else {
                    puzzle[i] = saved
                }
            }
        }

        return GeneratedPuzzle(
            puzzle = puzzle.toList(),
            solution = solution.toList(),
            difficulty = difficulty,
            clueCount = clues
        )
    }

    fun generateDaily(dateKey: String): GeneratedPuzzle {
        val difficulty = dailyDifficultyForDate(dateKey)
        val seed = fnv1a64("ZENSUDOKU_DAILY_$dateKey")
        return generate(difficulty = difficulty, seed = seed)
    }

    fun dailyDifficultyForDate(dateKey: String): Difficulty {
        val parts = dateKey.split("-")
        if (parts.size != 3) return Difficulty.MEDIUM
        val y = parts[0].toIntOrNull() ?: return Difficulty.MEDIUM
        val m = parts[1].toIntOrNull() ?: return Difficulty.MEDIUM
        val d = parts[2].toIntOrNull() ?: return Difficulty.MEDIUM
        if (m !in 1..12 || d !in 1..31) return Difficulty.MEDIUM

        // Sakamoto's algorithm: 0 = Sunday, 1 = Monday, ..., 6 = Saturday
        val offsets = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
        val yearAdj = if (m < 3) y - 1 else y
        val dow = (yearAdj + yearAdj / 4 - yearAdj / 100 + yearAdj / 400 + offsets[m - 1] + d) % 7
        return when (dow) {
            1 -> Difficulty.EASY       // 周一
            2, 3, 6 -> Difficulty.MEDIUM // 周二、周三、周六
            4, 5 -> Difficulty.HARD    // 周四、周五
            0 -> Difficulty.EXPERT     // 周日
            else -> Difficulty.MEDIUM
        }
    }

    private fun fnv1a64(input: String): Long {
        var hash = -3750763034362895579L // 0xcbf29ce484222325L
        val prime = 1099511628211L
        for (ch in input) {
            hash = hash xor ch.code.toLong()
            hash *= prime
        }
        return hash
    }
}
