package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

interface LedgerRepository {
    /** The month's entries, newest first. */
    fun observeMonth(month: YearMonth): Flow<List<Transaction>>

    suspend fun getById(id: String): Transaction?

    /** Saves a new entry and returns its id. */
    suspend fun add(input: NewTransaction): String

    /** Replaces the editable fields of entry [id]. Entries linked to a group cannot be edited. */
    suspend fun update(id: String, input: NewTransaction)

    suspend fun delete(id: String)

    /** Puts back an entry removed by [delete] (undo). */
    suspend fun restore(transaction: Transaction)

    /** Built-in categories first, then the ones the user added, oldest first. */
    fun observeCategories(): Flow<List<Category>>

    /**
     * Adds a category. [name] is trimmed, must be 1..[Category.MAX_NAME_LENGTH] characters and
     * not already used (ignoring case) by another added category of the same [type].
     */
    suspend fun addCategory(type: TransactionType, name: String): Category

    /**
     * Deletes a category the user added. Its entries move to the built-in "Khác" of the same
     * type and its budget is removed. Built-in categories cannot be deleted.
     */
    suspend fun deleteCategory(category: Category)

    /** Monthly budgets, in the order of [observeCategories]. */
    fun observeBudgets(): Flow<List<Budget>>

    /** Sets the monthly limit of an expense [category]. [amount] must be > 0. */
    suspend fun setBudget(category: Category, amount: Long)

    /** Removes the limit of [categoryId]; nothing happens if it had none. */
    suspend fun removeBudget(categoryId: String)
}
