package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetCarry
import com.nxv.fundmate.core.model.BudgetEntry
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.MonthBudgets
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.PaymentSuggestion
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeLedgerRepository : LedgerRepository {
    private val items = MutableStateFlow<List<Transaction>>(emptyList())
    private val custom = MutableStateFlow<List<Category>>(emptyList())
    private val budgets = MutableStateFlow<List<BudgetEntry>>(emptyList())
    private var nextId = 1

    /** How many times [spendingBetween] was called. */
    var spendingReads = 0
        private set
    val added = mutableListOf<NewTransaction>()
    val updated = mutableListOf<Pair<String, NewTransaction>>()

    /** What [suggestionFor] says per payee; the one for null goes to someone new. */
    val suggestions = mutableMapOf<String?, PaymentSuggestion>()

    fun set(vararg transactions: Transaction) = items.update { transactions.toList() }

    override fun observeMonth(month: YearMonth): Flow<List<Transaction>> = items.map { list ->
        list.filter { YearMonth.from(it.date) == month }
            .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt })
    }

    override fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<Transaction>> = items.map { list ->
        list.filter { it.date in start..end }
            .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt })
    }

    override suspend fun spendingBetween(start: LocalDate, end: LocalDate, walletId: String?): Map<String, Long> {
        spendingReads++
        return items.value
            .filter { it.date in start..end && it.type == TransactionType.EXPENSE && !it.category.isAdjustment }
            .filter { walletId == null || it.walletId == walletId }
            .groupBy { it.category.id }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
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
                walletId = input.walletId,
                awaitingQr = input.awaitingQr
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
                        walletId = input.walletId,
                        awaitingQr = null
                    )
                } else {
                    it
                }
            }
        }
    }

    override suspend fun delete(id: String) = items.update { list -> list.filterNot { it.id == id } }

    override suspend fun restore(transaction: Transaction) = items.update { it + transaction }

    override suspend fun suggestionFor(payeeKey: String?): PaymentSuggestion =
        suggestions[payeeKey] ?: suggestions[null] ?: PaymentSuggestion()

    override fun observeAwaitingPayment(): Flow<Transaction?> =
        items.map { list -> list.filter { it.isAwaitingPayment }.maxByOrNull { it.createdAt } }

    override suspend fun markAsked(id: String) = change(id) { it.copy(askedAt = it.askedAt ?: 1) }

    override suspend fun confirmPaid(id: String) = change(id) { it.copy(awaitingQr = null, askedAt = null) }

    private fun change(id: String, transform: (Transaction) -> Transaction) =
        items.update { list -> list.map { if (it.id == id) transform(it) else it } }

    override fun observeCategories(): Flow<List<Category>> = custom.map { Category.defaults + it }

    override suspend fun addCategory(type: TransactionType, name: String, icon: CategoryIcon?): Category {
        val category = Category("cat${nextId++}", type, name.trim(), icon)
        custom.update { it + category }
        return category
    }

    override suspend fun updateCategory(category: Category, name: String, icon: CategoryIcon?): Category {
        require(category.customName != null)
        val updated = category.copy(customName = name.trim(), icon = icon)
        custom.update { list -> list.map { if (it.id == category.id) updated else it } }
        items.update { list -> list.map { if (it.category.id == category.id) it.copy(category = updated) else it } }
        return updated
    }

    override suspend fun deleteCategory(category: Category) {
        require(category.customName != null)
        val other = Category.otherFor(category.type)
        items.update { list -> list.map { if (it.category.id == category.id) it.copy(category = other) else it } }
        budgets.update { list -> list.filterNot { it.categoryId == category.id } }
        custom.update { list -> list.filterNot { it.id == category.id } }
    }

    override fun observeBudgets(span: BudgetSpan, walletId: String?, startDay: Int): Flow<MonthBudgets> =
        combine(observeCategories(), budgets, items) { categories, entries, history ->
            BudgetCarry.budgets(entries, categories, span, walletId, startDay, history)
        }

    override suspend fun setBudget(
        categoryId: String,
        amount: Long,
        from: BudgetSpan,
        walletId: String?,
        rollover: Boolean
    ) {
        require(amount > 0)
        budgets.update { list ->
            list.filterNot { it.matches(categoryId, walletId, from) && it.fromMonth >= from.key } +
                BudgetEntry(categoryId, from.key, amount, walletId, rollover, from.kind)
        }
    }

    override suspend fun removeBudget(categoryId: String, from: BudgetSpan, walletId: String?) {
        budgets.update { list ->
            val kept = list.filterNot { it.matches(categoryId, walletId, from) && it.fromMonth >= from.key }
            val before = kept.filter { it.matches(categoryId, walletId, from) }.maxByOrNull { it.fromMonth }
            if (before != null && before.amount > 0) {
                kept + BudgetEntry(categoryId, from.key, 0, walletId, period = from.kind)
            } else {
                kept
            }
        }
    }

    private fun BudgetEntry.matches(categoryId: String, walletId: String?, span: BudgetSpan) =
        this.categoryId == categoryId && this.walletId == walletId && period == span.kind
}
