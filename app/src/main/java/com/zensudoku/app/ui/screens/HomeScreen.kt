package com.zensudoku.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zensudoku.app.data.SavedGameState
import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.engine.SudokuSolver
import com.zensudoku.app.ui.components.formatDuration
import com.zensudoku.app.ui.theme.LocalSudokuColors
import com.zensudoku.app.viewmodel.MainUiState

@Composable
fun HomeScreen(
    state: MainUiState,
    onResumeSavedGame: () -> Unit,
    onStartDailyChallenge: () -> Unit,
    onStartDifficulty: (Difficulty) -> Unit,
    onOpenBackupSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SudokuEmblem(modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "静心数独",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "专注逻辑推演 · 每一题唯一解",
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = "纯离线运行",
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "纯离线",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent
                        )
                    }
                }
            }

            // Resume card if an unfinished game exists
            val saved = state.savedGamePreview
            if (saved != null && !saved.isFailed) {
                ResumeGameCard(
                    saved = saved,
                    onResume = onResumeSavedGame
                )
            }

            // Daily Challenge card
            DailyChallengeCard(
                dateKey = state.todayDateKey,
                difficulty = state.dailyDifficultyToday,
                isCompleted = state.isDailyCompletedToday,
                totalDailyCompleted = state.stats.completedDailyDates.size,
                onClick = onStartDailyChallenge
            )

            // Quick start difficulty section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "快速开局",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )

                val difficulties = Difficulty.entries
                for (rowIdx in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (colIdx in 0 until 2) {
                            val diff = difficulties[rowIdx * 2 + colIdx]
                            val diffStats = state.stats.statsFor(diff)
                            DifficultyGridCard(
                                difficulty = diff,
                                bestTimeSeconds = diffStats.bestTimeSeconds,
                                gamesWon = diffStats.gamesWon,
                                onClick = { onStartDifficulty(diff) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            val isFreshUser = state.stats.overall().gamesStarted == 0 &&
                state.matchHistory.isEmpty() &&
                state.savedGamePreview == null
            if (isFreshUser) {
                Surface(
                    onClick = onOpenBackupSheet,
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "卸载重装或刚换新手机？",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "从备份文件或备份码恢复对战数据",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = colors.accentSoft
                        ) {
                            Text(
                                text = "恢复数据",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (state.isGenerating) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = colors.background.copy(alpha = 0.78f)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = colors.accent)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "正在本地生成唯一解数独…",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun SudokuEmblem(modifier: Modifier = Modifier) {
    val colors = LocalSudokuColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colors.accent
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = colors.onAccent,
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 1.8.dp.toPx())
            )
            for (i in 1..2) {
                val x = w * i / 3f
                val y = h * i / 3f
                drawLine(
                    color = colors.onAccent.copy(alpha = 0.85f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.3.dp.toPx()
                )
                drawLine(
                    color = colors.onAccent.copy(alpha = 0.85f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.3.dp.toPx()
                )
            }
            drawRect(
                color = colors.onAccent.copy(alpha = 0.35f),
                topLeft = Offset(w / 3f, h / 3f),
                size = Size(w / 3f, h / 3f)
            )
        }
    }
}

@Composable
private fun ResumeGameCard(
    saved: SavedGameState,
    onResume: () -> Unit
) {
    val colors = LocalSudokuColors.current
    val filled = saved.board.count { it in 1..9 }
    val progress = filled.toFloat() / SudokuSolver.BOARD_SIZE.toFloat()

    Surface(
        onClick = onResume,
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.accentSoft
                    ) {
                        Text(
                            text = if (saved.isDaily) "每日挑战 · ${saved.difficulty.label}" else saved.difficulty.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "未完成对局",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                Text(
                    text = formatDuration(saved.elapsedSeconds),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = colors.accent,
                trackColor = colors.surfaceAlt
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "进度 $filled / 81 · 失误 ${saved.mistakes}/${saved.maxMistakes}",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "继续游戏",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyChallengeCard(
    dateKey: String,
    difficulty: Difficulty,
    isCompleted: Boolean,
    totalDailyCompleted: Int,
    onClick: () -> Unit
) {
    val colors = LocalSudokuColors.current

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "每日挑战",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.surfaceAlt
                    ) {
                        Text(
                            text = difficulty.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${formatChineseDate(dateKey)} · 离线确定性题库（已完成 $totalDailyCompleted 天）",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (isCompleted) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.successSoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "已完成",
                            tint = colors.success,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "重玩",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.success
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.accentSoft
                ) {
                    Text(
                        text = "开始挑战",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DifficultyGridCard(
    difficulty: Difficulty,
    bestTimeSeconds: Long?,
    gamesWon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = difficulty.label,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = colors.accentSoft
                ) {
                    Text(
                        text = "${difficulty.targetClues}格",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = difficulty.description,
                fontSize = 12.sp,
                color = colors.textSecondary,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (bestTimeSeconds != null) {
                    "最佳 ${formatDuration(bestTimeSeconds)} · 通关 $gamesWon 局"
                } else {
                    "尚无通关记录"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )
        }
    }
}

private fun formatChineseDate(dateKey: String): String {
    val parts = dateKey.split("-")
    if (parts.size != 3) return dateKey
    val month = parts[1].toIntOrNull() ?: return dateKey
    val day = parts[2].toIntOrNull() ?: return dateKey
    return "${month}月${day}日"
}
