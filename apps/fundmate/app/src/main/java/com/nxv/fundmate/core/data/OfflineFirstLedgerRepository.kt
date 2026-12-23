package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.database.dao.BudgetDao
import com.nxv.fundmate.core.database.dao.CategoryDao
import com.nxv.fundmate.core.database.dao.TransactionDao
import com.nxv.fundmate.core.database.dao.WalletDao
import com.nxv.fundmate.core.database.entity.BudgetEntity
import com.nxv.fundmate.core.database.entity.CategoryEntity
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetCarry
import com.nxv.fundmate.core.model.BudgetEntry
import com.nxv.fundmate.core.model.BudgetPeriodKind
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
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Suppress("TooManyFunctions") // Implements LedgerRepository, one function per operation.
class OfflineFirstLedgerRepository @Inject constructor(
    private val dao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val budgetDao: BudgetDao,
    private val walletDao: WalletDao,
    private val timeProvider: TimeProvider
) : LedgerRepository {

    override fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<Transaction>> = combine(
        dao.observeBetween(start.toEpochDay(), end.toEpochDay()),
        categoryDao.observeAll()
    ) { entities, custom ->
        val categories = categoriesById(custom)
        entities.map { it.toModel(categories) }
    }

    override suspend fun spendingBetween(start: LocalDate, end: LocalDate, walletId: String?): Map<String, Long> =
        dao.spendingBetween(start.toEpochDay(), end.toEpochDay(), walletId)
            .filterNot { it.category == Category.ADJUSTMENT_OUT.id }
            .associate { it.category to it.total }

    override suspend fun getById(id: String): Transaction? =
        dao.getById(id)?.toModel(categoriesById(categoryDao.getAll()))

    override suspend fun add(input: NewTransaction): String {
        validate(input)
        requireActiveWallet(input.walletId)
        val now = timeProvider.nowMillis()
        val id = UUID.randomUUID().toString()
        dao.upsert(
            TransactionEntity(
                id = id,
                type = input.type.name,
                amount = input.amount,
                category = input.category.id,
                note = input.note.trim(),
                epochDay = input.date.toEpochDay(),
                sourceContributionId = null,
                walletId = input.walletId,
                createdAt = now,
                updatedAt = now,
                payeeKey = input.payeeKey,
                awaitingQr = input.awaitingQr
            )
        )
        return id
    }

    override suspend fun update(id: String, input: NewTransaction) {
        validate(input)
        val existing = requireNotNull(dao.getById(id)) { "No entry $id" }
        check(existing.sourceContributionId == null) { "Linked entries are edited from the group" }
        check(!Category(existing.category, TransactionType.valueOf(existing.type)).isAdjustment) {
            "Balance adjustments cannot be edited"
        }
        // An entry may stay in its archived wallet, but cannot be moved into another archived one.
        if (input.walletId != existing.walletId) requireActiveWallet(input.walletId)
        dao.upsert(
            existing.copy(
                type = input.type.name,
                amount = input.amount,
                category = input.category.id,
                note = input.note.trim(),
                epochDay = input.date.toEpochDay(),
                walletId = input.walletId,
                updatedAt = timeProvider.nowMillis(),
                awaitingQr = null,
                askedAt = null
            )
        )
    }

    override suspend fun delete(id: String) {
        val existing = dao.getById(id) ?: return
        check(existing.sourceContributionId == null) { "Linked entries are deleted from the group" }
        dao.deleteById(id)
    }

    override suspend fun restore(transaction: Transaction) {
        dao.upsert(transaction.toEntity(updatedAt = timeProvider.nowMillis()))
    }

    override suspend fun suggestionFor(payeeKey: String?): PaymentSuggestion {
        val known = payeeKey?.let { dao.lastPaidByQr(it) }
        val last = known ?: dao.lastPaidByQr(null)
        val lastWallet = last?.let { walletDao.getById(it.walletId) }?.takeUnless { it.archived }
        return PaymentSuggestion(
            categoryId = last?.category,
            walletId = lastWallet?.id ?: walletDao.firstActiveBankId(),
            note = known?.note?.ifEmpty { null },
            isKnownPayee = known != null
        )
    }

    // In a flow of its own, so the 24 hours are counted back from when someone looks, not from when this was called.
    override fun observeAwaitingPayment(): Flow<Transaction?> = flow {
        val askedSince = timeProvider.nowMillis() - ASK_FOR.inWholeMilliseconds
        emitAll(
            combine(dao.observeAwaiting(askedSince), categoryDao.observeAll()) { entity, custom ->
                entity?.toModel(categoriesById(custom))
            }
        )
    }

    override suspend fun markAsked(id: String) = dao.markAsked(id, timeProvider.nowMillis())

    override suspend fun confirmPaid(id: String) = dao.confirmPaid(id, timeProvider.nowMillis())

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { custom -> Category.defaults + custom.map { it.toModel() } }

    override suspend fun addCategory(type: TransactionType, name: String, icon: CategoryIcon?): Category {
        val trimmed = checkedName(observeCategories().first(), type, name, exceptId = null)
        val entity = CategoryEntity(
            UUID.randomUUID().toString(),
            type.name,
            trimmed,
            timeProvider.nowMillis(),
            icon?.name
        )
        categoryDao.insert(entity)
        return entity.toModel()
    }

    override suspend fun updateCategory(category: Category, name: String, icon: CategoryIcon?): Category {
        require(category.customName != null) { "Built-in categories cannot be changed" }
        val trimmed = checkedName(observeCategories().first(), category.type, name, exceptId = category.id)
        require(categoryDao.update(category.id, trimmed, icon?.name) == 1) { "Unknown category ${category.id}" }
        return category.copy(customName = trimmed, icon = icon)
    }

    override suspend fun deleteCategory(category: Category) {
        require(category.customName != null) { "Built-in categories cannot be deleted" }
        categoryDao.deleteMovingTransactions(category.id, Category.otherFor(category.type).id, timeProvider.nowMillis())
    }

    /** Past entries are only read as far back as "cộng dồn phần dư" reaches, and not at all without it. */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeBudgets(span: BudgetSpan, walletId: String?, startDay: Int): Flow<MonthBudgets> =
        combine(observeCategories(), budgetDao.observeAll()) { categories, rows ->
            categories to rows.map { it.toEntry() }
        }.flatMapLatest { (categories, entries) ->
            val periods = BudgetCarry.historyLength(entries, span, walletId)
            val history = if (periods == 0) {
                flowOf(emptyList<Transaction>())
            } else {
                observeBetween((span - periods).period(startDay).start, (span - 1).period(startDay).end)
            }
            history.map { BudgetCarry.budgets(entries, categories, span, walletId, startDay, it) }
        }

    override suspend fun setBudget(
        categoryId: String,
        amount: Long,
        from: BudgetSpan,
        walletId: String?,
        rollover: Boolean
    ) {
        require(amount > 0) { "Budget must be positive" }
        if (walletId != null) requireNotNull(walletDao.getById(walletId)) { "Unknown wallet $walletId" }
        if (categoryId != Budget.ALL_EXPENSES_ID) {
            val category = observeCategories().first().firstOrNull { it.id == categoryId }
            require(category != null) { "Unknown category" }
            require(category.type == TransactionType.EXPENSE) { "Budgets are for expense categories" }
        }
        val now = timeProvider.nowMillis()
        val entity = BudgetEntity.of(categoryId, from.key, amount, now, walletId, rollover, from.kind.name)
        budgetDao.replaceFrom(entity)
    }

    override suspend fun removeBudget(categoryId: String, from: BudgetSpan, walletId: String?) =
        budgetDao.removeFrom(categoryId, walletId, from.kind.name, from.key, timeProvider.nowMillis())

    private suspend fun validate(input: NewTransaction) {
        require(input.amount > 0) { "Amount must be positive" }
        require(input.category.type == input.type) { "Category ${input.category.id} is not a ${input.type}" }
        require(observeCategories().first().any { it.id == input.category.id }) { "Unknown category" }
    }

    private suspend fun requireActiveWallet(walletId: String) {
        val wallet = requireNotNull(walletDao.getById(walletId)) { "Unknown wallet $walletId" }
        require(!wallet.archived) { "Wallet $walletId is archived" }
    }
}

