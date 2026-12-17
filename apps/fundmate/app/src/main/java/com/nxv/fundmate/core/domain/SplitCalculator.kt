package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.model.ExpenseShare

/**
 * Splits an amount equally. When it does not divide evenly, the first participants carry
 * one extra đồng each, so the shares always add up to the amount.
 */
object SplitCalculator {
    fun split(amount: Long, participantIds: List<String>): List<ExpenseShare> {
        require(participantIds.toSet().size == participantIds.size) { "Duplicate participants" }
        return participantIds.zip(amounts(amount, participantIds.size)) { id, share -> ExpenseShare(id, share) }
    }

    /** [count] equal parts of [amount]; the first `amount % count` parts get one extra đồng. */
    fun amounts(amount: Long, count: Int): List<Long> {
        require(amount > 0) { "Amount must be positive" }
        require(count > 0) { "At least one participant" }
        val base = amount / count
        val remainder = amount % count
        return List(count) { index -> base + if (index < remainder) 1 else 0 }
    }
}
