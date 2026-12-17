package com.nxv.fundmate.core.model

import java.time.LocalDate

/** [LENT]: I lent money, the other person owes me. [BORROWED]: I borrowed, I owe them. */
enum class DebtDirection { LENT, BORROWED }

/** A personal debt or loan with another person, paid back in any number of [payments]. */
data class Debt(
    val id: String,
    val person: String,
    val direction: DebtDirection,
    val amount: Long,
    val date: LocalDate,
    val note: String,
    val createdAt: Long,
    val payments: List<DebtPayment> = emptyList()
) {
    val paid: Long get() = payments.sumOf { it.amount }
    val remaining: Long get() = amount - paid
    val isSettled: Boolean get() = remaining <= 0
}

data class DebtPayment(val id: String, val debtId: String, val amount: Long, val date: LocalDate, val createdAt: Long)

data class NewDebt(
    val person: String,
    val direction: DebtDirection,
    val amount: Long,
    val date: LocalDate,
    val note: String
) {
    companion object {
        const val MAX_PERSON_LENGTH = 40
    }
}

/**
 * "Me" in one group: positive [balance] means the fund holds money of mine, negative means I owe
 * the fund. Same number as on the group screen (`GroupBalanceCalculator`).
 */
data class MyGroupBalance(val group: Group, val balance: Long)

/** Totals still open: what others owe me and what I owe, personal debts plus group funds. */
data class DebtTotals(val owedToMe: Long, val iOwe: Long) {
    companion object {
        fun of(debts: List<Debt>, groups: List<MyGroupBalance>): DebtTotals {
            val open = debts.filterNot { it.isSettled }
            return DebtTotals(
                owedToMe = open.filter { it.direction == DebtDirection.LENT }.sumOf { it.remaining } +
                    groups.filter { it.balance > 0 }.sumOf { it.balance },
                iOwe = open.filter { it.direction == DebtDirection.BORROWED }.sumOf { it.remaining } +
                    groups.filter { it.balance < 0 }.sumOf { -it.balance }
            )
        }
    }
}
