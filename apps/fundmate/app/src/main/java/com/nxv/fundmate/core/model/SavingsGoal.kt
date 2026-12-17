package com.nxv.fundmate.core.model

/** Something I save towards, like "Mua xe 20.000.000đ". [moves] add money in (positive) or take it out (negative). */
data class SavingsGoal(
    val id: String,
    val name: String,
    val target: Long,
    val createdAt: Long,
    val moves: List<SavingsMove> = emptyList()
) {
    val saved: Long get() = moves.sumOf { it.amount }
    val left: Long get() = (target - saved).coerceAtLeast(0)
    val isReached: Boolean get() = saved >= target

    /** 0..1 (capped), for a progress bar. */
    val progress: Float get() = (saved.toFloat() / target).coerceIn(0f, 1f)

    /** Whole percent, floored, so 99.9 % never reads as 100 %. */
    val percent: Int get() = (saved * PERCENT / target).toInt().coerceIn(0, PERCENT.toInt())

    companion object {
        const val MAX_NAME_LENGTH = 40
        private const val PERCENT = 100L
    }
}

data class SavingsMove(val id: String, val goalId: String, val amount: Long, val epochDay: Long, val createdAt: Long)
