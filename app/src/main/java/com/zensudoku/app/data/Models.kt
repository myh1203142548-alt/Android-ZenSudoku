package com.zensudoku.app.data

import com.zensudoku.app.engine.Difficulty

enum class AppTheme(val label: String, val subtitle: String) {
    PAPER("素纸", "温润护眼浅色"),
    DARK("墨夜", "沉静低光深色"),
    SAGE("竹韵", "清新淡雅青绿")
}

data class UserSettings(
    val theme: AppTheme = AppTheme.PAPER,
    val autoCheckMistakes: Boolean = true,
    val mistakeLimitEnabled: Boolean = true,
    val autoRemoveNotes: Boolean = true,
    val highlightSameDigits: Boolean = true,
    val showRemainingCounts: Boolean = true,
    val hapticFeedback: Boolean = true,
    val keepScreenOn: Boolean = false,
    val autoBackupToDownloads: Boolean = true
)

enum class MatchOutcome(val label: String) {
    WON("通关"),
    PERFECT("完美通关"),
    FAILED("失误达上限")
}

data class MatchRecord(
    val id: String,
    val finishedAtEpochMs: Long,
    val difficulty: Difficulty,
    val isDaily: Boolean,
    val dailyDateKey: String?,
    val elapsedSeconds: Long,
    val mistakes: Int,
    val hintsUsed: Int,
    val outcome: MatchOutcome
)

enum class RestoreMode {
    MERGE,
    OVERWRITE
}

data class BackupBundle(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val appVersion: String = "1.0.0",
    val stats: SudokuStats,
    val matchHistory: List<MatchRecord>,
    val settings: UserSettings,
    val savedGame: SavedGameState?
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_MATCH_HISTORY = 200
    }
}

sealed class BackupParseResult {
    data class Success(val bundle: BackupBundle) : BackupParseResult()
    data class Error(val message: String) : BackupParseResult()
}

data class DifficultyStats(
    val gamesStarted: Int = 0,
    val gamesWon: Int = 0,
    val perfectWins: Int = 0,
    val bestTimeSeconds: Long? = null,
    val totalWinTimeSeconds: Long = 0L,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0
) {
    val winRatePercent: Int
        get() = if (gamesStarted <= 0) 0 else ((gamesWon * 100.0) / gamesStarted).toInt()

    val averageTimeSeconds: Long?
        get() = if (gamesWon <= 0) null else totalWinTimeSeconds / gamesWon
}

data class SudokuStats(
    val byDifficulty: Map<Difficulty, DifficultyStats> = Difficulty.entries.associateWith { DifficultyStats() },
    val completedDailyDates: Set<String> = emptySet()
) {
    fun statsFor(difficulty: Difficulty): DifficultyStats =
        byDifficulty[difficulty] ?: DifficultyStats()

    fun overall(): DifficultyStats {
        val values = byDifficulty.values
        val started = values.sumOf { it.gamesStarted }
        val won = values.sumOf { it.gamesWon }
        val perfect = values.sumOf { it.perfectWins }
        val bestTime = values.mapNotNull { it.bestTimeSeconds }.minOrNull()
        val totalTime = values.sumOf { it.totalWinTimeSeconds }
        val maxCurrentStreak = values.maxOfOrNull { it.currentStreak } ?: 0
        val maxBestStreak = values.maxOfOrNull { it.bestStreak } ?: 0
        return DifficultyStats(
            gamesStarted = started,
            gamesWon = won,
            perfectWins = perfect,
            bestTimeSeconds = bestTime,
            totalWinTimeSeconds = totalTime,
            currentStreak = maxCurrentStreak,
            bestStreak = maxBestStreak
        )
    }
}

data class SavedGameState(
    val puzzle: List<Int>,
    val solution: List<Int>,
    val board: List<Int>,
    val notes: List<Int>,
    val difficulty: Difficulty,
    val isDaily: Boolean,
    val dailyDateKey: String?,
    val elapsedSeconds: Long,
    val mistakes: Int,
    val maxMistakes: Int,
    val hintsUsed: Int,
    val isFailed: Boolean
)
