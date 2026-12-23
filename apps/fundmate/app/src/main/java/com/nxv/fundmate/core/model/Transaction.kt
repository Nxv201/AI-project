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
    val payeeKey: String? = null
) {
    /** Entries created from a group contribution can only be removed from the group side. */
    val isLinkedToGroup: Boolean get() = sourceContributionId != null

    /** Group-linked entries and balance adjustments are not edited in the entry form. */
    val isEditable: Boolean get() = !isLinkedToGroup && !category.isAdjustment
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
    val payeeKey: String? = null
)
