package com.nxv.fundmate.feature.ledger

import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.PaymentSuggestion
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.PaymentQr
import java.time.LocalDate

data class AddTransactionUiState(
    val type: TransactionType = TransactionType.EXPENSE,
    /** Digits only, without separators. */
    val amountText: String = "",
    val categoryId: String = Category.defaultFor(type).id,
    /** Built-in and user-added categories of both types. */
    val allCategories: List<Category> = Category.defaults,
    val note: String = "",
    /** Null until the default wallet has been read. */
    val walletId: String? = null,
    /** Every wallet, archived ones included. */
    val allWallets: List<Wallet> = emptyList(),
    val date: LocalDate,
    val maxDate: LocalDate,
    /** Who the scanned QR code pays; null when the form wasn't opened from one. */
    val payee: PaymentQr.Payable? = null,
    /** True when [payee] was paid before. */
    val isKnownPayee: Boolean = false,
    /** Bank apps on this phone that can pay [payee]. */
    val bankApps: List<BankApp> = emptyList(),
    /** True when the form edits a saved entry instead of adding one. */
    val isEditing: Boolean = false,
    /** True while the entry being edited is read from the database. */
    val isLoading: Boolean = false,
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    /** The bank app that should have opened after saving, but couldn't. */
    val notOpened: BankApp? = null
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0L

    /** Saving, already saved, or still loading: the form ignores Save. */
    val isBusy: Boolean get() = isSaving || saved || isLoading
    val canSave: Boolean get() = amount > 0 && walletId != null && !isBusy
    val categories: List<Category> get() = allCategories.filter { it.type == type }

    /** Wallets to pick from: those not archived, plus the entry's own wallet even if it is archived. */
    val wallets: List<Wallet> get() = allWallets.filter { !it.archived || it.id == walletId }

    /** The selected category; falls back to the type's default until a user-added one has loaded. */
    val category: Category get() = categories.firstOrNull { it.id == categoryId } ?: Category.defaultFor(type)

    /** This new form with [suggestion] filled in, except where the person has already picked something. */
    fun startingWith(suggestion: PaymentSuggestion, defaultWalletId: String) = copy(
        categoryId = suggestion.categoryId?.takeIf { categoryId == Category.defaultFor(type).id } ?: categoryId,
        note = suggestion.note?.takeIf { note == payee?.name.orEmpty() } ?: note,
        walletId = walletId ?: suggestion.walletId ?: defaultWalletId,
        isKnownPayee = suggestion.isKnownPayee
    )
}
