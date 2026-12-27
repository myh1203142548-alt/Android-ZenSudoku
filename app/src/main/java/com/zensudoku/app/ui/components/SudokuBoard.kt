package com.zensudoku.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zensudoku.app.engine.SudokuSolver
import com.zensudoku.app.ui.theme.LocalSudokuColors
import com.zensudoku.app.viewmodel.GameState

@Composable
fun SudokuBoard(
    game: GameState,
    highlightSameDigits: Boolean,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalSudokuColors.current
    val selected = game.selectedCell
    val selectedRow = selected?.let { SudokuSolver.rowOf(it) }
    val selectedCol = selected?.let { SudokuSolver.colOf(it) }
    val selectedBox = selected?.let { SudokuSolver.boxOfIndex(it) }
    val highlightedDigit = if (highlightSameDigits) game.highlightedDigit else null
    val hintCell = game.activeHint?.cellIndex

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = RoundedCornerShape(14.dp),
        color = colors.boardSurface,
        shadowElevation = 2.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
        ) {
            val cellSizeDp = maxWidth / 9f
            val density = LocalDensity.current
            val mainDigitSp = with(density) { (cellSizeDp * 0.56f).toSp() }
            val noteDigitSp = with(density) { (cellSizeDp * 0.24f).toSp() }

            Column(modifier = Modifier.fillMaxSize()) {
                for (r in 0 until 9) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        for (c in 0 until 9) {
                            val index = SudokuSolver.indexOf(r, c)
                            val value = game.board[index]
                            val isGiven = game.puzzle[index] != 0
                            val isSelected = selected == index
                            val isHintTarget = hintCell == index
                            val isPeer = selected != null && !isSelected && (
                                r == selectedRow ||
                                    c == selectedCol ||
                                    SudokuSolver.boxOf(r, c) == selectedBox
                                )
                            val isSameDigit = highlightedDigit != null &&
                                value == highlightedDigit &&
                                !isSelected
                            val isError = index in game.wrongCells || index in game.conflictingCells

                            val cellBg = when {
                                isError && isSelected -> colors.cellErrorBg
                                isSelected -> colors.cellSelected
                                isHintTarget -> colors.cellHint
                                isError -> colors.cellErrorBg
                                isSameDigit -> colors.cellSameDigit
                                isPeer -> colors.cellPeer
                                else -> Color.Transparent
                            }

                            val textColor = when {
                                isError && !isGiven -> colors.errorText
                                isGiven -> colors.givenText
                                else -> colors.userText
                            }

                            val cellDescription = buildString {
                                append("第${r + 1}行第${c + 1}列")
                                if (value != 0) {
                                    append("，数字$value")
                                    if (isGiven) append("，预设")
                                } else {
                                    append("，空白")
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(cellBg)
                                    .semantics { contentDescription = cellDescription }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onCellClick(index) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (value != 0) {
                                    Text(
                                        text = value.toString(),
                                        color = textColor,
                                        fontSize = mainDigitSp,
                                        fontWeight = if (isGiven) FontWeight.Bold else FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    val noteMask = game.notes[index]
                                    if (noteMask != 0) {
                                        NotesMiniGrid(
                                            noteMask = noteMask,
                                            highlightedDigit = highlightedDigit,
                                            noteSp = noteDigitSp,
                                            normalColor = colors.noteText,
                                            highlightColor = colors.noteHighlightText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Crisp grid lines + selection / hint outline drawn on top
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cellW = w / 9f
                val cellH = h / 9f
                val thinStroke = 0.85.dp.toPx()
                val boldStroke = 2.1.dp.toPx()

                for (i in 1 until 9) {
                    val isBoxLine = i % 3 == 0
                    val strokeW = if (isBoxLine) boldStroke else thinStroke
                    val lineColor = if (isBoxLine) colors.gridBold else colors.gridThin

                    val x = cellW * i
                    drawLine(
                        color = lineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = strokeW
                    )
                    val y = cellH * i
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = strokeW
                    )
                }

                // Outer frame
                val halfOuter = boldStroke / 2f
                drawRoundRect(
                    color = colors.gridBold,
                    topLeft = Offset(halfOuter, halfOuter),
                    size = Size(w - boldStroke, h - boldStroke),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = boldStroke)
                )

                // Hint cell highlight frame
                if (hintCell != null && hintCell != selected) {
                    val hr = SudokuSolver.rowOf(hintCell)
                    val hc = SudokuSolver.colOf(hintCell)
                    val inset = 1.5.dp.toPx()
                    drawRect(
                        color = colors.cellHintBorder,
                        topLeft = Offset(hc * cellW + inset, hr * cellH + inset),
                        size = Size(cellW - inset * 2, cellH - inset * 2),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }

                // Selected cell crisp focus border
                if (selected != null) {
                    val sr = SudokuSolver.rowOf(selected)
                    val sc = SudokuSolver.colOf(selected)
                    val inset = 1.2.dp.toPx()
                    drawRect(
                        color = colors.cellSelectedBorder,
                        topLeft = Offset(sc * cellW + inset, sr * cellH + inset),
                        size = Size(cellW - inset * 2, cellH - inset * 2),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesMiniGrid(
    noteMask: Int,
    highlightedDigit: Int?,
    noteSp: androidx.compose.ui.unit.TextUnit,
    normalColor: Color,
    highlightColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(2.dp),
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        for (nr in 0 until 3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (nc in 0 until 3) {
                    val d = nr * 3 + nc + 1
                    val present = (noteMask and (1 shl d)) != 0
                    val isMatched = present && highlightedDigit == d
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (present) {
                            Text(
                                text = d.toString(),
                                fontSize = noteSp,
                                lineHeight = noteSp,
                                fontWeight = if (isMatched) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isMatched) highlightColor else normalColor,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
