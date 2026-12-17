package com.nxv.fundmate.core.model

import java.time.LocalDate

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
    val shares: List<ExpenseShare>
)

data class ExpenseShare(val memberId: String, val amount: Long)

data class NewGroupExpense(
    val groupId: String,
    val title: String,
    val amount: Long,
    val paidByMemberId: String?,
    /** In member order; the split gives the extra đồng to the first ones. */
    val participantIds: List<String>,
    val date: LocalDate,
    val note: String
)
