package com.nxv.fundmate.feature.ledger

import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate

data class AddTransactionUiState(
    val type: TransactionType = TransactionType.EXPENSE,
    /** Digits only, without separators. */
    val amountText: String = "",
    val category: Category = Category.defaultFor(type),
    val note: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0L
    val canSave: Boolean get() = amount > 0 && !isSaving && !saved
    val categories: List<Category> get() = Category.forType(type)
}
