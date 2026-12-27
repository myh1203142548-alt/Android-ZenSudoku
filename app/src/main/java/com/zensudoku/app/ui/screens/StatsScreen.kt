package com.zensudoku.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zensudoku.app.data.MatchOutcome
import com.zensudoku.app.data.MatchRecord
import com.zensudoku.app.data.SudokuStats
import com.zensudoku.app.engine.Difficulty
import com.zensudoku.app.ui.components.formatBackupTimestamp
import com.zensudoku.app.ui.components.formatDuration
import com.zensudoku.app.ui.theme.LocalSudokuColors

@Composable
fun StatsScreen(
    stats: SudokuStats,
    matchHistory: List<MatchRecord>,
    onOpenBackupSheet: () -> Unit,
    onResetStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    var selectedDiff by remember { mutableStateOf<Difficulty?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val activeStats = if (selectedDiff == null) stats.overall() else stats.statsFor(selectedDiff!!)
    val filteredHistory = remember(matchHistory, selectedDiff) {
        val list = if (selectedDiff == null) matchHistory else matchHistory.filter { it.difficulty == selectedDiff }
        list.take(30)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "个人统计",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            OutlinedButton(
                onClick = onOpenBackupSheet,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Backup,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "备份 / 恢复",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
            }
        }

        // Daily challenge summary banner
        Surface(
            shape = RoundedCornerShape(16.dp),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "每日挑战累计完成",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "本地记录永久保存在设备中",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                }
                Text(
                    text = "${stats.completedDailyDates.size} 天",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent
                )
            }
        }

        // Difficulty filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedDiff == null,
                onClick = { selectedDiff = null },
                label = { Text("全部") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.accentSoft,
                    selectedLabelColor = colors.accent
                )
            )
            for (diff in Difficulty.entries) {
                FilterChip(
                    selected = selectedDiff == diff,
                    onClick = { selectedDiff = diff },
                    label = { Text(diff.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accentSoft,
                        selectedLabelColor = colors.accent
                    )
                )
            }
        }

        // Metric cards in 2-column rows
        val metrics = listOf(
            "已开局 / 通关" to "${activeStats.gamesStarted} / ${activeStats.gamesWon}",
            "通关胜率" to "${activeStats.winRatePercent}%",
            "最佳用时" to (activeStats.bestTimeSeconds?.let(::formatDuration) ?: "--:--"),
            "平均用时" to (activeStats.averageTimeSeconds?.let(::formatDuration) ?: "--:--"),
            "当前连胜" to "${activeStats.currentStreak} 局",
            "最长连胜" to "${activeStats.bestStreak} 局",
            "完美通关 (零失误无提示)" to "${activeStats.perfectWins} 局"
        )

        for (i in metrics.indices step 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatMetricCard(
                    title = metrics[i].first,
                    value = metrics[i].second,
                    modifier = Modifier.weight(1f)
                )
                if (i + 1 < metrics.size) {
                    StatMetricCard(
                        title = metrics[i + 1].first,
                        value = metrics[i + 1].second,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Recent match history section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "近期对战记录",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "共 ${filteredHistory.size} 条",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
            }
            if (filteredHistory.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Text(
                        text = "暂无对战记录，完成一局数独后会自动保存在本地并同步至备份。",
                        fontSize = 13.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        filteredHistory.forEachIndexed { idx, record ->
                            if (idx > 0) {
                                HorizontalDivider(color = colors.cardBorder)
                            }
                            MatchHistoryRow(record = record)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        OutlinedButton(
            onClick = { showResetDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.errorText),
            border = BorderStroke(1.dp, colors.errorText.copy(alpha = 0.4f))
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("清空统计数据", fontWeight = FontWeight.SemiBold)
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "确认清空统计？",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "该操作将重置各难度的对局数、最佳用时、连胜与每日挑战完成记录，且无法恢复。",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetStats()
                    }
                ) {
                    Text("确认清空", color = colors.errorText, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatMetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                color = colors.textSecondary
            )
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
        }
    }
}

@Composable
private fun MatchHistoryRow(record: MatchRecord) {
    val colors = LocalSudokuColors.current
    val (badgeBg, badgeColor) = when (record.outcome) {
        MatchOutcome.PERFECT -> colors.successSoft to colors.success
        MatchOutcome.WON -> colors.accentSoft to colors.accent
        MatchOutcome.FAILED -> colors.cellErrorBg to colors.errorText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (record.isDaily) "每日挑战 · ${record.difficulty.label}" else record.difficulty.label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = record.outcome.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "${formatBackupTimestamp(record.finishedAtEpochMs)} · 失误 ${record.mistakes} · 提示 ${record.hintsUsed}",
                fontSize = 11.sp,
                color = colors.textSecondary
            )
        }
        Text(
            text = formatDuration(record.elapsedSeconds),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
    }
}