/** How long the ledger keeps asking whether a payment went through, from the first time the person sees it. */
private val ASK_FOR = 24.hours

/** [name] trimmed, if it is 1..[Category.MAX_NAME_LENGTH] long and no other added category of [type] has it. */
private fun checkedName(categories: List<Category>, type: TransactionType, name: String, exceptId: String?): String {
    val trimmed = name.trim()
    require(trimmed.isNotEmpty() && trimmed.length <= Category.MAX_NAME_LENGTH) { "Invalid name" }
    val taken = categories.any {
        it.id != exceptId && it.type == type && it.customName?.equals(trimmed, ignoreCase = true) == true
    }
    require(!taken) { "Category $trimmed already exists" }
    return trimmed
}

private fun categoriesById(custom: List<CategoryEntity>): Map<String, Category> =
    (Category.builtIn + custom.map { it.toModel() }).associateBy { it.id }

private fun BudgetEntity.toEntry() =
    BudgetEntry(categoryId, fromMonth, amount, walletId, rollover, BudgetPeriodKind.valueOf(period))

private fun CategoryEntity.toModel() = Category(id, TransactionType.valueOf(type), name, CategoryIcon.fromKey(icon))

private fun TransactionEntity.toModel(categories: Map<String, Category>): Transaction {
    val type = TransactionType.valueOf(type)
    return Transaction(
        id = id,
        type = type,
        amount = amount,
        // An unknown id can only come from a damaged backup; keep the entry visible.
        category = categories[category] ?: Category(category, type, category),
        note = note,
        date = LocalDate.ofEpochDay(epochDay),
        createdAt = createdAt,
        sourceContributionId = sourceContributionId,
        walletId = walletId,
        payeeKey = payeeKey,
        awaitingQr = awaitingQr,
        askedAt = askedAt
    )
}

private fun Transaction.toEntity(updatedAt: Long) = TransactionEntity(
    id = id,
    type = type.name,
    amount = amount,
    category = category.id,
    note = note,
    epochDay = date.toEpochDay(),
    sourceContributionId = sourceContributionId,
    walletId = walletId,
    createdAt = createdAt,
    updatedAt = updatedAt,
    payeeKey = payeeKey,
    awaitingQr = awaitingQr,
    askedAt = askedAt
)
