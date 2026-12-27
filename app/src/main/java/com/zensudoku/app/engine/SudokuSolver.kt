package com.zensudoku.app.engine

import kotlin.random.Random

object SudokuSolver {
    const val GRID_SIZE = 9
    const val BOX_SIZE = 3
    const val BOARD_SIZE = 81
    const val ALL_DIGITS_MASK = 0b1111111110 // bits 1..9

    fun rowOf(index: Int): Int = index / GRID_SIZE
    fun colOf(index: Int): Int = index % GRID_SIZE
    fun boxOf(row: Int, col: Int): Int = (row / BOX_SIZE) * BOX_SIZE + (col / BOX_SIZE)
    fun boxOfIndex(index: Int): Int = boxOf(rowOf(index), colOf(index))
    fun indexOf(row: Int, col: Int): Int = row * GRID_SIZE + col

    val PEERS: Array<IntArray> = Array(BOARD_SIZE) { i ->
        val r = rowOf(i)
        val c = colOf(i)
        val b = boxOf(r, c)
        val peers = LinkedHashSet<Int>(20)
        for (k in 0 until GRID_SIZE) {
            val rowIdx = indexOf(r, k)
            if (rowIdx != i) peers.add(rowIdx)
            val colIdx = indexOf(k, c)
            if (colIdx != i) peers.add(colIdx)
        }
        val boxStartRow = (b / BOX_SIZE) * BOX_SIZE
        val boxStartCol = (b % BOX_SIZE) * BOX_SIZE
        for (dr in 0 until BOX_SIZE) {
            for (dc in 0 until BOX_SIZE) {
                val boxIdx = indexOf(boxStartRow + dr, boxStartCol + dc)
                if (boxIdx != i) peers.add(boxIdx)
            }
        }
        peers.toIntArray()
    }

    fun isValidBoard(board: IntArray): Boolean {
        if (board.size != BOARD_SIZE) return false
        val rowMasks = IntArray(GRID_SIZE)
        val colMasks = IntArray(GRID_SIZE)
        val boxMasks = IntArray(GRID_SIZE)
        for (i in 0 until BOARD_SIZE) {
            val v = board[i]
            if (v == 0) continue
            if (v !in 1..9) return false
            val bit = 1 shl v
            val r = rowOf(i)
            val c = colOf(i)
            val b = boxOf(r, c)
            if ((rowMasks[r] and bit) != 0 || (colMasks[c] and bit) != 0 || (boxMasks[b] and bit) != 0) {
                return false
            }
            rowMasks[r] = rowMasks[r] or bit
            colMasks[c] = colMasks[c] or bit
            boxMasks[b] = boxMasks[b] or bit
        }
        return true
    }

    fun isSolved(board: IntArray): Boolean {
        if (board.size != BOARD_SIZE) return false
        for (v in board) {
            if (v !in 1..9) return false
        }
        return isValidBoard(board)
    }

    fun getCandidatesMask(board: IntArray, index: Int): Int {
        if (index !in 0 until BOARD_SIZE || board[index] != 0) return 0
        var used = 0
        for (peer in PEERS[index]) {
            val v = board[peer]
            if (v in 1..9) {
                used = used or (1 shl v)
            }
        }
        return ALL_DIGITS_MASK and used.inv()
    }

    fun findConflictingIndices(board: IntArray): Set<Int> {
        if (board.size != BOARD_SIZE) return emptySet()
        val conflicts = HashSet<Int>()
        for (i in 0 until BOARD_SIZE) {
            val v = board[i]
            if (v !in 1..9) continue
            for (peer in PEERS[i]) {
                if (board[peer] == v) {
                    conflicts.add(i)
                    conflicts.add(peer)
                }
            }
        }
        return conflicts
    }

    fun solve(board: IntArray, random: Random? = null): IntArray? {
        if (board.size != BOARD_SIZE || !isValidBoard(board)) return null
        val work = board.copyOf()
        val rowMasks = IntArray(GRID_SIZE)
        val colMasks = IntArray(GRID_SIZE)
        val boxMasks = IntArray(GRID_SIZE)
        for (i in 0 until BOARD_SIZE) {
            val v = work[i]
            if (v != 0) {
                val bit = 1 shl v
                val r = rowOf(i)
                val c = colOf(i)
                val b = boxOf(r, c)
                rowMasks[r] = rowMasks[r] or bit
                colMasks[c] = colMasks[c] or bit
                boxMasks[b] = boxMasks[b] or bit
            }
        }
        return if (solveDfs(work, rowMasks, colMasks, boxMasks, random)) work else null
    }

