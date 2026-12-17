package com.nxv.fundmate.core.data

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
}
