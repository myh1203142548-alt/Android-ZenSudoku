package com.zensudoku.app.engine

enum class Difficulty(
    val label: String,
    val targetClues: Int,
    val minClues: Int,
    val maxClues: Int,
    val description: String
) {
    EASY("简单", 40, 38, 43, "轻松热身，适合快速上手"),
    MEDIUM("中等", 33, 31, 35, "均衡挑战，考验排除思维"),
    HARD("困难", 27, 25, 29, "线索较少，善用候选笔记"),
    EXPERT("专家", 23, 22, 25, "极简线索，深度逻辑推演")
}
