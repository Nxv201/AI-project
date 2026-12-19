package com.nxv.fundmate.core.model

import java.time.LocalDate
import java.time.YearMonth

/**
 * What kind of place the money is in. Picks the icon; every type keeps its balance the same way.
 * A [CREDIT_CARD] also has a credit limit, a statement day and a payment due day ([CreditCardTerms]).
 */
enum class WalletType { CASH, BANK, E_WALLET, OTHER, CREDIT_CARD }

/**
 * A money source, like "Tiền mặt" or "Vietcombank". Every personal entry belongs to one wallet.
 * [initialBalance] (VND, may be negative) is what the wallet held before its first entry.
 * An [archived] wallet keeps its history but is hidden when picking a wallet for a new entry.
 */
data class Wallet(
    val id: String,
    val name: String,
    val type: WalletType,
    val initialBalance: Long,
    val excludeFromTotal: Boolean = false,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = 0,
    /** True for "Tiền mặt" until its balance was checked once (edited, adjusted, or the hint dismissed). */
    val needsBalanceCheck: Boolean = false,
    /** Set only when [type] is [WalletType.CREDIT_CARD]. */
    val creditCard: CreditCardTerms? = null
) {
    companion object {
        /** The wallet every entry from before wallets existed was moved into. */
        const val DEFAULT_ID = "cash-default"
        const val DEFAULT_NAME = "Tiền mặt"
        const val MAX_NAME_LENGTH = 30
    }
}

/**
 * What a credit card wallet adds. Its balance is negative while money is owed on the card.
 * [statementDay] and [dueDay] are days of the month (1..31); in a shorter month they fall on its last day.
 */
data class CreditCardTerms(val creditLimit: Long, val statementDay: Int, val dueDay: Int) {
    val isValid: Boolean get() = creditLimit > 0 && statementDay in DAYS && dueDay in DAYS

    /** The latest statement date on or before [today]. */
    fun lastStatement(today: LocalDate): LocalDate {
        val thisMonth = YearMonth.from(today).dayOf(statementDay)
        return if (thisMonth <= today) thisMonth else YearMonth.from(today).minusMonths(1).dayOf(statementDay)
    }

    /** The payment due date for the statement closed on [statement]: the first [dueDay] after it. */
    fun dueDateFor(statement: LocalDate): LocalDate {
        val sameMonth = YearMonth.from(statement).dayOf(dueDay)
        return if (sameMonth > statement) sameMonth else YearMonth.from(statement).plusMonths(1).dayOf(dueDay)
    }

    /**
     * The statement whose payment is due next: the last one while its due date has not passed,
     * otherwise the coming one.
     */
    fun upcoming(today: LocalDate): CardCycle {
        val last = lastStatement(today)
        val lastDue = dueDateFor(last)
        if (lastDue >= today) return CardCycle(last, lastDue)
        val next = YearMonth.from(last).plusMonths(1).dayOf(statementDay)
        return CardCycle(next, dueDateFor(next))
    }

    companion object {
        val DAYS = 1..31
    }
}

/** One statement date and the day its payment is due. */
data class CardCycle(val statementDate: LocalDate, val dueDate: LocalDate)

private fun YearMonth.dayOf(day: Int): LocalDate = atDay(minOf(day, lengthOfMonth()))

/** A wallet and what it holds now: initial balance + income − expense. */
data class WalletBalance(val wallet: Wallet, val balance: Long) {
    /** What is owed on a credit card (0 when paid off or overpaid); 0 for other wallets. */
    val cardDebt: Long get() = if (wallet.creditCard != null) maxOf(0L, -balance) else 0L

    /** How much more can be spent on a credit card; negative when over the limit. Null for other wallets. */
    val availableCredit: Long? get() = wallet.creditCard?.let { it.creditLimit + balance }

    val isOverLimit: Boolean get() = (availableCredit ?: 0L) < 0L

    companion object {
        /** "Tổng các ví": wallets that are neither archived nor excluded from the total. */
        fun total(balances: List<WalletBalance>): Long = balances
            .filter { !it.wallet.archived && !it.wallet.excludeFromTotal }
            .sumOf { it.balance }
    }
}

/**
 * Input for adding or editing a wallet. [name] is trimmed and must be 1..[Wallet.MAX_NAME_LENGTH] characters.
 * [creditCard] is required (and valid) for [WalletType.CREDIT_CARD] and ignored for every other type.
 */
data class NewWallet(
    val name: String,
    val type: WalletType,
    val initialBalance: Long,
    val excludeFromTotal: Boolean = false,
    val creditCard: CreditCardTerms? = null
)

/** A wallet rule that stopped a change. Nothing was saved. */
class WalletRuleException(val reason: Reason) : Exception(reason.name) {
    enum class Reason {
        /** Another wallet already has this name (ignoring case). */
        NAME_TAKEN,

        /** The last wallet that is not archived cannot be archived or deleted. */
        LAST_WALLET,

        /** A wallet with entries can only be archived. */
        HAS_ENTRIES
    }
}
