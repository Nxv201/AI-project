package com.nxv.fundmate.core.model

import java.time.LocalDate

/** Money a member puts into the group fund, or gets back from it: then [amount] is negative. */
data class Contribution(
    val id: String,
    val groupId: String,
    val memberId: String,
    val amount: Long,
    val date: LocalDate,
    val note: String,
    val createdAt: Long,
    /** The entry it made in my personal ledger; null when it made none. */
    val personal: LinkedEntry? = null
) {
    /** Money given back to the member. */
    val isPayout: Boolean get() = amount < 0
}

/** What an entry of my personal ledger that came from a group holds: the amount, and the wallet it is in. */
data class LinkedEntry(val amount: Long, val walletId: String)

data class NewContribution(
    val groupId: String,
    val memberId: String,
    val amount: Long,
    val date: LocalDate,
    val note: String
)
