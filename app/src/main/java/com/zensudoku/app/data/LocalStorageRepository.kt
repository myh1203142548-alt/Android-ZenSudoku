package com.zensudoku.app.data

import android.content.Context
import java.util.Calendar
import java.util.Locale

class LocalStorageRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSavedGame(): SavedGameState? {
        return GameSerializer.deserializeGame(prefs.getString(KEY_SAVED_GAME, null))
    }

    fun saveGame(game: SavedGameState) {
        prefs.edit().putString(KEY_SAVED_GAME, GameSerializer.serializeGame(game)).apply()
    }

    fun clearSavedGame() {
        prefs.edit().remove(KEY_SAVED_GAME).apply()
    }

    fun loadStats(): SudokuStats {
        return GameSerializer.deserializeStats(prefs.getString(KEY_STATS, null))
    }

    fun saveStats(stats: SudokuStats) {
        prefs.edit().putString(KEY_STATS, GameSerializer.serializeStats(stats)).apply()
    }

    fun loadSettings(): UserSettings {
        return GameSerializer.deserializeSettings(prefs.getString(KEY_SETTINGS, null))
    }

    fun saveSettings(settings: UserSettings) {
        prefs.edit().putString(KEY_SETTINGS, GameSerializer.serializeSettings(settings)).apply()
    }

    fun loadMatchHistory(): List<MatchRecord> {
        return GameSerializer.deserializeMatchHistory(prefs.getString(KEY_MATCH_HISTORY, null))
    }

    fun saveMatchHistory(records: List<MatchRecord>) {
        prefs.edit().putString(KEY_MATCH_HISTORY, GameSerializer.serializeMatchHistory(records)).apply()
    }

    fun loadLastAutoBackupEpochMs(): Long? {
        val value = prefs.getLong(KEY_LAST_AUTO_BACKUP_MS, -1L)
        return if (value > 0L) value else null
    }

    fun saveLastAutoBackupEpochMs(epochMs: Long) {
        prefs.edit().putLong(KEY_LAST_AUTO_BACKUP_MS, epochMs).apply()
    }

    fun loadAutoBackupUri(): String? {
        return prefs.getString(KEY_AUTO_BACKUP_URI, null)?.takeIf { it.isNotBlank() }
    }

    fun saveAutoBackupUri(uri: String?) {
        val editor = prefs.edit()
        if (uri.isNullOrBlank()) {
            editor.remove(KEY_AUTO_BACKUP_URI)
        } else {
            editor.putString(KEY_AUTO_BACKUP_URI, uri)
        }
        editor.apply()
    }

    fun todayDateKey(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    private companion object {
        const val PREFS_NAME = "zensudoku_offline_store"
        const val KEY_SAVED_GAME = "saved_game_v1"
        const val KEY_STATS = "stats_v1"
        const val KEY_SETTINGS = "settings_v1"
        const val KEY_MATCH_HISTORY = "match_history_v1"
        const val KEY_LAST_AUTO_BACKUP_MS = "last_auto_backup_ms_v1"
        const val KEY_AUTO_BACKUP_URI = "auto_backup_uri_v1"
    }
}
