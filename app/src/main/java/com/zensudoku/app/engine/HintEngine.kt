package com.zensudoku.app.engine

enum class HintTechnique {
    CORRECTION,
    NAKED_SINGLE,
    HIDDEN_SINGLE_BOX,
    HIDDEN_SINGLE_ROW,
    HIDDEN_SINGLE_COL,
    SOLUTION_REVEAL
}

data class SudokuHint(
    val cellIndex: Int,
    val digit: Int,
    val technique: HintTechnique,
    val explanation: String,
    val isCorrection: Boolean = false
)

object HintEngine {

    fun findHint(
        puzzle: List<Int>,
        board: List<Int>,
        solution: List<Int>,
        selectedCell: Int?
    ): SudokuHint? {
        if (puzzle.size != SudokuSolver.BOARD_SIZE ||
            board.size != SudokuSolver.BOARD_SIZE ||
            solution.size != SudokuSolver.BOARD_SIZE
        ) {
            return null
        }

        // 1. Check for wrong user-entered cells first (prioritize selectedCell)
        if (selectedCell != null && selectedCell in 0 until SudokuSolver.BOARD_SIZE) {
            if (puzzle[selectedCell] == 0 &&
                board[selectedCell] != 0 &&
                board[selectedCell] != solution[selectedCell]
            ) {
                return buildCorrectionHint(selectedCell, board[selectedCell], solution[selectedCell])
            }
        }
        for (i in 0 until SudokuSolver.BOARD_SIZE) {
            if (puzzle[i] == 0 && board[i] != 0 && board[i] != solution[i]) {
                return buildCorrectionHint(i, board[i], solution[i])
            }
        }

        val boardArray = board.toIntArray()

        // 2. Check if selectedCell (when empty) has a logical single
        if (selectedCell != null && selectedCell in 0 until SudokuSolver.BOARD_SIZE && boardArray[selectedCell] == 0) {
            findNakedSingleAt(boardArray, selectedCell)?.let { return it }
            findHiddenSingleAt(boardArray, selectedCell)?.let { return it }
        }

        // 3. Scan all empty cells for a Naked Single
        for (i in 0 until SudokuSolver.BOARD_SIZE) {
            if (boardArray[i] == 0) {
                findNakedSingleAt(boardArray, i)?.let { return it }
            }
        }

        // 4. Scan all boxes, rows, and columns for a Hidden Single
        findAnyHiddenSingleInBoxes(boardArray)?.let { return it }
        findAnyHiddenSingleInRows(boardArray)?.let { return it }
        findAnyHiddenSingleInCols(boardArray)?.let { return it }

        // 5. Fallback: reveal selected empty cell or MRV empty cell
        val fallbackCell = when {
            selectedCell != null && selectedCell in 0 until SudokuSolver.BOARD_SIZE && boardArray[selectedCell] == 0 -> selectedCell
            else -> findMrvEmptyCell(boardArray)
        } ?: return null

        val answer = solution[fallbackCell]
        return SudokuHint(
            cellIndex = fallbackCell,
            digit = answer,
            technique = HintTechnique.SOLUTION_REVEAL,
            explanation = "${cellLabel(fallbackCell)} 可填入 $answer（根据当前局面的唯一推演结果）。"
        )
    }

    private fun buildCorrectionHint(index: Int, wrongDigit: Int, correctDigit: Int): SudokuHint {
        return SudokuHint(
            cellIndex = index,
            digit = correctDigit,
            technique = HintTechnique.CORRECTION,
            explanation = "${cellLabel(index)} 当前填入的 $wrongDigit 与唯一解冲突，正确数字应为 $correctDigit。",
            isCorrection = true
        )
    }

    private fun findNakedSingleAt(board: IntArray, index: Int): SudokuHint? {
        val mask = SudokuSolver.getCandidatesMask(board, index)
        if (Integer.bitCount(mask) == 1) {
            val digit = Integer.numberOfTrailingZeros(mask)
            return SudokuHint(
                cellIndex = index,
                digit = digit,
                technique = HintTechnique.NAKED_SINGLE,
                explanation = "${cellLabel(index)} 所在行、列与九宫格已排除其余 8 个数字，唯一候选为 $digit（余数法）。"
            )
        }
        return null
    }

    private fun findHiddenSingleAt(board: IntArray, index: Int): SudokuHint? {
        val mask = SudokuSolver.getCandidatesMask(board, index)
        if (mask == 0) return null
        val r = SudokuSolver.rowOf(index)
        val c = SudokuSolver.colOf(index)
        val b = SudokuSolver.boxOf(r, c)

        for (d in 1..9) {
            val bit = 1 shl d
            if ((mask and bit) == 0) continue

            if (isOnlyCandidateInBox(board, b, index, bit)) {
                return SudokuHint(
                    cellIndex = index,
                    digit = d,
                    technique = HintTechnique.HIDDEN_SINGLE_BOX,
                    explanation = "在第 ${b + 1} 宫内，数字 $d 只能填入 ${cellLabel(index)}（宫内摒除法）。"
                )
            }
            if (isOnlyCandidateInRow(board, r, index, bit)) {
                return SudokuHint(
                    cellIndex = index,
                    digit = d,
                    technique = HintTechnique.HIDDEN_SINGLE_ROW,
                    explanation = "在第 ${r + 1} 行内，数字 $d 只能填入 ${cellLabel(index)}（行内摒除法）。"
                )
            }
            if (isOnlyCandidateInCol(board, c, index, bit)) {
                return SudokuHint(
                    cellIndex = index,
                    digit = d,
                    technique = HintTechnique.HIDDEN_SINGLE_COL,
                    explanation = "在第 ${c + 1} 列内，数字 $d 只能填入 ${cellLabel(index)}（列内摒除法）。"
                )
            }
        }
        return null
    }

