package com.zensudoku.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zensudoku.app.data.UserSettings
import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.SudokuSolver
import com.zensudoku.app.ui.components.ActionToolbar
import com.zensudoku.app.ui.components.DifficultySheet
import com.zensudoku.app.ui.components.NumberPad
import com.zensudoku.app.ui.components.SudokuBoard
import com.zensudoku.app.ui.components.formatDuration
import com.zensudoku.app.ui.theme.LocalSudokuColors
import com.zensudoku.app.viewmodel.GameState
import com.zensudoku.app.viewmodel.MainUiState

@Composable
fun GameScreen(
    state: MainUiState,
    game: GameState,
    onBack: () -> Unit,
    onSelectCell: (Int) -> Unit,
    onInputDigit: (Int) -> Unit,
    onErase: () -> Unit,
    onUndo: () -> Unit,
    onToggleNotes: () -> Unit,
    onHint: () -> Unit,
    onDismissHint: () -> Unit,
    onAutoFillNotes: () -> Unit,
    onClearAllNotes: () -> Unit,
    onRestart: () -> Unit,
    onNewGameDifficulty: (Difficulty) -> Unit,
    onTogglePause: () -> Unit,
    onContinueAfterFailure: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val settings: UserSettings = state.settings
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDifficultySheet by remember { mutableStateOf(false) }

    BackHandler {
        onBack()
    }

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        val window = (view.context as? Activity)?.window
        if (settings.keepScreenOn && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回首页",
                    tint = colors.textPrimary
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (game.isDaily) "每日挑战" else "经典数独",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "${game.difficulty.label} · ${game.filledCount}/${SudokuSolver.BOARD_SIZE}",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
            }
            Box {
                IconButton(onClick = { showOverflowMenu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "更多操作",
                        tint = colors.textPrimary
                    )
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("自动填充候选数") },
                        onClick = {
                            showOverflowMenu = false
                            onAutoFillNotes()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("清空所有笔记") },
                        onClick = {
                            showOverflowMenu = false
                            onClearAllNotes()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("重新开始本局") },
                        onClick = {
                            showOverflowMenu = false
                            onRestart()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("新开一局") },
                        onClick = {
                            showOverflowMenu = false
                            showDifficultySheet = true
                        }
                    )
                }
            }
        }

        // Status strip: mistakes, hints, and tappable timer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val mistakeText = if (settings.mistakeLimitEnabled) {
                    "失误 ${game.mistakes}/${game.maxMistakes}"
                } else {
                    "失误 ${game.mistakes}"
                }
                Text(
                    text = mistakeText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (game.mistakes > 0) colors.errorText else colors.textSecondary
                )
                Text(
                    text = "提示 ${game.hintsUsed}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary
                )
            }

            Surface(
                onClick = onTogglePause,
                shape = RoundedCornerShape(10.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDuration(game.elapsedSeconds),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (game.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (game.isPaused) "继续计时" else "暂停计时",
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Collapsible Hint Explanation banner
        AnimatedVisibility(
            visible = game.activeHint != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val hint = game.activeHint
            if (hint != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cellHint,
                    border = BorderStroke(1.dp, colors.cellHintBorder.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = colors.cellHintBorder,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = hint.explanation,
                            fontSize = 12.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissHint,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭提示",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Board + anti-peek Pause overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            SudokuBoard(
                game = game,
                highlightSameDigits = settings.highlightSameDigits,
                onCellClick = onSelectCell,
                modifier = Modifier.fillMaxSize()
            )

            if (game.isPaused && !game.isCompleted && !game.isFailed) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.5.dp, colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "游戏已暂停",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "已用时 ${formatDuration(game.elapsedSeconds)}",
                            fontSize = 14.sp,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onTogglePause,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "继续游戏",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = onRestart,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("重新开始")
                            }
                            OutlinedButton(
                                onClick = onBack,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("返回首页")
                            }
                        }
                    }
                }
            }
        }

        // Action toolbar + Number pad
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionToolbar(
                canUndo = game.undoStack.isNotEmpty(),
                undoCount = game.undoStack.size,
                isNotesMode = game.isNotesMode,
                hapticEnabled = settings.hapticFeedback,
                onUndo = onUndo,
                onErase = onErase,
                onToggleNotes = onToggleNotes,
                onHint = onHint
            )

            NumberPad(
                digitCounts = game.digitCounts,
                showRemainingCounts = settings.showRemainingCounts,
                isNotesMode = game.isNotesMode,
                hapticEnabled = settings.hapticFeedback,
                onDigitClick = onInputDigit
            )
        }
    }

    if (showDifficultySheet) {
        DifficultySheet(
            stats = state.stats,
            onSelectDifficulty = { diff ->
                showDifficultySheet = false
                onNewGameDifficulty(diff)
            },
            onDismiss = { showDifficultySheet = false }
        )
    }

    if (game.isCompleted) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = colors.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = colors.warning
                    )
                    Text(
                        text = if (game.isDaily) "今日挑战完成！" else "恭喜通关！",
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (game.isNewBestTime) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.successSoft
                        ) {
                            Text(
                                text = "刷新${game.difficulty.label}难度个人最佳用时！",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.success,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "难度：${game.difficulty.label}\n" +
                            "用时：${formatDuration(game.elapsedSeconds)}\n" +
                            "失误：${game.mistakes} 次\n" +
                            "提示：${game.hintsUsed} 次",
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = colors.textPrimary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onNewGameDifficulty(game.difficulty) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Text("再来一局")
                }
            },
            dismissButton = {
                TextButton(onClick = onBack) {
                    Text("返回首页", color = colors.textSecondary)
                }
            }
        )
    }

    if (game.isFailed) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = colors.surface,
            title = {
                Text(
                    text = "失误次数已达上限",
                    fontWeight = FontWeight.Bold,
                    color = colors.errorText
                )
            },
            text = {
                Text(
                    text = "本局已累计失误 ${game.mistakes} 次。您可以增加 3 次机会继续完成，或重新开始一局。",
                    fontSize = 14.sp,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Start
                )
            },
            confirmButton = {
                Button(
                    onClick = onContinueAfterFailure,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Text("增加3次机会继续")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onRestart) {
                        Text("重新本局", color = colors.textSecondary)
                    }
                    TextButton(onClick = { showDifficultySheet = true }) {
                        Text("新开一局", color = colors.textSecondary)
                    }
                }
            }
        )
    }
}
