package com.zensudoku.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zensudoku.app.data.BackupBundle
import com.zensudoku.app.data.BackupCodec
import com.zensudoku.app.data.BackupParseResult
import com.zensudoku.app.data.BackupStorageManager
import com.zensudoku.app.data.DifficultyStats
import com.zensudoku.app.data.LocalStorageRepository
import com.zensudoku.app.data.MatchOutcome
import com.zensudoku.app.data.MatchRecord
import com.zensudoku.app.data.RestoreMode
import com.zensudoku.app.data.SavedGameState
import com.zensudoku.app.data.SudokuStats
import com.zensudoku.app.data.UserSettings
import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.HintEngine
import com.zensudoku.app.engine.SudokuGenerator
import com.zensudoku.app.engine.SudokuSolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

class SudokuViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = LocalStorageRepository(application)
    private val backupManager = BackupStorageManager(application)
    private val autoBackupMutex = Mutex()

    private val _uiState = MutableStateFlow(
        run {
            val today = repo.todayDateKey()
            val saved = repo.loadSavedGame()
            val stats = repo.loadStats()
            val history = repo.loadMatchHistory()
            val settings = repo.loadSettings()
            val lastBackupMs = repo.loadLastAutoBackupEpochMs()
            MainUiState.initial(
                todayDateKey = today,
                savedGame = saved,
                stats = stats,
                matchHistory = history,
                settings = settings,
                lastAutoBackupEpochMs = lastBackupMs
            )
        }
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    fun refreshTodayDateIfNeeded() {
        val today = repo.todayDateKey()
        if (today != _uiState.value.todayDateKey) {
            _uiState.update { state ->
                state.copy(
                    todayDateKey = today,
                    dailyDifficultyToday = SudokuGenerator.dailyDifficultyForDate(today),
                    isDailyCompletedToday = state.stats.completedDailyDates.contains(today)
                )
            }
        }
    }

    fun startNewGame(difficulty: Difficulty) {
        if (_uiState.value.isGenerating) return
        stopTimer()
        recordFailedGameIfNeeded(_uiState.value.activeGame ?: _uiState.value.savedGamePreview?.takeIf { it.isFailed })
        _uiState.update { it.copy(isGenerating = true) }

        viewModelScope.launch {
            val generated = withContext(Dispatchers.Default) {
                SudokuGenerator.generate(difficulty)
            }
            val currentSettings = _uiState.value.settings
            val derived = GameState.computeDerived(
                puzzle = generated.puzzle,
                solution = generated.solution,
                board = generated.puzzle,
                autoCheckMistakes = currentSettings.autoCheckMistakes
            )
            val newGame = GameState(
                puzzle = generated.puzzle,
                solution = generated.solution,
                board = generated.puzzle,
                notes = List(SudokuSolver.BOARD_SIZE) { 0 },
                difficulty = difficulty,
                isDaily = false,
                dailyDateKey = null,
                selectedCell = generated.puzzle.indexOfFirst { it == 0 }.takeIf { it >= 0 },
                conflictingCells = derived.conflictingCells,
                wrongCells = derived.wrongCells,
                digitCounts = derived.digitCounts,
                filledCount = derived.filledCount
            )
            val updatedStats = recordGameStarted(_uiState.value.stats, difficulty)
            repo.saveStats(updatedStats)
            val saved = newGame.toSavedGameState()
            repo.saveGame(saved)

            _uiState.update {
                it.copy(
                    destination = AppDestination.GAME,
                    isGenerating = false,
                    activeGame = newGame,
                    savedGamePreview = saved,
                    stats = updatedStats
                )
            }
            startTimerIfActive()
        }
    }

    fun startDailyChallenge() {
        if (_uiState.value.isGenerating) return
        refreshTodayDateIfNeeded()
        val today = _uiState.value.todayDateKey

        // If user already has an unfinished saved game for today's daily challenge, resume it
        val existingSaved = _uiState.value.savedGamePreview
        if (existingSaved != null && existingSaved.isDaily && existingSaved.dailyDateKey == today) {
            resumeSavedGame()
            return
        }

        stopTimer()
        recordFailedGameIfNeeded(_uiState.value.activeGame ?: _uiState.value.savedGamePreview?.takeIf { it.isFailed })
        _uiState.update { it.copy(isGenerating = true) }

        viewModelScope.launch {
            val generated = withContext(Dispatchers.Default) {
                SudokuGenerator.generateDaily(today)
            }
            val currentSettings = _uiState.value.settings
            val derived = GameState.computeDerived(
                puzzle = generated.puzzle,
                solution = generated.solution,
                board = generated.puzzle,
                autoCheckMistakes = currentSettings.autoCheckMistakes
            )
            val newGame = GameState(
                puzzle = generated.puzzle,
                solution = generated.solution,
                board = generated.puzzle,
                notes = List(SudokuSolver.BOARD_SIZE) { 0 },
                difficulty = generated.difficulty,
                isDaily = true,
                dailyDateKey = today,
                selectedCell = generated.puzzle.indexOfFirst { it == 0 }.takeIf { it >= 0 },
                conflictingCells = derived.conflictingCells,
                wrongCells = derived.wrongCells,
                digitCounts = derived.digitCounts,
                filledCount = derived.filledCount
            )
            val updatedStats = recordGameStarted(_uiState.value.stats, generated.difficulty)
            repo.saveStats(updatedStats)
            val saved = newGame.toSavedGameState()
            repo.saveGame(saved)

            _uiState.update {
                it.copy(
                    destination = AppDestination.GAME,
                    isGenerating = false,
                    activeGame = newGame,
                    savedGamePreview = saved,
                    stats = updatedStats
                )
            }
            startTimerIfActive()
        }
    }

    fun resumeSavedGame() {
        val saved = _uiState.value.savedGamePreview ?: repo.loadSavedGame() ?: return
        val currentSettings = _uiState.value.settings
        val derived = GameState.computeDerived(
            puzzle = saved.puzzle,
            solution = saved.solution,
            board = saved.board,
            autoCheckMistakes = currentSettings.autoCheckMistakes
        )
        val resumed = GameState(
            puzzle = saved.puzzle,
            solution = saved.solution,
            board = saved.board,
            notes = saved.notes,
            difficulty = saved.difficulty,
            isDaily = saved.isDaily,
            dailyDateKey = saved.dailyDateKey,
            selectedCell = saved.board.indexOfFirst { it == 0 }.takeIf { it >= 0 },
            elapsedSeconds = saved.elapsedSeconds,
            mistakes = saved.mistakes,
            maxMistakes = saved.maxMistakes,
            hintsUsed = saved.hintsUsed,
            isPaused = false,
            isCompleted = false,
            isFailed = saved.isFailed,
            conflictingCells = derived.conflictingCells,
            wrongCells = derived.wrongCells,
            digitCounts = derived.digitCounts,
            filledCount = derived.filledCount
        )
        _uiState.update {
            it.copy(
                destination = AppDestination.GAME,
                activeGame = resumed
            )
        }
        startTimerIfActive()
    }

    fun selectCell(index: Int) {
        if (index !in 0 until SudokuSolver.BOARD_SIZE) return
        _uiState.update { state ->
            val game = state.activeGame ?: return@update state
            if (game.isPaused || game.isCompleted || game.isFailed) return@update state
            state.copy(
                activeGame = game.copy(
                    selectedCell = index,
                    activeHint = game.activeHint?.takeIf { it.cellIndex == index }
                )
            )
        }
    }

    fun inputDigit(digit: Int) {
        if (digit !in 1..9) return
        val state = _uiState.value
        val game = state.activeGame ?: return
        if (game.isPaused || game.isCompleted || game.isFailed) return
        val idx = game.selectedCell ?: return
        if (game.puzzle[idx] != 0) return

        val settings = state.settings
        val snapshot = UndoSnapshot(
            board = game.board,
            notes = game.notes,
            selectedCell = game.selectedCell
        )

        if (game.isNotesMode) {
            if (game.board[idx] != 0) return
            val bit = 1 shl digit
            val updatedNotes = game.notes.toMutableList()
            updatedNotes[idx] = updatedNotes[idx] xor bit
            val updatedGame = game.copy(
                notes = updatedNotes,
                activeHint = null,
                undoStack = pushUndo(game.undoStack, snapshot)
            )
            commitActiveGame(updatedGame)
            return
        }

        // Standard digit entry: tapping the same digit clears it
        if (game.board[idx] == digit) {
            eraseSelectedCell()
            return
        }

        val updatedBoard = game.board.toMutableList()
        updatedBoard[idx] = digit

        val updatedNotes = game.notes.toMutableList()
        updatedNotes[idx] = 0

        val isCorrect = digit == game.solution[idx]
        var newMistakes = game.mistakes
        var newFailed = false
        if (settings.autoCheckMistakes && !isCorrect) {
            newMistakes++
            if (settings.mistakeLimitEnabled && newMistakes >= game.maxMistakes) {
                newFailed = true
            }
        }

        if (settings.autoRemoveNotes && (!settings.autoCheckMistakes || isCorrect)) {
            val bit = 1 shl digit
            for (peer in SudokuSolver.PEERS[idx]) {
                if (updatedNotes[peer] != 0) {
                    updatedNotes[peer] = updatedNotes[peer] and bit.inv()
                }
            }
        }

        val derived = GameState.computeDerived(
            puzzle = game.puzzle,
            solution = game.solution,
            board = updatedBoard,
            autoCheckMistakes = settings.autoCheckMistakes
        )
        val solved = derived.filledCount == SudokuSolver.BOARD_SIZE &&
            SudokuSolver.isSolved(updatedBoard.toIntArray())

        if (solved) {
            handleWin(
                game.copy(
                    board = updatedBoard,
                    notes = updatedNotes,
                    mistakes = newMistakes,
                    isCompleted = true,
                    activeHint = null,
                    undoStack = pushUndo(game.undoStack, snapshot),
                    conflictingCells = derived.conflictingCells,
                    wrongCells = derived.wrongCells,
                    digitCounts = derived.digitCounts,
                    filledCount = derived.filledCount
                )
            )
            return
        }

        val updatedGame = game.copy(
            board = updatedBoard,
            notes = updatedNotes,
            mistakes = newMistakes,
            isFailed = newFailed,
            activeHint = null,
            undoStack = pushUndo(game.undoStack, snapshot),
            conflictingCells = derived.conflictingCells,
            wrongCells = derived.wrongCells,
            digitCounts = derived.digitCounts,
            filledCount = derived.filledCount
        )
        if (newFailed) {
            stopTimer()
        }
        commitActiveGame(updatedGame)
    }

    fun eraseSelectedCell() {
        val state = _uiState.value
        val game = state.activeGame ?: return
        if (game.isPaused || game.isCompleted || game.isFailed) return
        val idx = game.selectedCell ?: return
        if (game.puzzle[idx] != 0) return
        if (game.board[idx] == 0 && game.notes[idx] == 0) return

        val snapshot = UndoSnapshot(game.board, game.notes, game.selectedCell)
        val updatedBoard = game.board.toMutableList()
        val updatedNotes = game.notes.toMutableList()
        updatedBoard[idx] = 0
        updatedNotes[idx] = 0

        val derived = GameState.computeDerived(
            puzzle = game.puzzle,
            solution = game.solution,
            board = updatedBoard,
            autoCheckMistakes = state.settings.autoCheckMistakes
        )
        val updatedGame = game.copy(
            board = updatedBoard,
            notes = updatedNotes,
            activeHint = null,
            undoStack = pushUndo(game.undoStack, snapshot),
            conflictingCells = derived.conflictingCells,
            wrongCells = derived.wrongCells,
            digitCounts = derived.digitCounts,
            filledCount = derived.filledCount
        )
        commitActiveGame(updatedGame)
    }

    fun undo() {
        val state = _uiState.value
        val game = state.activeGame ?: return
        if (game.isPaused || game.isCompleted || game.isFailed) return
        val last = game.undoStack.lastOrNull() ?: return

        val derived = GameState.computeDerived(
            puzzle = game.puzzle,
            solution = game.solution,
            board = last.board,
            autoCheckMistakes = state.settings.autoCheckMistakes
        )
        val updatedGame = game.copy(
            board = last.board,
            notes = last.notes,
            selectedCell = last.selectedCell,
            activeHint = null,
            undoStack = game.undoStack.dropLast(1),
            conflictingCells = derived.conflictingCells,
            wrongCells = derived.wrongCells,
            digitCounts = derived.digitCounts,
            filledCount = derived.filledCount
        )
        commitActiveGame(updatedGame)
    }

    fun toggleNotesMode() {
        _uiState.update { state ->
            val game = state.activeGame ?: return@update state
            if (game.isPaused || game.isCompleted || game.isFailed) return@update state
            state.copy(activeGame = game.copy(isNotesMode = !game.isNotesMode))
        }
    }

    fun requestHint() {
        val state = _uiState.value
        val game = state.activeGame ?: return
        if (game.isPaused || game.isCompleted || game.isFailed) return

        val hint = HintEngine.findHint(
            puzzle = game.puzzle,
            board = game.board,
            solution = game.solution,
            selectedCell = game.selectedCell
        ) ?: return

        val snapshot = UndoSnapshot(game.board, game.notes, game.selectedCell)
        val updatedBoard = game.board.toMutableList()
        val updatedNotes = game.notes.toMutableList()
        updatedBoard[hint.cellIndex] = hint.digit
        updatedNotes[hint.cellIndex] = 0

        if (state.settings.autoRemoveNotes) {
            val bit = 1 shl hint.digit
            for (peer in SudokuSolver.PEERS[hint.cellIndex]) {
                if (updatedNotes[peer] != 0) {
                    updatedNotes[peer] = updatedNotes[peer] and bit.inv()
                }
            }
        }

        val derived = GameState.computeDerived(
            puzzle = game.puzzle,
            solution = game.solution,
            board = updatedBoard,
            autoCheckMistakes = state.settings.autoCheckMistakes
        )
        val solved = derived.filledCount == SudokuSolver.BOARD_SIZE &&
            SudokuSolver.isSolved(updatedBoard.toIntArray())

        val candidateGame = game.copy(
            board = updatedBoard,
            notes = updatedNotes,
            selectedCell = hint.cellIndex,
            hintsUsed = game.hintsUsed + 1,
            activeHint = hint,
            undoStack = pushUndo(game.undoStack, snapshot),
            conflictingCells = derived.conflictingCells,
            wrongCells = derived.wrongCells,
            digitCounts = derived.digitCounts,
            filledCount = derived.filledCount
        )

        if (solved) {
            handleWin(candidateGame.copy(isCompleted = true))
        } else {
            commitActiveGame(candidateGame)
        }
    }

    fun dismissHint() {
        _uiState.update { state ->
            val game = state.activeGame ?: return@update state
            state.copy(activeGame = game.copy(activeHint = null))
        }
    }

    fun autoFillAllNotes() {
        val state = _uiState.value
        val game = state.activeGame ?: return
        if (game.isPaused || game.isCompleted || game.isFailed) return

        val snapshot = UndoSnapshot(game.board, game.notes, game.selectedCell)
        val boardArr = game.board.toIntArray()
        val updatedNotes = MutableList(SudokuSolver.BOARD_SIZE) { i ->
            if (boardArr[i] == 0) SudokuSolver.getCandidatesMask(boardArr, i) else 0
        }
        val updatedGame = game.copy(
            notes = updatedNotes,
            activeHint = null,
            undoStack = pushUndo(game.undoStack, snapshot)
        )
        commitActiveGame(updatedGame)
    }

    fun clearAllNotes() {
        val state = _uiState.value
        val game = state.activeGame ?: return
        if (game.isPaused || game.isCompleted || game.isFailed) return
        if (game.notes.all { it == 0 }) return

        val snapshot = UndoSnapshot(game.board, game.notes, game.selectedCell)
        val updatedGame = game.copy(
            notes = List(SudokuSolver.BOARD_SIZE) { 0 },
            activeHint = null,
            undoStack = pushUndo(game.undoStack, snapshot)
        )
        commitActiveGame(updatedGame)
    }

    fun restartCurrentGame() {
        val state = _uiState.value
        val game = state.activeGame ?: return
        if (game.isFailed) {
            recordFailedGameIfNeeded(game)
        }
        val derived = GameState.computeDerived(
            puzzle = game.puzzle,
            solution = game.solution,
            board = game.puzzle,
            autoCheckMistakes = state.settings.autoCheckMistakes
        )
        val restarted = game.copy(
            board = game.puzzle,
            notes = List(SudokuSolver.BOARD_SIZE) { 0 },
            selectedCell = game.puzzle.indexOfFirst { it == 0 }.takeIf { it >= 0 },
            elapsedSeconds = 0L,
            mistakes = 0,
            hintsUsed = 0,
            isPaused = false,
            isCompleted = false,
            isFailed = false,
            isNewBestTime = false,
            activeHint = null,
            undoStack = emptyList(),
            conflictingCells = derived.conflictingCells,
            wrongCells = derived.wrongCells,
            digitCounts = derived.digitCounts,
            filledCount = derived.filledCount
        )
        commitActiveGame(restarted)
        startTimerIfActive()
    }

    fun continueAfterFailure() {
        val game = _uiState.value.activeGame ?: return
        if (!game.isFailed) return
        val updated = game.copy(
            maxMistakes = game.maxMistakes + 3,
            isFailed = false,
            isPaused = false
        )
        commitActiveGame(updated)
        startTimerIfActive()
    }

    fun togglePause() {
        val game = _uiState.value.activeGame ?: return
        if (game.isCompleted || game.isFailed) return
        val nowPaused = !game.isPaused
        val updated = game.copy(isPaused = nowPaused)
        if (nowPaused) {
            stopTimer()
        }
        commitActiveGame(updated)
        if (!nowPaused) {
            startTimerIfActive()
        }
    }

    fun onAppPaused() {
        val state = _uiState.value
        val game = state.activeGame ?: return
        stopTimer()
        if (!game.isCompleted) {
            val pausedGame = if (!game.isFailed) game.copy(isPaused = true) else game
            val saved = pausedGame.toSavedGameState()
            repo.saveGame(saved)
            _uiState.update {
                it.copy(
                    activeGame = pausedGame,
                    savedGamePreview = saved
                )
            }
            triggerAutoBackupAsync()
        }
    }

    fun navigateTo(destination: AppDestination) {
        if (destination != AppDestination.GAME) {
            stopTimer()
            val currentGame = _uiState.value.activeGame
            if (currentGame != null && !currentGame.isCompleted) {
                val saved = currentGame.toSavedGameState()
                repo.saveGame(saved)
                _uiState.update { it.copy(savedGamePreview = saved) }
                triggerAutoBackupAsync()
            }
        }
        refreshTodayDateIfNeeded()
        _uiState.update { it.copy(destination = destination) }
    }

    fun navigateBackFromGame() {
        val game = _uiState.value.activeGame
        stopTimer()
        if (game != null && !game.isCompleted) {
            val saved = game.toSavedGameState()
            repo.saveGame(saved)
            _uiState.update {
                it.copy(
                    destination = AppDestination.HOME,
                    activeGame = null,
                    savedGamePreview = saved
                )
            }
            triggerAutoBackupAsync()
        } else {
            _uiState.update {
                it.copy(
                    destination = AppDestination.HOME,
                    activeGame = null
                )
            }
        }
        refreshTodayDateIfNeeded()
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val newSettings = transform(_uiState.value.settings)
        repo.saveSettings(newSettings)
        _uiState.update { state ->
            val updatedActive = state.activeGame?.let { game ->
                val derived = GameState.computeDerived(
                    puzzle = game.puzzle,
                    solution = game.solution,
                    board = game.board,
                    autoCheckMistakes = newSettings.autoCheckMistakes
                )
                game.copy(
                    conflictingCells = derived.conflictingCells,
                    wrongCells = derived.wrongCells,
                    digitCounts = derived.digitCounts,
                    filledCount = derived.filledCount
                )
            }
            state.copy(
                settings = newSettings,
                activeGame = updatedActive
            )
        }
    }

    fun resetStats() {
        val empty = SudokuStats()
        repo.saveStats(empty)
        repo.saveMatchHistory(emptyList())
        _uiState.update { state ->
            state.copy(
                stats = empty,
                matchHistory = emptyList(),
                isDailyCompletedToday = false,
                backupMessage = "统计与历史对战记录已清空"
            )
        }
        triggerAutoBackupAsync()
    }

    fun suggestedBackupFileName(): String = backupManager.suggestedBackupFileName()

    fun buildCurrentBackupBundle(): BackupBundle {
        val state = _uiState.value
        val saved = state.activeGame?.takeIf { !it.isCompleted }?.toSavedGameState()
            ?: state.savedGamePreview
        return BackupBundle(
            schemaVersion = BackupBundle.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = System.currentTimeMillis(),
            appVersion = "1.0.0",
            stats = state.stats,
            matchHistory = state.matchHistory,
            settings = state.settings,
            savedGame = saved
        )
    }

    fun exportBackupToUri(uri: Uri) {
        if (_uiState.value.isBackupBusy) return
        val bundle = buildCurrentBackupBundle()
        _uiState.update { it.copy(isBackupBusy = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                backupManager.writeBackupToUri(uri, bundle)
            }
            _uiState.update { state ->
                state.copy(
                    isBackupBusy = false,
                    backupMessage = if (result.isSuccess) {
                        "备份文件已导出，卸载重装或换机后可随时恢复"
                    } else {
                        "导出备份失败：${result.exceptionOrNull()?.message ?: "未知错误"}"
                    }
                )
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        if (_uiState.value.isBackupBusy) return
        _uiState.update { it.copy(isBackupBusy = true) }
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                backupManager.readBackupFromUri(uri)
            }
            _uiState.update { state ->
                when (parsed) {
                    is BackupParseResult.Success -> state.copy(
                        isBackupBusy = false,
                        pendingRestoreBundle = parsed.bundle
                    )
                    is BackupParseResult.Error -> state.copy(
                        isBackupBusy = false,
                        backupMessage = parsed.message
                    )
                }
            }
        }
    }

    fun prepareShareBackupFile(onReady: (Uri) -> Unit) {
        if (_uiState.value.isBackupBusy) return
        val bundle = buildCurrentBackupBundle()
        _uiState.update { it.copy(isBackupBusy = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                backupManager.createShareableBackupUri(bundle)
            }
            _uiState.update { state ->
                if (result.isSuccess) {
                    state.copy(isBackupBusy = false)
                } else {
                    state.copy(
                        isBackupBusy = false,
                        backupMessage = "生成分享备份失败：${result.exceptionOrNull()?.message ?: "未知错误"}"
                    )
                }
            }
            result.getOrNull()?.let(onReady)
        }
    }

    fun generateTransferCode(): String {
        return BackupCodec.encodeTransferCode(buildCurrentBackupBundle())
    }

    fun notifyMessage(message: String) {
        _uiState.update { it.copy(backupMessage = message) }
    }

    fun previewTransferCode(rawCode: String) {
        val parsed = BackupCodec.decodeTransferCode(rawCode)
        _uiState.update { state ->
            when (parsed) {
                is BackupParseResult.Success -> state.copy(pendingRestoreBundle = parsed.bundle)
                is BackupParseResult.Error -> state.copy(backupMessage = parsed.message)
            }
        }
    }

    fun confirmRestore(mode: RestoreMode) {
        val incoming = _uiState.value.pendingRestoreBundle ?: return
        val target = when (mode) {
            RestoreMode.MERGE -> BackupCodec.mergeBundles(buildCurrentBackupBundle(), incoming)
            RestoreMode.OVERWRITE -> incoming
        }

        repo.saveStats(target.stats)
        repo.saveMatchHistory(target.matchHistory)
        repo.saveSettings(target.settings)
        if (target.savedGame != null) {
            repo.saveGame(target.savedGame)
        } else {
            repo.clearSavedGame()
        }

        _uiState.update { state ->
            val nextActive = if (mode == RestoreMode.OVERWRITE && state.destination != AppDestination.GAME) {
                null
            } else {
                state.activeGame
            }
            state.copy(
                activeGame = nextActive,
                savedGamePreview = target.savedGame,
                stats = target.stats,
                matchHistory = target.matchHistory,
                settings = target.settings,
                isDailyCompletedToday = target.stats.completedDailyDates.contains(state.todayDateKey),
                pendingRestoreBundle = null,
                backupMessage = if (mode == RestoreMode.MERGE) {
                    "已通过智能合并恢复对战数据（历史记录 ${target.matchHistory.size} 条）"
                } else {
                    "已完全覆盖恢复对战数据（历史记录 ${target.matchHistory.size} 条）"
                }
            )
        }
        triggerAutoBackupAsync(force = true)
    }

    fun cancelPendingRestore() {
        _uiState.update { it.copy(pendingRestoreBundle = null) }
    }

    fun triggerManualAutoBackup() {
        triggerAutoBackupAsync(force = true, notifyResult = true)
    }

    fun clearBackupMessage() {
        _uiState.update { it.copy(backupMessage = null) }
    }

    private fun triggerAutoBackupAsync(force: Boolean = false, notifyResult: Boolean = false) {
        val state = _uiState.value
        if (!force && !state.settings.autoBackupToDownloads) return
        val bundle = buildCurrentBackupBundle()
        viewModelScope.launch(Dispatchers.IO) {
            autoBackupMutex.withLock {
                val existingUri = repo.loadAutoBackupUri()
                val result = backupManager.syncAutoBackupToDownloads(bundle, existingUri)
                if (result.isSuccess) {
                    val uri = result.getOrNull()
                    if (uri != null) {
                        repo.saveAutoBackupUri(uri)
                        val now = System.currentTimeMillis()
                        repo.saveLastAutoBackupEpochMs(now)
                        _uiState.update { current ->
                            current.copy(
                                lastAutoBackupEpochMs = now,
                                backupMessage = if (notifyResult) {
                                    "已同步至 ${BackupStorageManager.AUTO_BACKUP_DISPLAY_PATH}"
                                } else {
                                    current.backupMessage
                                }
                            )
                        }
                    } else if (notifyResult) {
                        _uiState.update {
                            it.copy(backupMessage = "当前系统版本请使用「导出备份文件」保存副本")
                        }
                    }
                } else if (notifyResult) {
                    _uiState.update {
                        it.copy(backupMessage = "同步自动备份失败：${result.exceptionOrNull()?.message ?: "未知错误"}")
                    }
                }
            }
        }
    }

    private fun recordFailedGameIfNeeded(gameOrSaved: Any?) {
        val record = when (gameOrSaved) {
            is GameState -> {
                if (!gameOrSaved.isFailed) return
                MatchRecord(
                    id = UUID.randomUUID().toString(),
                    finishedAtEpochMs = System.currentTimeMillis(),
                    difficulty = gameOrSaved.difficulty,
                    isDaily = gameOrSaved.isDaily,
                    dailyDateKey = gameOrSaved.dailyDateKey,
                    elapsedSeconds = gameOrSaved.elapsedSeconds,
                    mistakes = gameOrSaved.mistakes,
                    hintsUsed = gameOrSaved.hintsUsed,
                    outcome = MatchOutcome.FAILED
                )
            }
            is SavedGameState -> {
                if (!gameOrSaved.isFailed) return
                MatchRecord(
                    id = UUID.randomUUID().toString(),
                    finishedAtEpochMs = System.currentTimeMillis(),
                    difficulty = gameOrSaved.difficulty,
                    isDaily = gameOrSaved.isDaily,
                    dailyDateKey = gameOrSaved.dailyDateKey,
                    elapsedSeconds = gameOrSaved.elapsedSeconds,
                    mistakes = gameOrSaved.mistakes,
                    hintsUsed = gameOrSaved.hintsUsed,
                    outcome = MatchOutcome.FAILED
                )
            }
            else -> return
        }
        val updatedHistory = (listOf(record) + _uiState.value.matchHistory)
            .distinctBy { it.id }
            .sortedByDescending { it.finishedAtEpochMs }
            .take(BackupBundle.MAX_MATCH_HISTORY)
        repo.saveMatchHistory(updatedHistory)
        _uiState.update { it.copy(matchHistory = updatedHistory) }
    }

    private fun commitActiveGame(game: GameState) {
        val saved = game.toSavedGameState()
        repo.saveGame(saved)
        _uiState.update {
            it.copy(
                activeGame = game,
                savedGamePreview = saved
            )
        }
    }

    private fun handleWin(completedGame: GameState) {
        stopTimer()
        repo.clearSavedGame()

        val prevStats = _uiState.value.stats
        val diff = completedGame.difficulty
        val oldDiffStats = prevStats.statsFor(diff)
        val isNewBest = oldDiffStats.bestTimeSeconds == null ||
            completedGame.elapsedSeconds < oldDiffStats.bestTimeSeconds
        val isPerfect = completedGame.mistakes == 0 && completedGame.hintsUsed == 0
        val newStreak = oldDiffStats.currentStreak + 1
        val newDiffStats = oldDiffStats.copy(
            gamesWon = oldDiffStats.gamesWon + 1,
            perfectWins = oldDiffStats.perfectWins + if (isPerfect) 1 else 0,
            bestTimeSeconds = if (isNewBest) completedGame.elapsedSeconds else oldDiffStats.bestTimeSeconds,
            totalWinTimeSeconds = oldDiffStats.totalWinTimeSeconds + completedGame.elapsedSeconds,
            currentStreak = newStreak,
            bestStreak = maxOf(oldDiffStats.bestStreak, newStreak)
        )
        val newMap = prevStats.byDifficulty.toMutableMap().apply { put(diff, newDiffStats) }
        val newDailyDates = if (completedGame.isDaily && !completedGame.dailyDateKey.isNullOrBlank()) {
            prevStats.completedDailyDates + completedGame.dailyDateKey
        } else {
            prevStats.completedDailyDates
        }
        val newStats = SudokuStats(byDifficulty = newMap, completedDailyDates = newDailyDates)
        repo.saveStats(newStats)

        val matchRecord = MatchRecord(
            id = UUID.randomUUID().toString(),
            finishedAtEpochMs = System.currentTimeMillis(),
            difficulty = diff,
            isDaily = completedGame.isDaily,
            dailyDateKey = completedGame.dailyDateKey,
            elapsedSeconds = completedGame.elapsedSeconds,
            mistakes = completedGame.mistakes,
            hintsUsed = completedGame.hintsUsed,
            outcome = if (isPerfect) MatchOutcome.PERFECT else MatchOutcome.WON
        )
        val updatedHistory = (listOf(matchRecord) + _uiState.value.matchHistory)
            .distinctBy { it.id }
            .sortedByDescending { it.finishedAtEpochMs }
            .take(BackupBundle.MAX_MATCH_HISTORY)
        repo.saveMatchHistory(updatedHistory)

        val finalGame = completedGame.copy(isNewBestTime = isNewBest)
        _uiState.update { state ->
            state.copy(
                activeGame = finalGame,
                savedGamePreview = null,
                stats = newStats,
                matchHistory = updatedHistory,
                isDailyCompletedToday = newDailyDates.contains(state.todayDateKey)
            )
        }
        triggerAutoBackupAsync()
    }

    private fun recordGameStarted(stats: SudokuStats, difficulty: Difficulty): SudokuStats {
        val current = stats.statsFor(difficulty)
        val updated = current.copy(gamesStarted = current.gamesStarted + 1)
        val newMap = stats.byDifficulty.toMutableMap().apply { put(difficulty, updated) }
        return stats.copy(byDifficulty = newMap)
    }

    private fun pushUndo(stack: List<UndoSnapshot>, snapshot: UndoSnapshot): List<UndoSnapshot> {
        val maxUndo = 150
        return if (stack.size >= maxUndo) {
            stack.drop(1) + snapshot
        } else {
            stack + snapshot
        }
    }

    private fun startTimerIfActive() {
        stopTimer()
        timerJob = viewModelScope.launch {
            var tickCounter = 0
            while (true) {
                delay(1000L)
                val state = _uiState.value
                val game = state.activeGame ?: break
                if (state.destination != AppDestination.GAME ||
                    game.isPaused ||
                    game.isCompleted ||
                    game.isFailed
                ) {
                    break
                }
                val incremented = game.copy(elapsedSeconds = game.elapsedSeconds + 1L)
                tickCounter++
                if (tickCounter % 10 == 0) {
                    val saved = incremented.toSavedGameState()
                    repo.saveGame(saved)
                    _uiState.update { it.copy(activeGame = incremented, savedGamePreview = saved) }
                } else {
                    _uiState.update { it.copy(activeGame = incremented) }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopTimer()
    }
}
