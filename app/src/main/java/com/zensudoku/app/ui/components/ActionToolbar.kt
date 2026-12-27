package com.zensudoku.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zensudoku.app.ui.theme.LocalSudokuColors

@Composable
fun ActionToolbar(
    canUndo: Boolean,
    undoCount: Int,
    isNotesMode: Boolean,
    hapticEnabled: Boolean,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onToggleNotes: () -> Unit,
    onHint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val haptic = LocalHapticFeedback.current

    fun performTap(action: () -> Unit) {
        if (hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        action()
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ToolbarActionButton(
            icon = Icons.AutoMirrored.Rounded.Undo,
            label = if (undoCount > 0) "撤销($undoCount)" else "撤销",
            enabled = canUndo,
            active = false,
            badgeText = null,
            onClick = { performTap(onUndo) },
            modifier = Modifier.weight(1f)
        )
        ToolbarActionButton(
            icon = Icons.AutoMirrored.Rounded.Backspace,
            label = "擦除",
            enabled = true,
            active = false,
            badgeText = null,
            onClick = { performTap(onErase) },
            modifier = Modifier.weight(1f)
        )
        ToolbarActionButton(
            icon = Icons.Rounded.Edit,
            label = "笔记",
            enabled = true,
            active = isNotesMode,
            badgeText = if (isNotesMode) "开" else "关",
            onClick = { performTap(onToggleNotes) },
            modifier = Modifier.weight(1f)
        )
        ToolbarActionButton(
            icon = Icons.Rounded.Lightbulb,
            label = "提示",
            enabled = true,
            active = false,
            badgeText = null,
            onClick = { performTap(onHint) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ToolbarActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    active: Boolean,
    badgeText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val bgColor = when {
        active -> colors.accentSoft
        else -> colors.surface
    }
    val contentColor = when {
        !enabled -> colors.textSecondary.copy(alpha = 0.42f)
        active -> colors.accent
        else -> colors.textPrimary
    }
    val borderColor = if (active) colors.accent else colors.cardBorder

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (active) 1.4.dp else 1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1
                )
            }
            if (badgeText != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 6.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = if (active) colors.accent else colors.surfaceAlt
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) colors.onAccent else colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NumberPad(
    digitCounts: List<Int>,
    showRemainingCounts: Boolean,
    isNotesMode: Boolean,
    hapticEnabled: Boolean,
    onDigitClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (digit in 1..9) {
            val count = digitCounts.getOrElse(digit) { 0 }
            val remaining = (9 - count).coerceAtLeast(0)
            val isCompleted = remaining == 0 && !isNotesMode

            Surface(
                onClick = {
                    if (hapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onDigitClick(digit)
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = when {
                    isCompleted -> colors.surfaceAlt.copy(alpha = 0.65f)
                    isNotesMode -> colors.accentSoft.copy(alpha = 0.55f)
                    else -> colors.surface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        isCompleted -> colors.cardBorder.copy(alpha = 0.5f)
                        isNotesMode -> colors.accent.copy(alpha = 0.45f)
                        else -> colors.cardBorder
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(PaddingValues(vertical = 10.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = digit.toString(),
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isCompleted -> colors.textSecondary.copy(alpha = 0.45f)
                            isNotesMode -> colors.accent
                            else -> colors.textPrimary
                        }
                    )
                    if (showRemainingCounts) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = if (remaining == 0) "✓" else remaining.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (remaining == 0) {
                                colors.success
                            } else {
                                colors.textSecondary
                            }
                        )
                    }
                }
            }
        }
    }
}
