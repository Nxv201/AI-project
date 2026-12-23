package com.nxv.fundmate.core.model

import java.time.LocalDate

/** A personal ledger entry. [amount] is in VND đồng and always positive; [type] gives the sign. */
data class Transaction(
    val id: String,
    val type: TransactionType,
    val amount: Long,
    val category: Category,
    val note: String,
    val date: LocalDate,
    val createdAt: Long,
    val sourceContributionId: String? = null,
    val walletId: String = Wallet.DEFAULT_ID,
    /** Who was paid, on an entry made from a QR code: a `PaymentQr.Payable.payeeKey`. */
    val payeeKey: String? = null,
    /**
     * Set from handing this payment to a bank app until the person says it went through: the code the app was given,
     * or "" for a code it can't fill in, which isn't kept because it may hold a card number.
     */
    val awaitingQr: String? = null,
    /** When the person was first asked whether the payment went through, in epoch milliseconds. */
    val askedAt: Long? = null
) {
    /** Entries created from a group contribution can only be changed or removed from the group side. */
    val isLinkedToGroup: Boolean get() = sourceContributionId != null

    /** Group-linked entries and balance adjustments are not edited in the entry form. */
    val isEditable: Boolean get() = !isLinkedToGroup && !category.isAdjustment

    /** True while nobody has said whether the bank app really sent the money. The amount counts all the same. */
    val isAwaitingPayment: Boolean get() = awaitingQr != null
}

/** Input for a new entry; ids and timestamps are assigned by the repository. */
data class NewTransaction(
    val type: TransactionType,
    val amount: Long,
    val category: Category,
    val note: String,
    val date: LocalDate,
    val walletId: String = Wallet.DEFAULT_ID,
    /** As [Transaction.payeeKey]. Editing an entry never changes who was paid. */
    val payeeKey: String? = null,
    /** As [Transaction.awaitingQr]. An edited entry never waits: the person has just said what was paid. */
    val awaitingQr: String? = null
)