    private fun isOnlyCandidateInBox(board: IntArray, box: Int, target: Int, bit: Int): Boolean {
        val sr = (box / 3) * 3
        val sc = (box % 3) * 3
        for (dr in 0 until 3) {
            for (dc in 0 until 3) {
                val idx = SudokuSolver.indexOf(sr + dr, sc + dc)
                if (idx != target && board[idx] == 0 && (SudokuSolver.getCandidatesMask(board, idx) and bit) != 0) {
                    return false
                }
            }
        }
        return true
    }

    private fun isOnlyCandidateInRow(board: IntArray, row: Int, target: Int, bit: Int): Boolean {
        for (col in 0 until 9) {
            val idx = SudokuSolver.indexOf(row, col)
            if (idx != target && board[idx] == 0 && (SudokuSolver.getCandidatesMask(board, idx) and bit) != 0) {
                return false
            }
        }
        return true
    }

    private fun isOnlyCandidateInCol(board: IntArray, col: Int, target: Int, bit: Int): Boolean {
        for (row in 0 until 9) {
            val idx = SudokuSolver.indexOf(row, col)
            if (idx != target && board[idx] == 0 && (SudokuSolver.getCandidatesMask(board, idx) and bit) != 0) {
                return false
            }
        }
        return true
    }

    private fun findAnyHiddenSingleInBoxes(board: IntArray): SudokuHint? {
        for (box in 0 until 9) {
            val sr = (box / 3) * 3
            val sc = (box % 3) * 3
            for (d in 1..9) {
                val bit = 1 shl d
                var alreadyPlaced = false
                var candidateCell = -1
                var count = 0
                for (dr in 0 until 3) {
                    for (dc in 0 until 3) {
                        val idx = SudokuSolver.indexOf(sr + dr, sc + dc)
                        if (board[idx] == d) {
                            alreadyPlaced = true
                            break
                        }
                        if (board[idx] == 0 && (SudokuSolver.getCandidatesMask(board, idx) and bit) != 0) {
                            candidateCell = idx
                            count++
                        }
                    }
                    if (alreadyPlaced) break
                }
                if (!alreadyPlaced && count == 1 && candidateCell != -1) {
                    return SudokuHint(
                        cellIndex = candidateCell,
                        digit = d,
                        technique = HintTechnique.HIDDEN_SINGLE_BOX,
                        explanation = "在第 ${box + 1} 宫内，数字 $d 只能填入 ${cellLabel(candidateCell)}（宫内摒除法）。"
                    )
                }
            }
        }
        return null
    }

    private fun findAnyHiddenSingleInRows(board: IntArray): SudokuHint? {
        for (row in 0 until 9) {
            for (d in 1..9) {
                val bit = 1 shl d
                var alreadyPlaced = false
                var candidateCell = -1
                var count = 0
                for (col in 0 until 9) {
                    val idx = SudokuSolver.indexOf(row, col)
                    if (board[idx] == d) {
                        alreadyPlaced = true
                        break
                    }
                    if (board[idx] == 0 && (SudokuSolver.getCandidatesMask(board, idx) and bit) != 0) {
                        candidateCell = idx
                        count++
                    }
                }
                if (!alreadyPlaced && count == 1 && candidateCell != -1) {
                    return SudokuHint(
                        cellIndex = candidateCell,
                        digit = d,
                        technique = HintTechnique.HIDDEN_SINGLE_ROW,
                        explanation = "在第 ${row + 1} 行内，数字 $d 只能填入 ${cellLabel(candidateCell)}（行内摒除法）。"
                    )
                }
            }
        }
        return null
    }

    private fun findAnyHiddenSingleInCols(board: IntArray): SudokuHint? {
        for (col in 0 until 9) {
            for (d in 1..9) {
                val bit = 1 shl d
                var alreadyPlaced = false
                var candidateCell = -1
                var count = 0
                for (row in 0 until 9) {
                    val idx = SudokuSolver.indexOf(row, col)
                    if (board[idx] == d) {
                        alreadyPlaced = true
                        break
                    }
                    if (board[idx] == 0 && (SudokuSolver.getCandidatesMask(board, idx) and bit) != 0) {
                        candidateCell = idx
                        count++
                    }
                }
                if (!alreadyPlaced && count == 1 && candidateCell != -1) {
                    return SudokuHint(
                        cellIndex = candidateCell,
                        digit = d,
                        technique = HintTechnique.HIDDEN_SINGLE_COL,
                        explanation = "在第 ${col + 1} 列内，数字 $d 只能填入 ${cellLabel(candidateCell)}（列内摒除法）。"
                    )
                }
            }
        }
        return null
    }

    private fun findMrvEmptyCell(board: IntArray): Int? {
        var bestCell: Int? = null
        var bestCount = 10
        for (i in 0 until SudokuSolver.BOARD_SIZE) {
            if (board[i] != 0) continue
            val count = Integer.bitCount(SudokuSolver.getCandidatesMask(board, i))
            if (count in 1 until bestCount) {
                bestCount = count
                bestCell = i
            } else if (bestCell == null) {
                bestCell = i
            }
        }
        return bestCell
    }

    private fun cellLabel(index: Int): String {
        val r = SudokuSolver.rowOf(index) + 1
        val c = SudokuSolver.colOf(index) + 1
        return "第 $r 行第 $c 列"
    }
}
