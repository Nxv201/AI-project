package com.nxv.fundmate.feature.savings

import com.nxv.fundmate.core.model.SavingsGoal

private const val PERCENT = 100L

/**
 * What the header card shows: everything put aside, everything aimed for, and how far along that is.
 * [percent] counts each goal only up to its own target, so an over-saved goal cannot hide a lagging one.
 */
data class SavingsTotals(val saved: Long, val target: Long, val percent: Int, val goalCount: Int) {
    /** 0..1 for the progress bar. */
    val fraction: Float get() = percent / PERCENT.toFloat()

    companion object {
        fun of(goals: List<SavingsGoal>): SavingsTotals {
            val target = goals.sumOf { it.target }
            val counted = goals.sumOf { it.saved.coerceIn(0, it.target) }
            val percent = if (target <= 0) 0 else (counted * PERCENT / target).toInt()
            return SavingsTotals(goals.sumOf { it.saved }, target, percent, goals.size)
        }
    }
}
