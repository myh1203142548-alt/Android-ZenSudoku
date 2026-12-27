package com.zensudoku.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zensudoku.app.ui.components.BackupTransferSheet
import com.zensudoku.app.ui.components.RestorePreviewDialog
import com.zensudoku.app.ui.components.TransferCodeDialog
import com.zensudoku.app.ui.screens.GameScreen
import com.zensudoku.app.ui.screens.HomeScreen
import com.zensudoku.app.ui.screens.SettingsScreen
import com.zensudoku.app.ui.screens.StatsScreen
import com.zensudoku.app.ui.theme.LocalSudokuColors
import com.zensudoku.app.ui.theme.ZenSudokuTheme
import com.zensudoku.app.viewmodel.AppDestination
import com.zensudoku.app.viewmodel.SudokuViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: SudokuViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZenSudokuApp(viewModel = viewModel)
        }
    }
}

@Composable
fun ZenSudokuApp(viewModel: SudokuViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showBackupSheet by remember { mutableStateOf(false) }
    var showTransferCodeDialog by remember { mutableStateOf(false) }
    var transferExportCode by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(uri)
        }
    }

    val onExportBackup: () -> Unit = {
        exportLauncher.launch(viewModel.suggestedBackupFileName())
    }

    val onImportBackup: () -> Unit = {
        importLauncher.launch(arrayOf("*/*"))
    }

    val onShareBackup: () -> Unit = {
        viewModel.prepareShareBackupFile { uri ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "静心数独对战数据备份")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "分享对战数据备份给新手机")
            runCatching { context.startActivity(chooser) }
                .onFailure { viewModel.notifyMessage("未找到可分享的应用，可改用导出文件或备份码") }
        }
    }

    val onOpenTransferCode: () -> Unit = {
        transferExportCode = viewModel.generateTransferCode()
        showTransferCodeDialog = true
    }

    LaunchedEffect(state.backupMessage) {
        val msg = state.backupMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBackupMessage()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppPaused()
                Lifecycle.Event.ON_RESUME -> viewModel.refreshTodayDateIfNeeded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ZenSudokuTheme(appTheme = state.settings.theme) {
        val colors = LocalSudokuColors.current
        val showBottomBar = state.destination != AppDestination.GAME

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = colors.surface) {
                        val navItems = listOf(
                            Triple(AppDestination.HOME, "首页", Icons.Rounded.GridOn),
                            Triple(AppDestination.STATS, "统计", Icons.Rounded.BarChart),
                            Triple(AppDestination.SETTINGS, "设置", Icons.Rounded.Settings)
                        )
                        for ((dest, label, icon) in navItems) {
                            val selected = state.destination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.accent,
                                    selectedTextColor = colors.accent,
                                    indicatorColor = colors.accentSoft,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (state.destination) {
                    AppDestination.HOME -> HomeScreen(
                        state = state,
                        onResumeSavedGame = viewModel::resumeSavedGame,
                        onStartDailyChallenge = viewModel::startDailyChallenge,
                        onStartDifficulty = viewModel::startNewGame,
                        onOpenBackupSheet = { showBackupSheet = true }
                    )

                    AppDestination.GAME -> {
                        val activeGame = state.activeGame
                        if (activeGame != null) {
                            GameScreen(
                                state = state,
                                game = activeGame,
                                onBack = viewModel::navigateBackFromGame,
                                onSelectCell = viewModel::selectCell,
                                onInputDigit = viewModel::inputDigit,
                                onErase = viewModel::eraseSelectedCell,
                                onUndo = viewModel::undo,
                                onToggleNotes = viewModel::toggleNotesMode,
                                onHint = viewModel::requestHint,
                                onDismissHint = viewModel::dismissHint,
                                onAutoFillNotes = viewModel::autoFillAllNotes,
                                onClearAllNotes = viewModel::clearAllNotes,
                                onRestart = viewModel::restartCurrentGame,
                                onNewGameDifficulty = viewModel::startNewGame,
                                onTogglePause = viewModel::togglePause,
                                onContinueAfterFailure = viewModel::continueAfterFailure
                            )
                        } else {
                            HomeScreen(
                                state = state,
                                onResumeSavedGame = viewModel::resumeSavedGame,
                                onStartDailyChallenge = viewModel::startDailyChallenge,
                                onStartDifficulty = viewModel::startNewGame,
                                onOpenBackupSheet = { showBackupSheet = true }
                            )
                        }
                    }

                    AppDestination.STATS -> StatsScreen(
                        stats = state.stats,
                        matchHistory = state.matchHistory,
                        onOpenBackupSheet = { showBackupSheet = true },
                        onResetStats = viewModel::resetStats
                    )

                    AppDestination.SETTINGS -> SettingsScreen(
                        settings = state.settings,
                        stats = state.stats,
                        matchHistoryCount = state.matchHistory.size,
                        lastAutoBackupEpochMs = state.lastAutoBackupEpochMs,
                        isBackupBusy = state.isBackupBusy,
                        onUpdateSettings = viewModel::updateSettings,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup,
                        onShareBackup = onShareBackup,
                        onOpenTransferCode = onOpenTransferCode,
                        onSyncAutoBackup = viewModel::triggerManualAutoBackup
                    )
                }
            }
        }

        if (showBackupSheet) {
            BackupTransferSheet(
                stats = state.stats,
                matchHistoryCount = state.matchHistory.size,
                lastAutoBackupEpochMs = state.lastAutoBackupEpochMs,
                autoBackupEnabled = state.settings.autoBackupToDownloads,
                isBusy = state.isBackupBusy,
                onToggleAutoBackup = { enabled ->
                    viewModel.updateSettings { it.copy(autoBackupToDownloads = enabled) }
                },
                onExportFile = onExportBackup,
                onImportFile = onImportBackup,
                onShareFile = onShareBackup,
                onOpenTransferCode = onOpenTransferCode,
                onSyncAutoBackup = viewModel::triggerManualAutoBackup,
                onDismiss = { showBackupSheet = false }
            )
        }

        if (showTransferCodeDialog) {
            TransferCodeDialog(
                initialExportCode = transferExportCode,
                onCopySuccess = {
                    viewModel.notifyMessage("备份码已复制到剪贴板")
                },
                onPreviewCode = { raw ->
                    showTransferCodeDialog = false
                    viewModel.previewTransferCode(raw)
                },
                onDismiss = { showTransferCodeDialog = false }
            )
        }

        val pendingBundle = state.pendingRestoreBundle
        if (pendingBundle != null) {
            RestorePreviewDialog(
                bundle = pendingBundle,
                onConfirm = viewModel::confirmRestore,
                onDismiss = viewModel::cancelPendingRestore
            )
        }
    }
}
