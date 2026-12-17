package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.model.ExpenseShare

/**
 * Splits an amount equally. When it does not divide evenly, the first participants carry
 * one extra đồng each, so the shares always add up to the amount.
 */
object SplitCalculator {
    fun split(amount: Long, participantIds: List<String>): List<ExpenseShare> {
        require(amount > 0) { "Amount must be positive" }
        require(participantIds.isNotEmpty()) { "At least one participant" }
        require(participantIds.toSet().size == participantIds.size) { "Duplicate participants" }
        val base = amount / participantIds.size
        val remainder = amount % participantIds.size
        return participantIds.mapIndexed { index, id ->
            ExpenseShare(id, base + if (index < remainder) 1 else 0)
        }
    }
}
