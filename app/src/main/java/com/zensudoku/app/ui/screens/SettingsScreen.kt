package com.zensudoku.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zensudoku.app.data.AppTheme
import com.zensudoku.app.data.SudokuStats
import com.zensudoku.app.data.UserSettings
import com.zensudoku.app.ui.components.BackupActionsCard
import com.zensudoku.app.ui.theme.LocalSudokuColors
import com.zensudoku.app.ui.theme.paletteForTheme

@Composable
fun SettingsScreen(
    settings: UserSettings,
    stats: SudokuStats,
    matchHistoryCount: Int,
    lastAutoBackupEpochMs: Long?,
    isBackupBusy: Boolean,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onShareBackup: () -> Unit,
    onOpenTransferCode: () -> Unit,
    onSyncAutoBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "游戏设置",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )

        // Visual theme picker
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "视觉主题",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (theme in AppTheme.entries) {
                    ThemeOptionCard(
                        theme = theme,
                        selected = settings.theme == theme,
                        onClick = { onUpdateSettings { it.copy(theme = theme) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Backup & device migration
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "对战数据备份与换机迁移",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary
            )
            BackupActionsCard(
                stats = stats,
                matchHistoryCount = matchHistoryCount,
                lastAutoBackupEpochMs = lastAutoBackupEpochMs,
                autoBackupEnabled = settings.autoBackupToDownloads,
                isBusy = isBackupBusy,
                showAutoBackupToggle = true,
                onToggleAutoBackup = { enabled ->
                    onUpdateSettings { it.copy(autoBackupToDownloads = enabled) }
                },
                onExportFile = onExportBackup,
                onImportFile = onImportBackup,
                onShareFile = onShareBackup,
                onOpenTransferCode = onOpenTransferCode,
                onSyncAutoBackup = onSyncAutoBackup
            )
        }

        // Gameplay toggles
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "玩法与辅助",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingSwitchRow(
                        title = "自动检查错误",
                        subtitle = "输入非唯一解数字时即时标红提示",
                        checked = settings.autoCheckMistakes,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoCheckMistakes = v) } }
                    )
                    HorizontalDivider(color = colors.cardBorder)
                    SettingSwitchRow(
                        title = "三次失误限制",
                        subtitle = "开启后每局最多允许 3 次错误输入",
                        checked = settings.mistakeLimitEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(mistakeLimitEnabled = v) } }
                    )
                    HorizontalDivider(color = colors.cardBorder)
                    SettingSwitchRow(
                        title = "自动移除同行/列/宫笔记",
                        subtitle = "填入正确数字后自动清除关联格的对应候选",
                        checked = settings.autoRemoveNotes,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoRemoveNotes = v) } }
                    )
                    HorizontalDivider(color = colors.cardBorder)
                    SettingSwitchRow(
                        title = "高亮相同数字",
                        subtitle = "选中格有数字时同步高亮盘面及笔记中的同数字",
                        checked = settings.highlightSameDigits,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(highlightSameDigits = v) } }
                    )
                    HorizontalDivider(color = colors.cardBorder)
                    SettingSwitchRow(
                        title = "数字键盘显示剩余数量",
                        subtitle = "在 1-9 按键下方提示还可填入的格数",
                        checked = settings.showRemainingCounts,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showRemainingCounts = v) } }
                    )
                    HorizontalDivider(color = colors.cardBorder)
                    SettingSwitchRow(
                        title = "按键震动反馈",
                        subtitle = "点击数字键盘与功能按钮时提供轻微触感",
                        checked = settings.hapticFeedback,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hapticFeedback = v) } }
                    )
                    HorizontalDivider(color = colors.cardBorder)
                    SettingSwitchRow(
                        title = "游戏时屏幕常亮",
                        subtitle = "避免深度思考期间设备自动息屏",
                        checked = settings.keepScreenOn,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(keepScreenOn = v) } }
                    )
                }
            }
        }

        // Offline guarantee statement card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "纯离线隐私声明",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "静心数独不申请任何网络与存储读取权限。所有题目生成、唯一解验证与对局进度均在本地离线运行；同时支持系统换机备份、下载目录自动镜像、导出备份文件与离线迁移码，方便卸载重装或换手机时保留全部对战数据。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val preview = paletteForTheme(theme)

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(preview.background)
                )
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(preview.accent)
                )
            }
            Text(
                text = theme.label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) colors.accent else colors.textPrimary
            )
            Text(
                text = theme.subtitle,
                fontSize = 10.sp,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalSudokuColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent
            )
        )
    }
}
