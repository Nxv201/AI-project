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

/** [amount] is negative for money given back, as in [Contribution]. */
data class NewContribution(
    val groupId: String,
    val memberId: String,
    val amount: Long,
    val date: LocalDate,
    val note: String,
    /** Only looked at when the member is "me". */
    val personal: PersonalEntry = PersonalEntry.Default
)

/** What my own contribution, or money I get back, does in my personal ledger. */
sealed interface PersonalEntry {
    /** An entry in the wallet it is already in, else in the one new entries go into. */
    data object Default : PersonalEntry

    /** No entry; one that is there is removed. */
    data object None : PersonalEntry

    data class InWallet(val walletId: String) : PersonalEntry
}