    private fun solveDfs(
        work: IntArray,
        rowMasks: IntArray,
        colMasks: IntArray,
        boxMasks: IntArray,
        random: Random?
    ): Boolean {
        var bestCell = -1
        var bestMask = 0
        var bestCount = 10

        for (i in 0 until BOARD_SIZE) {
            if (work[i] != 0) continue
            val r = rowOf(i)
            val c = colOf(i)
            val b = boxOf(r, c)
            val mask = ALL_DIGITS_MASK and (rowMasks[r] or colMasks[c] or boxMasks[b]).inv()
            val count = Integer.bitCount(mask)
            if (count == 0) return false
            if (count < bestCount) {
                bestCount = count
                bestCell = i
                bestMask = mask
                if (count == 1) break
            }
        }

        if (bestCell == -1) return true

        val r = rowOf(bestCell)
        val c = colOf(bestCell)
        val b = boxOf(r, c)

        val candidates = IntArray(bestCount)
        var idx = 0
        for (d in 1..9) {
            if ((bestMask and (1 shl d)) != 0) {
                candidates[idx++] = d
            }
        }
        if (random != null && bestCount > 1) {
            for (k in bestCount - 1 downTo 1) {
                val j = random.nextInt(k + 1)
                val tmp = candidates[k]
                candidates[k] = candidates[j]
                candidates[j] = tmp
            }
        }

        for (d in candidates) {
            val bit = 1 shl d
            work[bestCell] = d
            rowMasks[r] = rowMasks[r] or bit
            colMasks[c] = colMasks[c] or bit
            boxMasks[b] = boxMasks[b] or bit

            if (solveDfs(work, rowMasks, colMasks, boxMasks, random)) return true

            work[bestCell] = 0
            rowMasks[r] = rowMasks[r] and bit.inv()
            colMasks[c] = colMasks[c] and bit.inv()
            boxMasks[b] = boxMasks[b] and bit.inv()
        }
        return false
    }

    fun countSolutions(board: IntArray, limit: Int = 2): Int {
        if (limit <= 0 || board.size != BOARD_SIZE || !isValidBoard(board)) return 0
        val work = board.copyOf()
        val rowMasks = IntArray(GRID_SIZE)
        val colMasks = IntArray(GRID_SIZE)
        val boxMasks = IntArray(GRID_SIZE)
        for (i in 0 until BOARD_SIZE) {
            val v = work[i]
            if (v != 0) {
                val bit = 1 shl v
                val r = rowOf(i)
                val c = colOf(i)
                val b = boxOf(r, c)
                rowMasks[r] = rowMasks[r] or bit
                colMasks[c] = colMasks[c] or bit
                boxMasks[b] = boxMasks[b] or bit
            }
        }
        return countDfs(work, rowMasks, colMasks, boxMasks, limit, 0)
    }

    private fun countDfs(
        work: IntArray,
        rowMasks: IntArray,
        colMasks: IntArray,
        boxMasks: IntArray,
        limit: Int,
        currentCount: Int
    ): Int {
        var bestCell = -1
        var bestMask = 0
        var bestCount = 10

        for (i in 0 until BOARD_SIZE) {
            if (work[i] != 0) continue
            val r = rowOf(i)
            val c = colOf(i)
            val b = boxOf(r, c)
            val mask = ALL_DIGITS_MASK and (rowMasks[r] or colMasks[c] or boxMasks[b]).inv()
            val count = Integer.bitCount(mask)
            if (count == 0) return currentCount
            if (count < bestCount) {
                bestCount = count
                bestCell = i
                bestMask = mask
                if (count == 1) break
            }
        }

        if (bestCell == -1) return currentCount + 1

        val r = rowOf(bestCell)
        val c = colOf(bestCell)
        val b = boxOf(r, c)
        var count = currentCount

        var mask = bestMask
        while (mask != 0) {
            val lowestBit = mask and -mask
            val d = Integer.numberOfTrailingZeros(lowestBit)
            mask = mask xor lowestBit

            work[bestCell] = d
            rowMasks[r] = rowMasks[r] or lowestBit
            colMasks[c] = colMasks[c] or lowestBit
            boxMasks[b] = boxMasks[b] or lowestBit

            count = countDfs(work, rowMasks, colMasks, boxMasks, limit, count)

            work[bestCell] = 0
            rowMasks[r] = rowMasks[r] and lowestBit.inv()
            colMasks[c] = colMasks[c] and lowestBit.inv()
            boxMasks[b] = boxMasks[b] and lowestBit.inv()

            if (count >= limit) return count
        }
        return count
    }
}
