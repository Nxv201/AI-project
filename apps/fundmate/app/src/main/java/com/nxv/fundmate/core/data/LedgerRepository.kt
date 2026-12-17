package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.Transaction
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

interface LedgerRepository {
    /** This month's entries, newest first. */
    fun observeMonth(month: YearMonth): Flow<List<Transaction>>

    /** Saves a new entry and returns its id. */
    suspend fun add(input: NewTransaction): String

    suspend fun delete(id: String)

    /** Puts back an entry removed by [delete] (undo). */
    suspend fun restore(transaction: Transaction)
}
