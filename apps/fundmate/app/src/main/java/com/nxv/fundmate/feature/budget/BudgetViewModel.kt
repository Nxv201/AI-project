package com.nxv.fundmate.feature.budget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetOverview
import com.nxv.fundmate.core.model.BudgetPeriod
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthBudgets
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.preferences.BudgetSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One tile of the category grid in the editor; [category] null is "Tất cả khoản chi". */
data class BudgetChoice(val id: String, val category: Category?, val taken: Boolean)

/**
 * The create / edit sheet. [editingId] is the limit being changed (null when creating). [selectedId] is the
 * picked tile. [fromNextMonth] applies the limit from the month after the one on screen. [suggestion] is the
 * average spending of the three months before, for the picked tile (null when there was none).
 */
data class BudgetEditorState(
    val editingId: String?,
    val choices: List<BudgetChoice>,
    val selectedId: String?,
    val amountText: String,
    val fromNextMonth: Boolean,
    val canPickNextMonth: Boolean,
    val suggestion: Long?,
    /** "Cộng dồn phần dư": what is left at the end of a month is added to the next one. */
    val rollover: Boolean = false,
    val showCategoryError: Boolean = false,
    val showAmountError: Boolean = false
)

data class BudgetUiState(
    val month: YearMonth,
    val today: LocalDate,
    val overview: BudgetOverview? = null,
    val canGoNext: Boolean = false,
    /** Past months are read-only: a change from a past month would rewrite the months after it. */
    val canEdit: Boolean = true,
    val editor: BudgetEditorState? = null,
    /** The day budget months start on (1 = calendar months). */
    val startDay: Int = 1,
    /** Wallets to pick from (empty with only one wallet); each keeps its own limits. */
    val wallets: List<Wallet> = emptyList(),
    /** The wallet on screen; null is "Tất cả ví" (limits on spending from every wallet). */
    val walletId: String? = null,
    /** "Báo khi vượt ngân sách". */
    val alertsEnabled: Boolean = true,
    /** The period on screen; [month] is the month it starts in. */
    val span: BudgetSpan = BudgetSpan.month(month)
)

/** A limit removed with "Xoá", kept for the "Hoàn tác" snackbar. */
data class RemovedBudget(
    val categoryId: String,
    val category: Category?,
    val amount: Long,
    val span: BudgetSpan,
    val walletId: String? = null,
    val rollover: Boolean = false
)

