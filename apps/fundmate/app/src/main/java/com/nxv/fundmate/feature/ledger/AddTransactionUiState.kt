package com.nxv.fundmate.feature.ledger

import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate

data class AddTransactionUiState(
    val type: TransactionType = TransactionType.EXPENSE,
    /** Digits only, without separators. */
    val amountText: String = "",
    val categoryId: String = Category.defaultFor(type).id,
    /** Built-in and user-added categories of both types. */
    val allCategories: List<Category> = Category.defaults,
    val note: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    /** True when the form edits a saved entry instead of adding one. */
    val isEditing: Boolean = false,
    /** True while the entry being edited is read from the database. */
    val isLoading: Boolean = false,
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0L
    val canSave: Boolean get() = amount > 0 && !isSaving && !saved && !isLoading
    val categories: List<Category> get() = allCategories.filter { it.type == type }

    /** The selected category; falls back to the type's default until a user-added one has loaded. */
    val category: Category get() = categories.firstOrNull { it.id == categoryId } ?: Category.defaultFor(type)
}
