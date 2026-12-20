package com.nxv.fundmate.feature.budget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetDetail
import com.nxv.fundmate.core.model.BudgetPeriod
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthBudgets
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.preferences.BudgetSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** [category] null is "Tất cả khoản chi". [detail] is null until the data has loaded. */
data class BudgetDetailUiState(
    val month: YearMonth,
    val today: LocalDate,
    val categoryId: String,
    val category: Category? = null,
    val detail: BudgetDetail? = null,
    /** Set for the limit of one wallet. */
    val walletName: String? = null,
    /** Part of the limit carried over from the month before. */
    val carried: Long = 0
)

/**
 * Detail of one limit in one month. The route passes [KEY_CATEGORY_ID] (a category id or
 * [Budget.ALL_EXPENSES_ID]) and [KEY_MONTH] ("2026-12").
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: LedgerRepository,
    budgetSettings: BudgetSettings,
    walletRepository: WalletRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    private val today: LocalDate = timeProvider.today()
    private val categoryId: String = checkNotNull(savedStateHandle[KEY_CATEGORY_ID])
    private val month: YearMonth = savedStateHandle.get<String>(KEY_MONTH)?.let(YearMonth::parse)
        ?: YearMonth.from(today)
    private val walletId: String? = savedStateHandle[KEY_WALLET]

    val uiState: StateFlow<BudgetDetailUiState> = budgetSettings.startDay.flatMapLatest { startDay ->
        val period = BudgetPeriod.month(month, startDay)
        combine(
            repository.observeCategories(),
            repository.observeBudgets(month, walletId, startDay),
            repository.observeBetween(period.start, period.end),
            walletRepository.observeBalances()
        ) { categories, budgets, all, wallets ->
            val items = if (walletId == null) all else all.filter { it.walletId == walletId }
            val walletName = walletId?.let { id -> wallets.firstOrNull { it.wallet.id == id }?.wallet?.name }
            Loaded(categories, budgets, items, period, walletName)
        }
    }.map { loaded ->
        val limit = if (categoryId == Budget.ALL_EXPENSES_ID) {
            loaded.budgets.overall
        } else {
            loaded.budgets.categories.firstOrNull { it.category.id == categoryId }?.amount
        }
        BudgetDetailUiState(
            month = month,
            today = today,
            categoryId = categoryId,
            category = loaded.categories.firstOrNull { it.id == categoryId },
            detail = BudgetDetail.of(categoryId, limit, loaded.items, loaded.period, today),
            walletName = loaded.walletName,
            carried = loaded.budgets.carried[categoryId] ?: 0L
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BudgetDetailUiState(month, today, categoryId))

    private data class Loaded(
        val categories: List<Category>,
        val budgets: MonthBudgets,
        val items: List<Transaction>,
        val period: BudgetPeriod,
        val walletName: String?
    )

    companion object {
        const val KEY_CATEGORY_ID = "categoryId"
        const val KEY_MONTH = "month"
        const val KEY_WALLET = "walletId"
    }
}
