package com.zensudoku.app.data

import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.SudokuSolver
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

object BackupCodec {
    private const val FORMAT_TAG = "ZENSUDOKU_BACKUP"
    const val TRANSFER_CODE_PREFIX = "ZSBK1:"
    const val MAX_BACKUP_BYTES = 2 * 1024 * 1024 // 2 MB safety cap

    fun encodeJson(bundle: BackupBundle): String {
        val payload = encodePayloadJson(bundle)
        val checksum = computeChecksumHex(payload)
        return "{\"format\":\"$FORMAT_TAG\",\"checksum\":\"$checksum\",\"payload\":$payload}"
    }

    fun decodeJson(raw: String?): BackupParseResult {
        if (raw.isNullOrBlank()) {
            return BackupParseResult.Error("备份内容为空，请选择有效的备份文件或粘贴完整备份码。")
        }
        val trimmed = raw.trim().removePrefix("\uFEFF")
        if (trimmed.length > MAX_BACKUP_BYTES) {
            return BackupParseResult.Error("备份文件过大，请确认选择的是静心数独备份。")
        }
        val rootObj = runCatching { JsonReader(trimmed).parseRootObject() }.getOrElse {
            return BackupParseResult.Error("备份格式无法解析，可能已损坏或不完整。")
        } ?: return BackupParseResult.Error("备份数据不是有效的 JSON 对象。")

        val format = rootObj["format"] as? String
        if (format != FORMAT_TAG) {
            return BackupParseResult.Error("不是静心数独的备份文件，无法恢复。")
        }

        val expectedChecksum = (rootObj["checksum"] as? String)?.lowercase(Locale.US)
            ?: return BackupParseResult.Error("备份缺少校验码，无法验证完整性。")

        val payloadRaw = extractRawFieldValue(trimmed, "payload")
            ?: return BackupParseResult.Error("备份缺少核心数据段。")

        val actualChecksum = computeChecksumHex(payloadRaw)
        if (actualChecksum != expectedChecksum) {
            return BackupParseResult.Error("备份校验失败，内容可能被截断或修改。")
        }

        val payloadObj = rootObj["payload"] as? Map<*, *>
            ?: return BackupParseResult.Error("备份核心数据格式无效。")

        val schemaVersion = (payloadObj["schemaVersion"] as? Number)?.toInt() ?: 0
        if (schemaVersion <= 0) {
            return BackupParseResult.Error("备份版本号无效。")
        }
        if (schemaVersion > BackupBundle.CURRENT_SCHEMA_VERSION) {
            return BackupParseResult.Error("此备份由更新版本的静心数独生成，请先升级应用后再恢复。")
        }

        val exportedAt = (payloadObj["exportedAtEpochMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val appVersion = (payloadObj["appVersion"] as? String) ?: "1.0.0"
        val stats = parseStats(payloadObj["stats"])
        val history = parseMatchHistory(payloadObj["matchHistory"])
        val settings = parseSettings(payloadObj["settings"])
        val savedGame = parseSavedGame(payloadObj["savedGame"])

        if (payloadObj["savedGame"] != null && savedGame == null) {
            return BackupParseResult.Error("备份中的未完成对局数据已损坏，无法恢复。")
        }

        return BackupParseResult.Success(
            BackupBundle(
                schemaVersion = schemaVersion,
                exportedAtEpochMs = exportedAt,
                appVersion = appVersion,
                stats = stats,
                matchHistory = history,
                settings = settings,
                savedGame = savedGame
            )
        )
    }

    fun encodeTransferCode(bundle: BackupBundle): String {
        val jsonBytes = encodeJson(bundle).toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().use { out ->
            GZIPOutputStream(out).use { gzip ->
                gzip.write(jsonBytes)
            }
            out.toByteArray()
        }
        return TRANSFER_CODE_PREFIX + base64UrlEncode(compressed)
    }

    fun decodeTransferCode(raw: String?): BackupParseResult {
        if (raw.isNullOrBlank()) {
            return BackupParseResult.Error("请输入或粘贴备份码。")
        }
        val compact = raw.trim()
        if (compact.startsWith("{")) {
            return decodeJson(compact)
        }
        val normalized = compact.filterNot { it.isWhitespace() }
        if (!normalized.startsWith(TRANSFER_CODE_PREFIX)) {
            return BackupParseResult.Error("备份码格式不正确，应以 $TRANSFER_CODE_PREFIX 开头。")
        }
        val b64 = normalized.removePrefix(TRANSFER_CODE_PREFIX)
        val compressedBytes = base64UrlDecode(b64)
            ?: return BackupParseResult.Error("备份码内容有误，可能未完整复制。")
        val decompressed = runCatching {
            GZIPInputStream(ByteArrayInputStream(compressedBytes)).use { gzip ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = gzip.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_BACKUP_BYTES) {
                        throw IllegalArgumentException("Backup too large")
                    }
                    out.write(buf, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }.getOrElse {
            return BackupParseResult.Error("备份码解压失败，请重新复制完整备份码。")
        }
        return decodeJson(decompressed)
    }

    fun mergeBundles(local: BackupBundle, incoming: BackupBundle): BackupBundle {
        val mergedHistory = (local.matchHistory + incoming.matchHistory)
            .distinctBy { it.id }
            .sortedByDescending { it.finishedAtEpochMs }
            .take(BackupBundle.MAX_MATCH_HISTORY)

        val historyByDiff = mergedHistory.groupBy { it.difficulty }
        val mergedByDiff = LinkedHashMap<Difficulty, DifficultyStats>()

        for (diff in Difficulty.entries) {
            val l = local.stats.statsFor(diff)
            val inc = incoming.stats.statsFor(diff)
            val hist = historyByDiff[diff].orEmpty()
            val histWins = hist.filter { it.outcome != MatchOutcome.FAILED }
            val histWonCount = histWins.size
            val histPerfectCount = hist.count { it.outcome == MatchOutcome.PERFECT }
            val histBestTime = histWins.minOfOrNull { it.elapsedSeconds }
            val histTotalTime = histWins.sumOf { it.elapsedSeconds }
            val histStartedCount = hist.size

            val mergedWon = maxOf(l.gamesWon, inc.gamesWon, histWonCount)
            val mergedStarted = maxOf(l.gamesStarted, inc.gamesStarted, histStartedCount, mergedWon)
            val mergedPerfect = maxOf(l.perfectWins, inc.perfectWins, histPerfectCount).coerceAtMost(mergedWon)
            val mergedBestTime = listOfNotNull(l.bestTimeSeconds, inc.bestTimeSeconds, histBestTime).minOrNull()
            val mergedTotalTime = if (mergedWon == histWonCount && histWonCount > 0) {
                histTotalTime
            } else {
                maxOf(l.totalWinTimeSeconds, inc.totalWinTimeSeconds, histTotalTime)
            }
            val mergedBestStreak = maxOf(l.bestStreak, inc.bestStreak)
            val mergedCurrentStreak = maxOf(l.currentStreak, inc.currentStreak).coerceAtMost(mergedBestStreak)

            mergedByDiff[diff] = DifficultyStats(
                gamesStarted = mergedStarted,
                gamesWon = mergedWon,
                perfectWins = mergedPerfect,
                bestTimeSeconds = mergedBestTime,
                totalWinTimeSeconds = mergedTotalTime,
                currentStreak = mergedCurrentStreak,
                bestStreak = mergedBestStreak
            )
        }

        val mergedDailyDates = local.stats.completedDailyDates + incoming.stats.completedDailyDates
        val localIsFresh = local.stats.overall().gamesStarted == 0 && local.matchHistory.isEmpty()
        val mergedSettings = if (localIsFresh) incoming.settings else local.settings
        val mergedSavedGame = local.savedGame ?: incoming.savedGame

        return BackupBundle(
            schemaVersion = BackupBundle.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = maxOf(local.exportedAtEpochMs, incoming.exportedAtEpochMs),
            appVersion = local.appVersion,
            stats = SudokuStats(
                byDifficulty = mergedByDiff,
                completedDailyDates = mergedDailyDates
            ),
            matchHistory = mergedHistory,
            settings = mergedSettings,
            savedGame = mergedSavedGame
        )
    }

    private fun encodePayloadJson(bundle: BackupBundle): String {
        val sb = StringBuilder(1024)
        sb.append('{')
        sb.append("\"schemaVersion\":").append(bundle.schemaVersion)
        sb.append(",\"exportedAtEpochMs\":").append(bundle.exportedAtEpochMs)
        sb.append(",\"appVersion\":").append(jsonString(bundle.appVersion))
        sb.append(",\"stats\":").append(encodeStatsJson(bundle.stats))
        sb.append(",\"matchHistory\":").append(encodeMatchHistoryJson(bundle.matchHistory))
        sb.append(",\"settings\":").append(encodeSettingsJson(bundle.settings))
        sb.append(",\"savedGame\":").append(
            if (bundle.savedGame != null) encodeSavedGameJson(bundle.savedGame) else "null"
        )
        sb.append('}')
        return sb.toString()
    }

    private fun encodeStatsJson(stats: SudokuStats): String {
        val sb = StringBuilder()
        sb.append("{\"byDifficulty\":{")
        Difficulty.entries.forEachIndexed { idx, diff ->
            if (idx > 0) sb.append(',')
            val s = stats.statsFor(diff)
            sb.append(jsonString(diff.name)).append(":{")
            sb.append("\"gamesStarted\":").append(s.gamesStarted)
            sb.append(",\"gamesWon\":").append(s.gamesWon)
            sb.append(",\"perfectWins\":").append(s.perfectWins)
            sb.append(",\"bestTimeSeconds\":").append(s.bestTimeSeconds?.toString() ?: "null")
            sb.append(",\"totalWinTimeSeconds\":").append(s.totalWinTimeSeconds)
            sb.append(",\"currentStreak\":").append(s.currentStreak)
            sb.append(",\"bestStreak\":").append(s.bestStreak)
            sb.append('}')
        }
        sb.append("},\"completedDailyDates\":[")
        stats.completedDailyDates.sorted().forEachIndexed { idx, date ->
            if (idx > 0) sb.append(',')
            sb.append(jsonString(date))
        }
        sb.append("]}")
        return sb.toString()
    }

    private fun encodeMatchHistoryJson(records: List<MatchRecord>): String {
        val sb = StringBuilder()
        sb.append('[')
        records
            .distinctBy { it.id }
            .sortedByDescending { it.finishedAtEpochMs }
            .take(BackupBundle.MAX_MATCH_HISTORY)
            .forEachIndexed { idx, r ->
                if (idx > 0) sb.append(',')
                sb.append('{')
                sb.append("\"id\":").append(jsonString(r.id))
                sb.append(",\"finishedAtEpochMs\":").append(r.finishedAtEpochMs)
                sb.append(",\"difficulty\":").append(jsonString(r.difficulty.name))
                sb.append(",\"isDaily\":").append(r.isDaily)
                sb.append(",\"dailyDateKey\":").append(r.dailyDateKey?.let(::jsonString) ?: "null")
                sb.append(",\"elapsedSeconds\":").append(r.elapsedSeconds)
                sb.append(",\"mistakes\":").append(r.mistakes)
                sb.append(",\"hintsUsed\":").append(r.hintsUsed)
                sb.append(",\"outcome\":").append(jsonString(r.outcome.name))
                sb.append('}')
            }
        sb.append(']')
        return sb.toString()
    }

    private fun encodeSettingsJson(settings: UserSettings): String {
        return buildString {
            append('{')
            append("\"theme\":").append(jsonString(settings.theme.name))
            append(",\"autoCheckMistakes\":").append(settings.autoCheckMistakes)
            append(",\"mistakeLimitEnabled\":").append(settings.mistakeLimitEnabled)
            append(",\"autoRemoveNotes\":").append(settings.autoRemoveNotes)
            append(",\"highlightSameDigits\":").append(settings.highlightSameDigits)
            append(",\"showRemainingCounts\":").append(settings.showRemainingCounts)
            append(",\"hapticFeedback\":").append(settings.hapticFeedback)
            append(",\"keepScreenOn\":").append(settings.keepScreenOn)
            append(",\"autoBackupToDownloads\":").append(settings.autoBackupToDownloads)
            append('}')
        }
    }

    private fun encodeSavedGameJson(game: SavedGameState): String {
        return buildString {
            append('{')
            append("\"puzzle\":").append(jsonString(game.puzzle.joinToString("") { if (it in 0..9) it.toString() else "0" }))
            append(",\"solution\":").append(jsonString(game.solution.joinToString("") { if (it in 0..9) it.toString() else "0" }))
            append(",\"board\":").append(jsonString(game.board.joinToString("") { if (it in 0..9) it.toString() else "0" }))
            append(",\"notes\":[").append(game.notes.joinToString(",")).append(']')
            append(",\"difficulty\":").append(jsonString(game.difficulty.name))
            append(",\"isDaily\":").append(game.isDaily)
            append(",\"dailyDateKey\":").append(game.dailyDateKey?.let(::jsonString) ?: "null")
            append(",\"elapsedSeconds\":").append(game.elapsedSeconds)
            append(",\"mistakes\":").append(game.mistakes)
            append(",\"maxMistakes\":").append(game.maxMistakes)
            append(",\"hintsUsed\":").append(game.hintsUsed)
            append(",\"isFailed\":").append(game.isFailed)
            append('}')
        }
    }

    private fun parseStats(raw: Any?): SudokuStats {
        val obj = raw as? Map<*, *> ?: return SudokuStats()
        val byDiffObj = obj["byDifficulty"] as? Map<*, *>
        val byDiff = LinkedHashMap<Difficulty, DifficultyStats>()
        for (diff in Difficulty.entries) {
            val sObj = byDiffObj?.get(diff.name) as? Map<*, *>
            byDiff[diff] = if (sObj == null) {
                DifficultyStats()
            } else {
                DifficultyStats(
                    gamesStarted = (sObj["gamesStarted"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                    gamesWon = (sObj["gamesWon"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                    perfectWins = (sObj["perfectWins"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                    bestTimeSeconds = (sObj["bestTimeSeconds"] as? Number)?.toLong()?.coerceAtLeast(0L),
                    totalWinTimeSeconds = (sObj["totalWinTimeSeconds"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
                    currentStreak = (sObj["currentStreak"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                    bestStreak = (sObj["bestStreak"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
                )
            }
        }
        val datesRaw = obj["completedDailyDates"] as? List<*>
        val dates = datesRaw
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
            ?.toSet()
            ?: emptySet()
        return SudokuStats(byDifficulty = byDiff, completedDailyDates = dates)
    }

    private fun parseMatchHistory(raw: Any?): List<MatchRecord> {
        val list = raw as? List<*> ?: return emptyList()
        val result = ArrayList<MatchRecord>()
        for (item in list) {
            val obj = item as? Map<*, *> ?: continue
            val id = (obj["id"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            val finishedAt = (obj["finishedAtEpochMs"] as? Number)?.toLong() ?: continue
            val difficulty = runCatching { Difficulty.valueOf((obj["difficulty"] as? String) ?: "") }.getOrNull()
                ?: continue
            val isDaily = obj["isDaily"] as? Boolean ?: false
            val dailyDateKey = (obj["dailyDateKey"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            val elapsed = (obj["elapsedSeconds"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
            val mistakes = (obj["mistakes"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
            val hints = (obj["hintsUsed"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
            val outcome = runCatching { MatchOutcome.valueOf((obj["outcome"] as? String) ?: "") }.getOrNull()
                ?: continue
            result.add(
                MatchRecord(
                    id = id,
                    finishedAtEpochMs = finishedAt,
                    difficulty = difficulty,
                    isDaily = isDaily,
                    dailyDateKey = dailyDateKey,
                    elapsedSeconds = elapsed,
                    mistakes = mistakes,
                    hintsUsed = hints,
                    outcome = outcome
                )
            )
        }
        return result
            .distinctBy { it.id }
            .sortedByDescending { it.finishedAtEpochMs }
            .take(BackupBundle.MAX_MATCH_HISTORY)
    }

    private fun parseSettings(raw: Any?): UserSettings {
        val obj = raw as? Map<*, *> ?: return UserSettings()
        val d = UserSettings()
        val theme = runCatching { AppTheme.valueOf((obj["theme"] as? String) ?: "") }.getOrNull() ?: d.theme
        return UserSettings(
            theme = theme,
            autoCheckMistakes = obj["autoCheckMistakes"] as? Boolean ?: d.autoCheckMistakes,
            mistakeLimitEnabled = obj["mistakeLimitEnabled"] as? Boolean ?: d.mistakeLimitEnabled,
            autoRemoveNotes = obj["autoRemoveNotes"] as? Boolean ?: d.autoRemoveNotes,
            highlightSameDigits = obj["highlightSameDigits"] as? Boolean ?: d.highlightSameDigits,
            showRemainingCounts = obj["showRemainingCounts"] as? Boolean ?: d.showRemainingCounts,
            hapticFeedback = obj["hapticFeedback"] as? Boolean ?: d.hapticFeedback,
            keepScreenOn = obj["keepScreenOn"] as? Boolean ?: d.keepScreenOn,
            autoBackupToDownloads = obj["autoBackupToDownloads"] as? Boolean ?: d.autoBackupToDownloads
        )
    }

    private fun parseSavedGame(raw: Any?): SavedGameState? {
        val obj = raw as? Map<*, *> ?: return null
        val puzzle = decodeBoardString(obj["puzzle"] as? String) ?: return null
        val solution = decodeBoardString(obj["solution"] as? String) ?: return null
        val board = decodeBoardString(obj["board"] as? String) ?: return null
        val notesRaw = obj["notes"] as? List<*> ?: return null
        if (notesRaw.size != SudokuSolver.BOARD_SIZE) return null
        val notes = ArrayList<Int>(SudokuSolver.BOARD_SIZE)
        for (item in notesRaw) {
            val mask = (item as? Number)?.toInt() ?: return null
            notes.add(mask and SudokuSolver.ALL_DIGITS_MASK)
        }
        val difficulty = runCatching { Difficulty.valueOf((obj["difficulty"] as? String) ?: "") }.getOrNull()
            ?: return null
        if (!SudokuSolver.isSolved(solution.toIntArray())) return null

        return SavedGameState(
            puzzle = puzzle,
            solution = solution,
            board = board,
            notes = notes,
            difficulty = difficulty,
            isDaily = obj["isDaily"] as? Boolean ?: false,
            dailyDateKey = (obj["dailyDateKey"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
            elapsedSeconds = (obj["elapsedSeconds"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
            mistakes = (obj["mistakes"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            maxMistakes = (obj["maxMistakes"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 3,
            hintsUsed = (obj["hintsUsed"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            isFailed = obj["isFailed"] as? Boolean ?: false
        )
    }

    private fun decodeBoardString(raw: String?): List<Int>? {
        if (raw == null || raw.length != SudokuSolver.BOARD_SIZE) return null
        val result = ArrayList<Int>(SudokuSolver.BOARD_SIZE)
        for (ch in raw) {
            if (ch !in '0'..'9') return null
            result.add(ch - '0')
        }
        return result
    }

    private fun computeChecksumHex(text: String): String {
        val crc = CRC32()
        crc.update(text.toByteArray(Charsets.UTF_8))
        return String.format(Locale.US, "%08x", crc.value)
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun extractRawFieldValue(json: String, fieldName: String): String? {
        val marker = "\"$fieldName\""
        val keyIdx = json.indexOf(marker)
        if (keyIdx < 0) return null
        var i = keyIdx + marker.length
        while (i < json.length && json[i].isWhitespace()) i++
        if (i >= json.length || json[i] != ':') return null
        i++
        while (i < json.length && json[i].isWhitespace()) i++
        if (i >= json.length || json[i] != '{') return null

        val start = i
        var depth = 0
        var inString = false
        var escaped = false
        while (i < json.length) {
            val ch = json[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return json.substring(start, i + 1)
                        }
                    }
                }
            }
            i++
        }
        return null
    }

    // Pure-Kotlin RFC 4648 Base64URL (no padding) so it works on API 24+ and JVM unit tests
    private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val B64_DECODE = IntArray(128) { -1 }.apply {
        for (i in B64_ALPHABET.indices) {
            this[B64_ALPHABET[i].code] = i
        }
        this['+'.code] = 62
        this['/'.code] = 63
    }

    private fun base64UrlEncode(input: ByteArray): String {
        val out = StringBuilder((input.size * 4 + 2) / 3)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val hasB1 = i + 1 < input.size
            val hasB2 = i + 2 < input.size
            val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0

            out.append(B64_ALPHABET[b0 ushr 2])
            out.append(B64_ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) out.append(B64_ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            if (hasB2) out.append(B64_ALPHABET[b2 and 0x3F])
            i += 3
        }
        return out.toString()
    }

    private fun base64UrlDecode(input: String): ByteArray? {
        val clean = input.trimEnd('=')
        if (clean.isEmpty()) return ByteArray(0)
        val out = ByteArrayOutputStream(clean.length * 3 / 4)
        var buffer = 0
        var bits = 0
        for (ch in clean) {
            val code = ch.code
            if (code >= 128) return null
            val value = B64_DECODE[code]
            if (value < 0) return null
            buffer = (buffer shl 6) or value
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer ushr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    private class JsonReader(private val text: String) {
        private var pos = 0

        fun parseRootObject(): Map<String, Any?>? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (pos != text.length) {
                throw IllegalArgumentException("Trailing characters at $pos")
            }
            @Suppress("UNCHECKED_CAST")
            return value as? Map<String, Any?>
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= text.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected char '${text[pos]}' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (pos >= text.length || text[pos] != '"') {
                    throw IllegalArgumentException("Expected object key at $pos")
                }
                val key = parseString()
                skipWhitespace()
                if (pos >= text.length || text[pos] != ':') {
                    throw IllegalArgumentException("Expected ':' at $pos")
                }
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos >= text.length) throw IllegalArgumentException("Unterminated object")
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= text.length) throw IllegalArgumentException("Unterminated array")
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    if (pos >= text.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = text[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > text.length) throw IllegalArgumentException("Invalid unicode escape")
                            val hex = text.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                    }
                } else {
                    sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseLiteral(expected: String, value: Any?): Any? {
            if (!text.startsWith(expected, pos)) {
                throw IllegalArgumentException("Expected $expected at $pos")
            }
            pos += expected.length
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (text[pos] == '-') pos++
            var hasDotOrExp = false
            while (pos < text.length) {
                val ch = text[pos]
                if (ch in '0'..'9') {
                    pos++
                } else if (ch == '.' || ch == 'e' || ch == 'E' || ch == '+' || ch == '-') {
                    if ((ch == '+' || ch == '-') && pos == start) break
                    hasDotOrExp = true
                    pos++
                } else {
                    break
                }
            }
            val token = text.substring(start, pos)
            return if (hasDotOrExp) token.toDouble() else token.toLong()
        }

        private fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) {
                pos++
            }
        }
    }
}
