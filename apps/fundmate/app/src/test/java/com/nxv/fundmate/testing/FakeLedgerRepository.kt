package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.Transaction
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeLedgerRepository : LedgerRepository {
    private val items = MutableStateFlow<List<Transaction>>(emptyList())
    private var nextId = 1
    val added = mutableListOf<NewTransaction>()

    fun set(vararg transactions: Transaction) = items.update { transactions.toList() }

    override fun observeMonth(month: YearMonth): Flow<List<Transaction>> = items.map { list ->
        list.filter { YearMonth.from(it.date) == month }
            .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt })
    }

    override suspend fun add(input: NewTransaction): String {
        added += input
        val id = "id${nextId++}"
        items.update {
            it + Transaction(id, input.type, input.amount, input.category, input.note, input.date, nextId.toLong())
        }
        return id
    }

    override suspend fun delete(id: String) = items.update { list -> list.filterNot { it.id == id } }

    override suspend fun restore(transaction: Transaction) = items.update { it + transaction }
}
