package com.zensudoku.app

import com.zensudoku.app.data.AppTheme
import com.zensudoku.app.data.DifficultyStats
import com.zensudoku.app.data.GameSerializer
import com.zensudoku.app.data.MatchOutcome
import com.zensudoku.app.data.MatchRecord
import com.zensudoku.app.data.SavedGameState
import com.zensudoku.app.data.SudokuStats
import com.zensudoku.app.data.UserSettings
import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.SudokuGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GameSerializerTest {

    @Test
    fun savedGameRoundTripPreservesAllFields() {
        val generated = SudokuGenerator.generate(Difficulty.MEDIUM, seed = 42L)
        val notes = MutableList(81) { 0 }.apply {
            this[0] = (1 shl 2) or (1 shl 7)
            this[80] = (1 shl 9)
        }
        val board = generated.puzzle.toMutableList()
        val firstEmpty = board.indexOfFirst { it == 0 }
        board[firstEmpty] = generated.solution[firstEmpty]

        val saved = SavedGameState(
            puzzle = generated.puzzle,
            solution = generated.solution,
            board = board,
            notes = notes,
            difficulty = Difficulty.MEDIUM,
            isDaily = true,
            dailyDateKey = "2026-12-20",
            elapsedSeconds = 247L,
            mistakes = 1,
            maxMistakes = 3,
            hintsUsed = 2,
            isFailed = false
        )

        val encoded = GameSerializer.serializeGame(saved)
        val decoded = GameSerializer.deserializeGame(encoded)
        assertNotNull(decoded)
        assertEquals(saved, decoded)
    }

    @Test
    fun statsAndSettingsRoundTripWork() {
        val stats = SudokuStats(
            byDifficulty = mapOf(
                Difficulty.EASY to DifficultyStats(5, 4, 2, 120L, 600L, 3, 4),
                Difficulty.MEDIUM to DifficultyStats(2, 1, 0, 310L, 310L, 1, 1),
                Difficulty.HARD to DifficultyStats(),
                Difficulty.EXPERT to DifficultyStats(1, 0, 0, null, 0L, 0, 0)
            ),
            completedDailyDates = setOf("2026-12-19", "2026-12-20")
        )
        val decodedStats = GameSerializer.deserializeStats(GameSerializer.serializeStats(stats))
        assertEquals(stats, decodedStats)

        val settings = UserSettings(
            theme = AppTheme.SAGE,
            autoCheckMistakes = false,
            mistakeLimitEnabled = false,
            autoRemoveNotes = true,
            highlightSameDigits = false,
            showRemainingCounts = true,
            hapticFeedback = false,
            keepScreenOn = true,
            autoBackupToDownloads = false
        )
        val decodedSettings = GameSerializer.deserializeSettings(GameSerializer.serializeSettings(settings))
        assertEquals(settings, decodedSettings)
    }

    @Test
    fun matchHistoryRoundTripAndDeduplicationWork() {
        val records = listOf(
            MatchRecord("r1", 1000L, Difficulty.EASY, false, null, 95L, 0, 0, MatchOutcome.PERFECT),
            MatchRecord("r2", 2000L, Difficulty.HARD, true, "2026-12-20", 412L, 2, 1, MatchOutcome.WON),
            MatchRecord("r1", 1000L, Difficulty.EASY, false, null, 95L, 0, 0, MatchOutcome.PERFECT)
        )
        val encoded = GameSerializer.serializeMatchHistory(records)
        val decoded = GameSerializer.deserializeMatchHistory(encoded)
        assertEquals(2, decoded.size)
        assertEquals("r2", decoded[0].id)
        assertEquals("r1", decoded[1].id)
        assertEquals(MatchOutcome.WON, decoded[0].outcome)
        assertEquals("2026-12-20", decoded[0].dailyDateKey)
    }

    @Test
    fun malformedInputsReturnSafeDefaults() {
        assertNull(GameSerializer.deserializeGame(null))
        assertNull(GameSerializer.deserializeGame("corrupted=data"))
        assertEquals(SudokuStats(), GameSerializer.deserializeStats("bad-stats"))
        assertEquals(UserSettings(), GameSerializer.deserializeSettings("theme=UNKNOWN"))
    }
}
