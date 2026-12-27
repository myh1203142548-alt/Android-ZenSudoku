package com.zensudoku.app.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zensudoku.app.data.BackupBundle
import com.zensudoku.app.data.BackupStorageManager
import com.zensudoku.app.data.RestoreMode
import com.zensudoku.app.data.SudokuStats
import com.zensudoku.app.ui.theme.LocalSudokuColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBackupTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "未知时间"
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    return fmt.format(Date(epochMs))
}

@Composable
fun BackupActionsCard(
    stats: SudokuStats,
    matchHistoryCount: Int,
    lastAutoBackupEpochMs: Long?,
    autoBackupEnabled: Boolean,
    isBusy: Boolean,
    showAutoBackupToggle: Boolean,
    onToggleAutoBackup: (Boolean) -> Unit,
    onExportFile: () -> Unit,
    onImportFile: () -> Unit,
    onShareFile: () -> Unit,
    onOpenTransferCode: () -> Unit,
    onSyncAutoBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val overall = stats.overall()
    val supportsDownloadsBackup = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Current data summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Backup,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "当前本地对战数据",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = colors.accentSoft
                ) {
                    Text(
                        text = "支持系统换机",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "已开局 ${overall.gamesStarted} · 通关 ${overall.gamesWon} · 历史记录 $matchHistoryCount 条 · 每日挑战 ${stats.completedDailyDates.size} 天",
                fontSize = 12.sp,
                color = colors.textSecondary
            )

            // 2x2 action grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BackupActionButton(
                    icon = Icons.Rounded.FileUpload,
                    label = "导出备份文件",
                    enabled = !isBusy,
                    primary = true,
                    onClick = onExportFile,
                    modifier = Modifier.weight(1f)
                )
                BackupActionButton(
                    icon = Icons.Rounded.FileDownload,
                    label = "从文件恢复",
                    enabled = !isBusy,
                    primary = false,
                    onClick = onImportFile,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BackupActionButton(
                    icon = Icons.Rounded.Share,
                    label = "分享给新手机",
                    enabled = !isBusy,
                    primary = false,
                    onClick = onShareFile,
                    modifier = Modifier.weight(1f)
                )
                BackupActionButton(
                    icon = Icons.Rounded.QrCode2,
                    label = "迁移备份码",
                    enabled = !isBusy,
                    primary = false,
                    onClick = onOpenTransferCode,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = colors.cardBorder)

            // Auto backup mirror status
            if (supportsDownloadsBackup) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showAutoBackupToggle) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Text(
                                    text = "自动镜像备份至下载目录",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "卸载重装不会删除此副本，可随时从文件恢复",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary
                                )
                            }
                            Switch(
                                checked = autoBackupEnabled,
                                onCheckedChange = onToggleAutoBackup,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.onAccent,
                                    checkedTrackColor = colors.accent
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = BackupStorageManager.AUTO_BACKUP_DISPLAY_PATH,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (lastAutoBackupEpochMs != null) {
                                    "上次同步：${formatBackupTimestamp(lastAutoBackupEpochMs)}"
                                } else {
                                    "尚未生成本地镜像备份"
                                },
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = onSyncAutoBackup,
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "立即同步",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "当前 Android 版本建议定期点击「导出备份文件」或复制「迁移备份码」，以便卸载重装或换机后恢复。",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun BackupActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (primary) colors.accentSoft else colors.background,
        border = BorderStroke(
            width = 1.dp,
            color = if (primary) colors.accent.copy(alpha = 0.5f) else colors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (primary) colors.accent else colors.textPrimary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (primary) FontWeight.Bold else FontWeight.Medium,
                color = if (primary) colors.accent else colors.textPrimary,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupTransferSheet(
    stats: SudokuStats,
    matchHistoryCount: Int,
    lastAutoBackupEpochMs: Long?,
    autoBackupEnabled: Boolean,
    isBusy: Boolean,
    onToggleAutoBackup: (Boolean) -> Unit,
    onExportFile: () -> Unit,
    onImportFile: () -> Unit,
    onShareFile: () -> Unit,
    onOpenTransferCode: () -> Unit,
    onSyncAutoBackup: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSudokuColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "对战数据备份与恢复",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = "纯离线保存统计、历史对战记录、设置及未完成对局，支持跨设备迁移。",
                fontSize = 13.sp,
                color = colors.textSecondary
            )
            BackupActionsCard(
                stats = stats,
                matchHistoryCount = matchHistoryCount,
                lastAutoBackupEpochMs = lastAutoBackupEpochMs,
                autoBackupEnabled = autoBackupEnabled,
                isBusy = isBusy,
                showAutoBackupToggle = true,
                onToggleAutoBackup = onToggleAutoBackup,
                onExportFile = {
                    onDismiss()
                    onExportFile()
                },
                onImportFile = {
                    onDismiss()
                    onImportFile()
                },
                onShareFile = {
                    onDismiss()
                    onShareFile()
                },
                onOpenTransferCode = {
                    onDismiss()
                    onOpenTransferCode()
                },
                onSyncAutoBackup = onSyncAutoBackup
            )
        }
    }
}

