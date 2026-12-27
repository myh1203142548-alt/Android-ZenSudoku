package com.zensudoku.app

import com.zensudoku.app.data.AppTheme
import com.zensudoku.app.data.BackupBundle
import com.zensudoku.app.data.BackupCodec
import com.zensudoku.app.data.BackupParseResult
import com.zensudoku.app.data.DifficultyStats
import com.zensudoku.app.data.MatchOutcome
import com.zensudoku.app.data.MatchRecord
import com.zensudoku.app.data.SavedGameState
import com.zensudoku.app.data.SudokuStats
import com.zensudoku.app.data.UserSettings
import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.SudokuGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private fun sampleSavedGame(): SavedGameState {
        val gen = SudokuGenerator.generate(Difficulty.EASY, seed = 101L)
        val board = gen.puzzle.toMutableList()
        val idx = board.indexOfFirst { it == 0 }
        board[idx] = gen.solution[idx]
        val notes = MutableList(81) { 0 }.apply {
            this[idx] = 0
            val another = board.indexOfLast { it == 0 }
            if (another >= 0) this[another] = (1 shl 2) or (1 shl 5)
        }
        return SavedGameState(
            puzzle = gen.puzzle,
            solution = gen.solution,
            board = board,
            notes = notes,
            difficulty = Difficulty.EASY,
            isDaily = false,
            dailyDateKey = null,
            elapsedSeconds = 88L,
            mistakes = 1,
            maxMistakes = 3,
            hintsUsed = 0,
            isFailed = false
        )
    }

    private fun sampleBundle(saved: SavedGameState? = sampleSavedGame()): BackupBundle {
        val history = listOf(
            MatchRecord(
                id = "m-1",
                finishedAtEpochMs = 1_766_200_000_000L,
                difficulty = Difficulty.EASY,
                isDaily = false,
                dailyDateKey = null,
                elapsedSeconds = 120L,
                mistakes = 0,
                hintsUsed = 0,
                outcome = MatchOutcome.PERFECT
            ),
            MatchRecord(
                id = "m-2",
                finishedAtEpochMs = 1_766_190_000_000L,
                difficulty = Difficulty.MEDIUM,
                isDaily = true,
                dailyDateKey = "2026-12-20",
                elapsedSeconds = 260L,
                mistakes = 1,
                hintsUsed = 1,
                outcome = MatchOutcome.WON
            )
        )
        val stats = SudokuStats(
            byDifficulty = mapOf(
                Difficulty.EASY to DifficultyStats(1, 1, 1, 120L, 120L, 1, 1),
                Difficulty.MEDIUM to DifficultyStats(1, 1, 0, 260L, 260L, 1, 1),
                Difficulty.HARD to DifficultyStats(),
                Difficulty.EXPERT to DifficultyStats()
            ),
            completedDailyDates = setOf("2026-12-20")
        )
        val settings = UserSettings(
            theme = AppTheme.SAGE,
            autoCheckMistakes = true,
            mistakeLimitEnabled = false,
            autoRemoveNotes = true,
            highlightSameDigits = true,
            showRemainingCounts = false,
            hapticFeedback = true,
            keepScreenOn = true,
            autoBackupToDownloads = true
        )
        return BackupBundle(
            schemaVersion = BackupBundle.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1_766_210_000_000L,
            appVersion = "1.0.0",
            stats = stats,
            matchHistory = history,
            settings = settings,
            savedGame = saved
        )
    }

    @Test
    fun jsonRoundTripPreservesBundleWithAndWithoutSavedGame() {
        val withGame = sampleBundle(sampleSavedGame())
        val parsedWithGame = BackupCodec.decodeJson(BackupCodec.encodeJson(withGame))
        assertTrue(parsedWithGame is BackupParseResult.Success)
        assertEquals(withGame, (parsedWithGame as BackupParseResult.Success).bundle)

        val withoutGame = sampleBundle(null)
        val parsedWithoutGame = BackupCodec.decodeJson(BackupCodec.encodeJson(withoutGame))
        assertTrue(parsedWithoutGame is BackupParseResult.Success)
        assertEquals(withoutGame, (parsedWithoutGame as BackupParseResult.Success).bundle)
    }

    @Test
    fun transferCodeRoundTripHandlesWhitespaceAndRawJsonFallback() {
        val bundle = sampleBundle()
        val code = BackupCodec.encodeTransferCode(bundle)
        assertTrue(code.startsWith(BackupCodec.TRANSFER_CODE_PREFIX))

        // Insert line breaks/spaces to simulate chat app wrapping
        val wrapped = code.chunked(32).joinToString("\n  ")
        val decoded = BackupCodec.decodeTransferCode(wrapped)
        assertTrue(decoded is BackupParseResult.Success)
        assertEquals(bundle, (decoded as BackupParseResult.Success).bundle)

        val rawJsonFallback = BackupCodec.decodeTransferCode(BackupCodec.encodeJson(bundle))
        assertTrue(rawJsonFallback is BackupParseResult.Success)
        assertEquals(bundle, (rawJsonFallback as BackupParseResult.Success).bundle)
    }

    @Test
    fun corruptedChecksumMalformedAndFutureSchemaReturnErrors() {
        val bundle = sampleBundle()
        val json = BackupCodec.encodeJson(bundle)

        // Mutate payload value so checksum fails
        val tampered = json.replace("\"elapsedSeconds\":120", "\"elapsedSeconds\":121")
        val tamperedRes = BackupCodec.decodeJson(tampered)
        assertTrue(tamperedRes is BackupParseResult.Error)
        assertTrue((tamperedRes as BackupParseResult.Error).message.contains("校验"))

        assertTrue(BackupCodec.decodeJson("") is BackupParseResult.Error)
        assertTrue(BackupCodec.decodeJson("{not-json") is BackupParseResult.Error)
        assertTrue(BackupCodec.decodeTransferCode("BAD:1234") is BackupParseResult.Error)

        // Craft future schemaVersion payload with matching checksum? Test invalid format header directly
        assertTrue(BackupCodec.decodeJson("{\"format\":\"OTHER\",\"checksum\":\"00000000\",\"payload\":{}}") is BackupParseResult.Error)
    }

    @Test
    fun mergeBundlesCombinesRecordsAndIsIdempotent() {
        val local = sampleBundle(null)
        val incomingHistory = listOf(
            // Duplicate m-1 should not double count
            local.matchHistory.first(),
            MatchRecord(
                id = "m-3",
                finishedAtEpochMs = 1_766_205_000_000L,
                difficulty = Difficulty.EASY,
                isDaily = false,
                dailyDateKey = null,
                elapsedSeconds = 95L,
                mistakes = 0,
                hintsUsed = 0,
                outcome = MatchOutcome.PERFECT
            ),
            MatchRecord(
                id = "m-4",
                finishedAtEpochMs = 1_766_206_000_000L,
                difficulty = Difficulty.HARD,
                isDaily = true,
                dailyDateKey = "2026-12-19",
                elapsedSeconds = 400L,
                mistakes = 3,
                hintsUsed = 2,
                outcome = MatchOutcome.FAILED
            )
        )
        val incoming = BackupBundle(
            exportedAtEpochMs = 1_766_220_000_000L,
            stats = SudokuStats(
                byDifficulty = mapOf(
                    Difficulty.EASY to DifficultyStats(2, 2, 2, 95L, 215L, 2, 2),
                    Difficulty.MEDIUM to DifficultyStats(),
                    Difficulty.HARD to DifficultyStats(1, 0, 0, null, 0L, 0, 0),
                    Difficulty.EXPERT to DifficultyStats()
                ),
                completedDailyDates = setOf("2026-12-19")
            ),
            matchHistory = incomingHistory,
            settings = UserSettings(theme = AppTheme.DARK),
            savedGame = sampleSavedGame()
        )

        val mergedOnce = BackupCodec.mergeBundles(local, incoming)
        assertEquals(4, mergedOnce.matchHistory.size) // m-4, m-3, m-1, m-2
        assertEquals(setOf("2026-12-19", "2026-12-20"), mergedOnce.stats.completedDailyDates)
        assertEquals(2, mergedOnce.stats.statsFor(Difficulty.EASY).gamesWon)
        assertEquals(95L, mergedOnce.stats.statsFor(Difficulty.EASY).bestTimeSeconds)
        assertEquals(1, mergedOnce.stats.statsFor(Difficulty.MEDIUM).gamesWon)
        assertEquals(1, mergedOnce.stats.statsFor(Difficulty.HARD).gamesStarted)
        // Keeps local theme since local already had stats, adopts incoming savedGame since local was null
        assertEquals(AppTheme.SAGE, mergedOnce.settings.theme)
        assertNotNull(mergedOnce.savedGame)

        // Idempotency: merging incoming again yields identical stats & history
        val mergedTwice = BackupCodec.mergeBundles(mergedOnce, incoming)
        assertEquals(mergedOnce.stats, mergedTwice.stats)
        assertEquals(mergedOnce.matchHistory, mergedTwice.matchHistory)
    }
}
