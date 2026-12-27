package com.zensudoku.app.viewmodel

import com.zensudoku.app.data.BackupBundle
import com.zensudoku.app.data.MatchRecord
import com.zensudoku.app.data.SavedGameState
import com.zensudoku.app.data.SudokuStats
import com.zensudoku.app.data.UserSettings
import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.SudokuGenerator
import com.zensudoku.app.engine.SudokuHint
import com.zensudoku.app.engine.SudokuSolver

enum class AppDestination {
    HOME,
    GAME,
    STATS,
    SETTINGS
}

data class UndoSnapshot(
    val board: List<Int>,
    val notes: List<Int>,
    val selectedCell: Int?
)

data class GameState(
    val puzzle: List<Int>,
    val solution: List<Int>,
    val board: List<Int>,
    val notes: List<Int>,
    val difficulty: Difficulty,
    val isDaily: Boolean = false,
    val dailyDateKey: String? = null,
    val selectedCell: Int? = null,
    val isNotesMode: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val mistakes: Int = 0,
    val maxMistakes: Int = 3,
    val hintsUsed: Int = 0,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val isFailed: Boolean = false,
    val isNewBestTime: Boolean = false,
    val activeHint: SudokuHint? = null,
    val undoStack: List<UndoSnapshot> = emptyList(),
    val conflictingCells: Set<Int> = emptySet(),
    val wrongCells: Set<Int> = emptySet(),
    val digitCounts: List<Int> = List(10) { 0 },
    val filledCount: Int = 0
) {
    val highlightedDigit: Int?
        get() = selectedCell?.let { idx ->
            board.getOrNull(idx)?.takeIf { it in 1..9 }
        }

    fun toSavedGameState(): SavedGameState = SavedGameState(
        puzzle = puzzle,
        solution = solution,
        board = board,
        notes = notes,
        difficulty = difficulty,
        isDaily = isDaily,
        dailyDateKey = dailyDateKey,
        elapsedSeconds = elapsedSeconds,
        mistakes = mistakes,
        maxMistakes = maxMistakes,
        hintsUsed = hintsUsed,
        isFailed = isFailed
    )

    companion object {
        fun computeDerived(
            puzzle: List<Int>,
            solution: List<Int>,
            board: List<Int>,
            autoCheckMistakes: Boolean
        ): DerivedBoardInfo {
            val conflicts = SudokuSolver.findConflictingIndices(board.toIntArray())
            val wrong = HashSet<Int>()
            val counts = IntArray(10)
            var filled = 0
            for (i in 0 until SudokuSolver.BOARD_SIZE) {
                val v = board[i]
                if (v in 1..9) {
                    filled++
                    val isWrong = puzzle[i] == 0 && v != solution[i]
                    if (autoCheckMistakes && isWrong) {
                        wrong.add(i)
                    } else {
                        counts[v]++
                    }
                }
            }
            return DerivedBoardInfo(
                conflictingCells = conflicts,
                wrongCells = wrong,
                digitCounts = counts.toList(),
                filledCount = filled
            )
        }
    }
}

data class DerivedBoardInfo(
    val conflictingCells: Set<Int>,
    val wrongCells: Set<Int>,
    val digitCounts: List<Int>,
    val filledCount: Int
)

data class MainUiState(
    val destination: AppDestination = AppDestination.HOME,
    val isGenerating: Boolean = false,
    val activeGame: GameState? = null,
    val savedGamePreview: SavedGameState? = null,
    val stats: SudokuStats = SudokuStats(),
    val matchHistory: List<MatchRecord> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val todayDateKey: String = "",
    val dailyDifficultyToday: Difficulty = Difficulty.MEDIUM,
    val isDailyCompletedToday: Boolean = false,
    val lastAutoBackupEpochMs: Long? = null,
    val pendingRestoreBundle: BackupBundle? = null,
    val backupMessage: String? = null,
    val isBackupBusy: Boolean = false
) {
    companion object {
        fun initial(
            todayDateKey: String,
            savedGame: SavedGameState?,
            stats: SudokuStats,
            matchHistory: List<MatchRecord>,
            settings: UserSettings,
            lastAutoBackupEpochMs: Long?
        ): MainUiState {
            return MainUiState(
                destination = AppDestination.HOME,
                isGenerating = false,
                activeGame = null,
                savedGamePreview = savedGame,
                stats = stats,
                matchHistory = matchHistory,
                settings = settings,
                todayDateKey = todayDateKey,
                dailyDifficultyToday = SudokuGenerator.dailyDifficultyForDate(todayDateKey),
                isDailyCompletedToday = stats.completedDailyDates.contains(todayDateKey),
                lastAutoBackupEpochMs = lastAutoBackupEpochMs
            )
        }
    }
}
