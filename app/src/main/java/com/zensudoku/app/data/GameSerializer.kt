package com.zensudoku.app.data

import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.SudokuSolver

object GameSerializer {

    fun serializeGame(game: SavedGameState): String {
        return buildString {
            appendLine("puzzle=${encodeBoard(game.puzzle)}")
            appendLine("solution=${encodeBoard(game.solution)}")
            appendLine("board=${encodeBoard(game.board)}")
            appendLine("notes=${game.notes.joinToString(",")}")
            appendLine("difficulty=${game.difficulty.name}")
            appendLine("isDaily=${game.isDaily}")
            appendLine("dailyDateKey=${game.dailyDateKey ?: ""}")
            appendLine("elapsedSeconds=${game.elapsedSeconds}")
            appendLine("mistakes=${game.mistakes}")
            appendLine("maxMistakes=${game.maxMistakes}")
            appendLine("hintsUsed=${game.hintsUsed}")
            appendLine("isFailed=${game.isFailed}")
        }
    }

    fun deserializeGame(raw: String?): SavedGameState? {
        if (raw.isNullOrBlank()) return null
        val map = parseKeyValues(raw)
        val puzzle = decodeBoard(map["puzzle"]) ?: return null
        val solution = decodeBoard(map["solution"]) ?: return null
        val board = decodeBoard(map["board"]) ?: return null
        val notes = decodeNotes(map["notes"]) ?: return null
        val difficulty = runCatching { Difficulty.valueOf(map["difficulty"] ?: "") }.getOrNull() ?: return null
        val isDaily = map["isDaily"]?.toBooleanStrictOrNull() ?: false
        val dailyDateKey = map["dailyDateKey"]?.takeIf { it.isNotBlank() }
        val elapsedSeconds = map["elapsedSeconds"]?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val mistakes = map["mistakes"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val maxMistakes = map["maxMistakes"]?.toIntOrNull()?.coerceAtLeast(1) ?: 3
        val hintsUsed = map["hintsUsed"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val isFailed = map["isFailed"]?.toBooleanStrictOrNull() ?: false

        if (!SudokuSolver.isSolved(solution.toIntArray())) return null

        return SavedGameState(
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
    }

    fun serializeStats(stats: SudokuStats): String {
        return buildString {
            for (diff in Difficulty.entries) {
                val s = stats.statsFor(diff)
                val best = s.bestTimeSeconds?.toString() ?: ""
                appendLine(
                    "diff.${diff.name}=" + listOf(
                        s.gamesStarted,
                        s.gamesWon,
                        s.perfectWins,
                        best,
                        s.totalWinTimeSeconds,
                        s.currentStreak,
                        s.bestStreak
                    ).joinToString(",")
                )
            }
            val dates = stats.completedDailyDates.sorted().joinToString(",")
            appendLine("dailyDates=$dates")
        }
    }

    fun deserializeStats(raw: String?): SudokuStats {
        if (raw.isNullOrBlank()) return SudokuStats()
        val map = parseKeyValues(raw)
        val byDiff = LinkedHashMap<Difficulty, DifficultyStats>()
        for (diff in Difficulty.entries) {
            val line = map["diff.${diff.name}"]
            val parsed = parseDifficultyStats(line)
            byDiff[diff] = parsed
        }
        val dates = map["dailyDates"]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()

        return SudokuStats(
            byDifficulty = byDiff,
            completedDailyDates = dates
        )
    }

    private fun parseDifficultyStats(raw: String?): DifficultyStats {
        if (raw.isNullOrBlank()) return DifficultyStats()
        val parts = raw.split(",")
        if (parts.size < 7) return DifficultyStats()
        return DifficultyStats(
            gamesStarted = parts[0].toIntOrNull()?.coerceAtLeast(0) ?: 0,
            gamesWon = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0,
            perfectWins = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0,
            bestTimeSeconds = parts[3].takeIf { it.isNotBlank() }?.toLongOrNull()?.coerceAtLeast(0L),
            totalWinTimeSeconds = parts[4].toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            currentStreak = parts[5].toIntOrNull()?.coerceAtLeast(0) ?: 0,
            bestStreak = parts[6].toIntOrNull()?.coerceAtLeast(0) ?: 0
        )
    }

    fun serializeSettings(settings: UserSettings): String {
        return buildString {
            appendLine("theme=${settings.theme.name}")
            appendLine("autoCheckMistakes=${settings.autoCheckMistakes}")
            appendLine("mistakeLimitEnabled=${settings.mistakeLimitEnabled}")
            appendLine("autoRemoveNotes=${settings.autoRemoveNotes}")
            appendLine("highlightSameDigits=${settings.highlightSameDigits}")
            appendLine("showRemainingCounts=${settings.showRemainingCounts}")
            appendLine("hapticFeedback=${settings.hapticFeedback}")
            appendLine("keepScreenOn=${settings.keepScreenOn}")
            appendLine("autoBackupToDownloads=${settings.autoBackupToDownloads}")
        }
    }

    fun deserializeSettings(raw: String?): UserSettings {
        if (raw.isNullOrBlank()) return UserSettings()
        val map = parseKeyValues(raw)
        val defaults = UserSettings()
        val theme = runCatching { AppTheme.valueOf(map["theme"] ?: "") }.getOrNull() ?: defaults.theme
        return UserSettings(
            theme = theme,
            autoCheckMistakes = map["autoCheckMistakes"]?.toBooleanStrictOrNull() ?: defaults.autoCheckMistakes,
            mistakeLimitEnabled = map["mistakeLimitEnabled"]?.toBooleanStrictOrNull() ?: defaults.mistakeLimitEnabled,
            autoRemoveNotes = map["autoRemoveNotes"]?.toBooleanStrictOrNull() ?: defaults.autoRemoveNotes,
            highlightSameDigits = map["highlightSameDigits"]?.toBooleanStrictOrNull() ?: defaults.highlightSameDigits,
            showRemainingCounts = map["showRemainingCounts"]?.toBooleanStrictOrNull() ?: defaults.showRemainingCounts,
            hapticFeedback = map["hapticFeedback"]?.toBooleanStrictOrNull() ?: defaults.hapticFeedback,
            keepScreenOn = map["keepScreenOn"]?.toBooleanStrictOrNull() ?: defaults.keepScreenOn,
            autoBackupToDownloads = map["autoBackupToDownloads"]?.toBooleanStrictOrNull() ?: defaults.autoBackupToDownloads
        )
    }

    fun serializeMatchHistory(records: List<MatchRecord>): String {
        val sorted = records
            .distinctBy { it.id }
            .sortedByDescending { it.finishedAtEpochMs }
            .take(BackupBundle.MAX_MATCH_HISTORY)
        return sorted.joinToString("\n") { r ->
            val safeId = r.id.replace("|", "_").replace("\n", "")
            val safeDate = (r.dailyDateKey ?: "").replace("|", "").replace("\n", "")
            listOf(
                safeId,
                r.finishedAtEpochMs.toString(),
                r.difficulty.name,
                r.isDaily.toString(),
                safeDate,
                r.elapsedSeconds.toString(),
                r.mistakes.toString(),
                r.hintsUsed.toString(),
                r.outcome.name
            ).joinToString("|")
        }
    }

    fun deserializeMatchHistory(raw: String?): List<MatchRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = ArrayList<MatchRecord>()
        for (line in raw.lineSequence()) {
            if (line.isBlank()) continue
            val parts = line.split("|")
            if (parts.size < 9) continue
            val id = parts[0].trim()
            if (id.isEmpty()) continue
            val finishedAt = parts[1].toLongOrNull() ?: continue
            val difficulty = runCatching { Difficulty.valueOf(parts[2].trim()) }.getOrNull() ?: continue
            val isDaily = parts[3].trim().toBooleanStrictOrNull() ?: false
            val dailyDateKey = parts[4].trim().takeIf { it.isNotEmpty() }
            val elapsed = parts[5].toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val mistakes = parts[6].toIntOrNull()?.coerceAtLeast(0) ?: 0
            val hintsUsed = parts[7].toIntOrNull()?.coerceAtLeast(0) ?: 0
            val outcome = runCatching { MatchOutcome.valueOf(parts[8].trim()) }.getOrNull() ?: continue
            result.add(
                MatchRecord(
                    id = id,
                    finishedAtEpochMs = finishedAt,
                    difficulty = difficulty,
                    isDaily = isDaily,
                    dailyDateKey = dailyDateKey,
                    elapsedSeconds = elapsed,
                    mistakes = mistakes,
                    hintsUsed = hintsUsed,
                    outcome = outcome
                )
            )
        }
        return result
            .distinctBy { it.id }
            .sortedByDescending { it.finishedAtEpochMs }
            .take(BackupBundle.MAX_MATCH_HISTORY)
    }

    private fun parseKeyValues(raw: String): Map<String, String> {
        val result = HashMap<String, String>()
        for (line in raw.lineSequence()) {
            val idx = line.indexOf('=')
            if (idx > 0) {
                val key = line.substring(0, idx).trim()
                val value = line.substring(idx + 1).trim()
                result[key] = value
            }
        }
        return result
    }

    private fun encodeBoard(values: List<Int>): String {
        return values.joinToString("") { v ->
            if (v in 0..9) v.toString() else "0"
        }
    }

    private fun decodeBoard(raw: String?): List<Int>? {
        if (raw == null || raw.length != SudokuSolver.BOARD_SIZE) return null
        val list = ArrayList<Int>(SudokuSolver.BOARD_SIZE)
        for (ch in raw) {
            if (ch !in '0'..'9') return null
            list.add(ch - '0')
        }
        return list
    }

    private fun decodeNotes(raw: String?): List<Int>? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(",")
        if (parts.size != SudokuSolver.BOARD_SIZE) return null
        val list = ArrayList<Int>(SudokuSolver.BOARD_SIZE)
        for (p in parts) {
            val mask = p.toIntOrNull() ?: return null
            list.add(mask and SudokuSolver.ALL_DIGITS_MASK)
        }
        return list
    }
}