/**
 * Budgets screen: the month's overview (can-spend gauge, totals, one row per limit) and the create / edit sheet.
 * The month and the sheet's draft live in [SavedStateHandle], so they survive rotation and process death.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
@Suppress("TooManyFunctions") // One handler per control on the screen and in the sheet.
class BudgetViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: LedgerRepository,
    private val budgetSettings: BudgetSettings,
    walletRepository: WalletRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    private val today: LocalDate = timeProvider.today()

    /** The period picked with ‹ › ([BudgetSpan.toString] form); null is the one today is in. */
    private val pickedMonth = savedStateHandle.getStateFlow<String?>(KEY_MONTH, null)

    private val kind = savedStateHandle.getStateFlow(KEY_KIND, BudgetPeriodKind.MONTH.name)
        .map { name -> BudgetPeriodKind.entries.firstOrNull { it.name == name } ?: BudgetPeriodKind.MONTH }

    private val activeWallets = walletRepository.observeBalances()
        .map { balances -> balances.map { it.wallet }.filterNot { it.archived } }

    private val scope = combine(
        pickedMonth,
        budgetSettings.startDay,
        savedStateHandle.getStateFlow<String?>(KEY_WALLET, null),
        activeWallets,
        budgetSettings.alertsEnabled
    ) { picked, startDay, wallet, wallets, alerts ->
        // A wallet that was archived or deleted falls back to "Tất cả ví".
        Scope(picked, startDay, wallet?.takeIf { id -> wallets.any { it.id == id } }, wallets, alerts)
    }.combine(kind) { scope, kind -> scope.copy(kind = kind) }

    private val draft = combine(
        savedStateHandle.getStateFlow(KEY_OPEN, false),
        savedStateHandle.getStateFlow<String?>(KEY_EDITING, null),
        savedStateHandle.getStateFlow<String?>(KEY_SELECTED, null),
        savedStateHandle.getStateFlow(KEY_AMOUNT, ""),
        savedStateHandle.getStateFlow(KEY_NEXT, false)
    ) { open, editing, selected, amount, next -> Draft(open, editing, selected, amount, next) }
        .combine(savedStateHandle.getStateFlow(KEY_ROLLOVER, false)) { draft, rollover ->
            draft.copy(rollover = rollover)
        }

    private val errors = combine(
        savedStateHandle.getStateFlow(KEY_CATEGORY_ERROR, false),
        savedStateHandle.getStateFlow(KEY_AMOUNT_ERROR, false),
        ::Pair
    )

    val uiState: StateFlow<BudgetUiState> = scope
        .flatMapLatest { scope ->
            val startDay = scope.startDay
            val walletId = scope.walletId
            val current = BudgetSpan.of(scope.kind, today, startDay)
            val span = scope.picked?.let(::parseSpan)?.takeIf { it.kind == scope.kind } ?: current
            val period = span.period(startDay)
            val data = combine(
                repository.observeCategories(),
                repository.observeBudgets(span, walletId, startDay),
                spending(period, walletId),
                averages(span, startDay, walletId)
            ) { categories, budgets, items, averages ->
                Data(categories, budgets, MonthSummary.from(items), averages)
            }
            combine(data, draft, errors) { d, draft, (categoryError, amountError) ->
                val canEdit = span >= current
                val canPickNext = span < current + PERIODS_AHEAD
                BudgetUiState(
                    month = span.yearMonth,
                    today = today,
                    span = span,
                    overview = BudgetOverview.of(d.budgets, d.summary, period, today),
                    canGoNext = canPickNext,
                    canEdit = canEdit,
                    editor = editorState(d, draft, canPickNext, categoryError, amountError)
                        .takeIf { draft.open && canEdit },
                    startDay = startDay,
                    wallets = scope.wallets.takeIf { it.size > 1 }.orEmpty(),
                    walletId = walletId,
                    alertsEnabled = scope.alertsEnabled
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BudgetUiState(YearMonth.from(today), today))

    private val _lastRemoved = MutableStateFlow<RemovedBudget?>(null)
    val lastRemoved: StateFlow<RemovedBudget?> = _lastRemoved.asStateFlow()

    fun onPreviousMonth() = setSpan(uiState.value.span - 1)

    fun onNextMonth() {
        if (uiState.value.canGoNext) setSpan(uiState.value.span + 1)
    }

    /** Shows the limits that run by [kind] (week, month, quarter or year), from the period today is in. */
    fun onKindChange(kind: BudgetPeriodKind) {
        onDismiss()
        savedStateHandle[KEY_MONTH] = null
        savedStateHandle[KEY_KIND] = kind.name
    }

    fun onAlertsChange(enabled: Boolean) {
        viewModelScope.launch { budgetSettings.setAlertsEnabled(enabled) }
    }

    /** Shows the limits of [walletId] (null = "Tất cả ví"). */
    fun onWalletChange(walletId: String?) {
        onDismiss()
        savedStateHandle[KEY_WALLET] = walletId
    }

    /** Budget months start on [day] from now on; the screen goes back to the month today is in. */
    fun onStartDayChange(day: Int) {
        if (day !in 1..BudgetPeriod.MAX_START_DAY) return
        onDismiss()
        savedStateHandle[KEY_MONTH] = null
        viewModelScope.launch { budgetSettings.setStartDay(day) }
    }

    fun onCreate() = openEditor(editingId = null, selectedId = null, amount = null)

    /** Opens the sheet on the limit of [categoryId] ([Budget.ALL_EXPENSES_ID] for the overall one). */
    fun onEdit(categoryId: String) {
        val overview = uiState.value.overview ?: return
        val limit = if (categoryId == Budget.ALL_EXPENSES_ID) {
            overview.overall?.limit
        } else {
            overview.rows.firstOrNull { it.budget.category.id == categoryId }?.budget?.amount
        }
        // The sheet edits the limit as set; what was carried over is worked out again each month.
        val amount = limit?.let { it - (overview.carried[categoryId] ?: 0L) }
        openEditor(categoryId, categoryId, amount, rollover = categoryId in overview.rollover)
    }

    fun onRolloverChange(rollover: Boolean) {
        savedStateHandle[KEY_ROLLOVER] = rollover
    }

    fun onSelect(choice: BudgetChoice) {
        if (choice.taken) return
        savedStateHandle[KEY_SELECTED] = choice.id
        savedStateHandle[KEY_CATEGORY_ERROR] = false
    }

    fun onAmountChange(text: String) {
        savedStateHandle[KEY_AMOUNT] = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)
        savedStateHandle[KEY_AMOUNT_ERROR] = false
    }

    fun onUseSuggestion() {
        uiState.value.editor?.suggestion?.let { onAmountChange(it.toString()) }
    }

    fun onFromNextMonthChange(next: Boolean) {
        savedStateHandle[KEY_NEXT] = next && uiState.value.editor?.canPickNextMonth == true
    }

    /** Saves the limit; no tile or an empty / zero amount shows an error and saves nothing. */
    fun onSave() {
        val editor = uiState.value.editor ?: return
        val selected = editor.selectedId
        val amount = editor.amountText.toLongOrNull() ?: 0L
        savedStateHandle[KEY_CATEGORY_ERROR] = selected == null
        savedStateHandle[KEY_AMOUNT_ERROR] = amount <= 0
        if (selected == null || amount <= 0) return
        val from = uiState.value.span.let { if (editor.fromNextMonth) it + 1 else it }
        viewModelScope.launch {
            repository.setBudget(selected, amount, from, uiState.value.walletId, editor.rollover)
            onDismiss()
        }
    }

    /** Ends the limit of [categoryId] from the month on screen; "Hoàn tác" puts it back. */
    fun onRemove(categoryId: String) {
        val state = uiState.value
        val row = state.overview?.rows?.firstOrNull { it.budget.category.id == categoryId }
        val overview = state.overview
        val limit = if (categoryId == Budget.ALL_EXPENSES_ID) overview?.overall?.limit else row?.budget?.amount
        if (overview == null || limit == null || !state.canEdit) return
        val amount = limit - (overview.carried[categoryId] ?: 0L)
        val rollover = categoryId in overview.rollover
        viewModelScope.launch {
            repository.removeBudget(categoryId, state.span, state.walletId)
            _lastRemoved.value =
                RemovedBudget(categoryId, row?.budget?.category, amount, state.span, state.walletId, rollover)
            onDismiss()
        }
    }

    fun onUndoRemove() {
        val removed = _lastRemoved.value ?: return
        _lastRemoved.value = null
        viewModelScope.launch {
            repository.setBudget(removed.categoryId, removed.amount, removed.span, removed.walletId, removed.rollover)
        }
    }

    fun onRemovedShown() {
        _lastRemoved.value = null
    }

    fun onDismiss() {
        savedStateHandle[KEY_OPEN] = false
        savedStateHandle[KEY_EDITING] = null
        savedStateHandle[KEY_SELECTED] = null
        savedStateHandle[KEY_AMOUNT] = ""
        savedStateHandle[KEY_NEXT] = false
        savedStateHandle[KEY_ROLLOVER] = false
        savedStateHandle[KEY_CATEGORY_ERROR] = false
        savedStateHandle[KEY_AMOUNT_ERROR] = false
    }

    private fun setSpan(value: BudgetSpan) {
        onDismiss()
        savedStateHandle[KEY_MONTH] = value.toString()
    }

    private fun openEditor(editingId: String?, selectedId: String?, amount: Long?, rollover: Boolean = false) {
        if (!uiState.value.canEdit) return
        savedStateHandle[KEY_ROLLOVER] = rollover
        savedStateHandle[KEY_EDITING] = editingId
        savedStateHandle[KEY_SELECTED] = selectedId
        savedStateHandle[KEY_AMOUNT] = amount?.toString().orEmpty()
        savedStateHandle[KEY_NEXT] = false
        savedStateHandle[KEY_CATEGORY_ERROR] = false
        savedStateHandle[KEY_AMOUNT_ERROR] = false
        savedStateHandle[KEY_OPEN] = true
    }

    private fun editorState(
        data: Data,
        draft: Draft,
        canPickNext: Boolean,
        categoryError: Boolean,
        amountError: Boolean
    ): BudgetEditorState {
        val taken = data.budgets.categories.map { it.category.id }.toSet() +
            listOfNotNull(Budget.ALL_EXPENSES_ID.takeIf { data.budgets.overall != null })
        val all = listOf(BudgetChoice(Budget.ALL_EXPENSES_ID, null, Budget.ALL_EXPENSES_ID in taken)) +
            data.categories.filter { it.type == TransactionType.EXPENSE && !it.isAdjustment }
                .map { BudgetChoice(it.id, it, it.id in taken) }
        val choices = if (draft.editingId != null) {
            all.filter { it.id == draft.editingId }.map { it.copy(taken = false) }
        } else {
            all
        }
        return BudgetEditorState(
            editingId = draft.editingId,
            choices = choices,
            selectedId = draft.selectedId,
            amountText = draft.amount,
            fromNextMonth = draft.fromNext && canPickNext,
            canPickNextMonth = canPickNext,
            suggestion = draft.selectedId?.let { data.averages[it] }?.takeIf { it > 0 },
            rollover = draft.rollover,
            showCategoryError = categoryError,
            showAmountError = amountError
        )
    }

    /**
     * Average spending per period over the three periods before [span], per category id and for
     * [Budget.ALL_EXPENSES_ID], rounded down to a thousand đồng.
     */
    private fun averages(span: BudgetSpan, startDay: Int, walletId: String?) = combine(
        (1..SUGGESTION_MONTHS).map { spending((span - it).period(startDay), walletId) }
    ) { months ->
        val summaries = months.map { MonthSummary.from(it.toList()) }
        val byCategory = summaries.flatMap { it.expenseByCategory }
            .groupBy { it.category.id }
            .mapValues { (_, totals) -> roundDown(totals.sumOf { it.amount } / SUGGESTION_MONTHS) }
        byCategory + (Budget.ALL_EXPENSES_ID to roundDown(summaries.sumOf { it.expense } / SUGGESTION_MONTHS))
    }

    /** Entries of [period], only those of [walletId] when one is picked. */
    private fun spending(period: BudgetPeriod, walletId: String?) = repository.observeBetween(period.start, period.end)
        .map { items -> if (walletId == null) items else items.filter { it.walletId == walletId } }

    /** A saved period; the month-only form of older versions ("2026-12") still reads. */
    private fun parseSpan(value: String): BudgetSpan? = runCatching { BudgetSpan.parse(value) }
        .recoverCatching { BudgetSpan.month(YearMonth.parse(value)) }
        .getOrNull()

    private fun roundDown(amount: Long) = amount / ROUND_TO * ROUND_TO

    private data class Scope(
        val picked: String?,
        val startDay: Int,
        val walletId: String?,
        val wallets: List<Wallet>,
        val alertsEnabled: Boolean,
        val kind: BudgetPeriodKind = BudgetPeriodKind.MONTH
    )

    private data class Draft(
        val open: Boolean,
        val editingId: String?,
        val selectedId: String?,
        val amount: String,
        val fromNext: Boolean,
        val rollover: Boolean = false
    )

    private data class Data(
        val categories: List<Category>,
        val budgets: MonthBudgets,
        val summary: MonthSummary,
        val averages: Map<String, Long>
    )

    private companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val PERIODS_AHEAD = 1
        const val SUGGESTION_MONTHS = 3
        const val ROUND_TO = 1_000L
        const val KEY_MONTH = "month"
        const val KEY_WALLET = "wallet"
        const val KEY_KIND = "kind"
        const val KEY_OPEN = "editorOpen"
        const val KEY_EDITING = "editing"
        const val KEY_SELECTED = "selected"
        const val KEY_AMOUNT = "amount"
        const val KEY_NEXT = "fromNextMonth"
        const val KEY_ROLLOVER = "rollover"
        const val KEY_CATEGORY_ERROR = "categoryError"
        const val KEY_AMOUNT_ERROR = "amountError"
    }
}
