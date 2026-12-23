package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.model.Budget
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

@Suppress("TooManyFunctions") // Month forms of the budget calls stay as defaults beside the period forms.
interface LedgerRepository {
    /** The month's entries, newest first. */
    fun observeMonth(month: YearMonth): Flow<List<Transaction>> = observeBetween(month.atDay(1), month.atEndOfMonth())

    /** Entries dated [start] to [end] inclusive, newest first; for a budget month that is not a calendar month. */
    fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<Transaction>>

    /**
     * Spending per category id, dated [start] to [end] inclusive, from [walletId] (null = every wallet). Balance
     * adjustments are left out, as in the month's totals.
     */
    suspend fun spendingBetween(start: LocalDate, end: LocalDate, walletId: String? = null): Map<String, Long>

    suspend fun getById(id: String): Transaction?

    /** Saves a new entry and returns its id. */
    suspend fun add(input: NewTransaction): String

    /** Replaces the editable fields of entry [id]. Entries linked to a group cannot be edited. */
    suspend fun update(id: String, input: NewTransaction)

    suspend fun delete(id: String)

    /** Puts back an entry removed by [delete] (undo). */
    suspend fun restore(transaction: Transaction)

    /**
     * What was picked the last time [payeeKey] was paid by QR code. For someone new it is the category and wallet of
     * the last payment to anyone, because some shops use a new account for every bill. Before the first payment it is
     * only the first wallet at a bank.
     */
    suspend fun suggestionFor(payeeKey: String?): PaymentSuggestion

    /**
     * The newest payment to ask "Đã chuyển chưa?" about, or null. One without an answer 24 hours after [markAsked] is
     * no longer asked about: its entry stays, and stays [Transaction.isAwaitingPayment].
     */
    fun observeAwaitingPayment(): Flow<Transaction?>

    /** The person has seen the question about entry [id]. Only the first time counts. */
    suspend fun markAsked(id: String)

    /** The money of entry [id] was sent. */
    suspend fun confirmPaid(id: String)

    /** Built-in categories first, then the ones the user added, oldest first. */
    fun observeCategories(): Flow<List<Category>>

    /**
     * Adds a category. [name] is trimmed, must be 1..[Category.MAX_NAME_LENGTH] characters and
     * not already used (ignoring case) by another added category of the same [type].
     */
    suspend fun addCategory(type: TransactionType, name: String, icon: CategoryIcon? = null): Category

    /**
     * Renames a category the user added and sets its [icon]. [name] follows the rules of [addCategory]; the
     * category's own current name does not count as taken. Built-in categories cannot be changed.
     */
    suspend fun updateCategory(category: Category, name: String, icon: CategoryIcon?): Category

    /**
     * Deletes a category the user added. Its entries move to the built-in "Khác" of the same
     * type and its budget is removed. Built-in categories cannot be deleted.
     */
    suspend fun deleteCategory(category: Category)

    /** The limits that apply in [month]; category limits in the order of [observeCategories]. */
    fun observeBudgets(month: YearMonth, walletId: String? = null, startDay: Int = 1): Flow<MonthBudgets> =
        observeBudgets(BudgetSpan.month(month), walletId, startDay)

    /** The limits that apply in [span] (a week, month, quarter or year); each kind has its own limits. */
    fun observeBudgets(span: BudgetSpan, walletId: String? = null, startDay: Int = 1): Flow<MonthBudgets>

    /**
     * Sets the limit of [categoryId] (an expense category, or [Budget.ALL_EXPENSES_ID]) to [amount] (> 0) from
     * month [from] on. Earlier months keep the limit they had; any change already set for a later month goes.
     */
    suspend fun setBudget(
        categoryId: String,
        amount: Long,
        from: YearMonth,
        walletId: String? = null,
        rollover: Boolean = false
    ) = setBudget(categoryId, amount, BudgetSpan.month(from), walletId, rollover)

    /** As the month version, for limits that run a period of [from]'s kind. */
    suspend fun setBudget(
        categoryId: String,
        amount: Long,
        from: BudgetSpan,
        walletId: String? = null,
        rollover: Boolean = false
    )

    /** Ends the limit of [categoryId] from month [from] on; earlier months keep theirs. */
    suspend fun removeBudget(categoryId: String, from: YearMonth, walletId: String? = null) =
        removeBudget(categoryId, BudgetSpan.month(from), walletId)

    /** Ends the limit of [categoryId] from period [from] on, for limits of [from]'s kind. */
    suspend fun removeBudget(categoryId: String, from: BudgetSpan, walletId: String? = null)
}
