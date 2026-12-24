package com.nxv.fundmate.core.model

import java.time.LocalDate

/** What a row of the group expenses is. The amounts are signed so that the fund and the balances just add up. */
enum class GroupExpenseKind {
    /** Money spent. */
    EXPENSE,

    /** Money into the fund that is nobody's: a negative amount and shares, no payer. */
    INCOME,

    /**
     * What somebody who left still had or owed, handed to the others. They are the payer of minus their balance, so
     * they end at 0 and the fund does not change.
     */
    SHARE_OUT
}

/**
 * A group expense. [paidByMemberId] is null when it was paid from the fund, otherwise the
 * member who paid out of pocket. [shares] says how much of it each participant carries.
 */
data class GroupExpense(
    val id: String,
    val groupId: String,
    val title: String,
    val amount: Long,
    val paidByMemberId: String?,
    val date: LocalDate,
    val note: String,
    val createdAt: Long,
    val shares: List<ExpenseShare>,
    /** Guests of this session; what they pay goes into the fund. */
    val guests: List<GuestPayment> = emptyList(),
    val kind: GroupExpenseKind = GroupExpenseKind.EXPENSE
) {
    val guestTotal: Long get() = guests.sumOf { it.amount }
}

data class ExpenseShare(val memberId: String, val amount: Long)

/** A non-member who joined one session and paid [amount] (their share) into the fund. */
data class GuestPayment(val name: String, val amount: Long)

data class NewGroupExpense(
    val groupId: String,
    val title: String,
    val amount: Long,
    val paidByMemberId: String?,
    /** In member order; the split gives the extra đồng to the first ones. */
    val participantIds: List<String>,
    val date: LocalDate,
    val note: String,
    /** Guests share the expense after the members; may be empty. */
    val guestNames: List<String> = emptyList()
) {
    companion object {
        const val MAX_GUESTS = 20
    }
}