@Composable
fun TransferCodeDialog(
    initialExportCode: String,
    onCopySuccess: () -> Unit,
    onPreviewCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSudokuColors.current
    val clipboard = LocalClipboardManager.current
    var pasteInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "离线迁移备份码",
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "一、导出当前数据备份码",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.background,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Text(
                        text = initialExportCode,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(initialExportCode))
                        onCopySuccess()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("复制备份码", fontSize = 13.sp, maxLines = 1)
                }

                HorizontalDivider(color = colors.cardBorder)

                Text(
                    text = "二、粘贴备份码恢复",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                OutlinedTextField(
                    value = pasteInput,
                    onValueChange = { pasteInput = it },
                    placeholder = {
                        Text(
                            text = "在此粘贴 ZSBK1:... 备份码或备份 JSON",
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                    maxLines = 5,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.textPrimary
                    )
                )
                Button(
                    onClick = { onPreviewCode(pasteInput) },
                    enabled = pasteInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("读取并预览恢复内容")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun RestorePreviewDialog(
    bundle: BackupBundle,
    onConfirm: (RestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSudokuColors.current
    var selectedMode by remember { mutableStateOf(RestoreMode.MERGE) }
    val overall = bundle.stats.overall()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "确认恢复对战数据",
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.background,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "备份时间：${formatBackupTimestamp(bundle.exportedAtEpochMs)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "累计开局 ${overall.gamesStarted} 局 · 通关 ${overall.gamesWon} 局\n" +
                                "历史记录 ${bundle.matchHistory.size} 条 · 每日挑战 ${bundle.stats.completedDailyDates.size} 天\n" +
                                "包含未完成对局：${if (bundle.savedGame != null) "是（${bundle.savedGame.difficulty.label}）" else "否"}",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.textSecondary
                        )
                    }
                }

                RestoreModeOption(
                    selected = selectedMode == RestoreMode.MERGE,
                    title = "智能合并（推荐）",
                    subtitle = "合并两端历史记录并自动去重，保留最佳用时与最长连胜",
                    onClick = { selectedMode = RestoreMode.MERGE }
                )
                RestoreModeOption(
                    selected = selectedMode == RestoreMode.OVERWRITE,
                    title = "完全覆盖",
                    subtitle = "完整还原为该备份快照（包括设置与未完成对局）",
                    onClick = { selectedMode = RestoreMode.OVERWRITE }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                Text("确认恢复")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = colors.textSecondary)
            }
        }
    )
}

@Composable
private fun RestoreModeOption(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalSudokuColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.accentSoft.copy(alpha = 0.6f) else colors.background,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.accent else colors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = colors.accent)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}
