package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeLedgerRepository : LedgerRepository {
    private val items = MutableStateFlow<List<Transaction>>(emptyList())
    private val custom = MutableStateFlow<List<Category>>(emptyList())
    private val budgets = MutableStateFlow<Map<String, Long>>(emptyMap())
    private var nextId = 1
    val added = mutableListOf<NewTransaction>()
    val updated = mutableListOf<Pair<String, NewTransaction>>()

    fun set(vararg transactions: Transaction) = items.update { transactions.toList() }

    override fun observeMonth(month: YearMonth): Flow<List<Transaction>> = items.map { list ->
        list.filter { YearMonth.from(it.date) == month }
            .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt })
    }

    override suspend fun getById(id: String): Transaction? = items.value.find { it.id == id }

    override suspend fun add(input: NewTransaction): String {
        added += input
        val id = "id${nextId++}"
        items.update {
            it + Transaction(
                id,
                input.type,
                input.amount,
                input.category,
                input.note,
                input.date,
                nextId.toLong(),
                walletId = input.walletId
            )
        }
        return id
    }

    override suspend fun update(id: String, input: NewTransaction) {
        updated += id to input
        items.update { list ->
            list.map {
                if (it.id == id) {
                    it.copy(
                        type = input.type,
                        amount = input.amount,
                        category = input.category,
                        note = input.note,
                        date = input.date,
                        walletId = input.walletId
                    )
                } else {
                    it
                }
            }
        }
    }

    override suspend fun delete(id: String) = items.update { list -> list.filterNot { it.id == id } }

    override suspend fun restore(transaction: Transaction) = items.update { it + transaction }

    override fun observeCategories(): Flow<List<Category>> = custom.map { Category.defaults + it }

    override suspend fun addCategory(type: TransactionType, name: String): Category {
        val category = Category("cat${nextId++}", type, name.trim())
        custom.update { it + category }
        return category
    }

    override suspend fun deleteCategory(category: Category) {
        require(category.customName != null)
        val other = Category.otherFor(category.type)
        items.update { list -> list.map { if (it.category.id == category.id) it.copy(category = other) else it } }
        budgets.update { it - category.id }
        custom.update { list -> list.filterNot { it.id == category.id } }
    }

    override fun observeBudgets(): Flow<List<Budget>> = combine(observeCategories(), budgets) { categories, limits ->
        categories.mapNotNull { c -> limits[c.id]?.let { Budget(c, it) } }
    }

    override suspend fun setBudget(category: Category, amount: Long) {
        require(amount > 0)
        budgets.update { it + (category.id to amount) }
    }

    override suspend fun removeBudget(categoryId: String) = budgets.update { it - categoryId }
}
