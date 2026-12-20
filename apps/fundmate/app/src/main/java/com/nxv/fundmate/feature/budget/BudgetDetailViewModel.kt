package com.nxv.fundmate.feature.budget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetDetail
import com.nxv.fundmate.core.model.BudgetPeriod
import com.nxv.fundmate.core.model.Category
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** [category] null is "Tất cả khoản chi". [detail] is null until the data has loaded. */
data class BudgetDetailUiState(
    val month: YearMonth,
    val today: LocalDate,
    val categoryId: String,
    val category: Category? = null,
    val detail: BudgetDetail? = null
)

/**
 * Detail of one limit in one month. The route passes [KEY_CATEGORY_ID] (a category id or
 * [Budget.ALL_EXPENSES_ID]) and [KEY_MONTH] ("2026-12").
 */
@HiltViewModel
class BudgetDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: LedgerRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    private val today: LocalDate = timeProvider.today()
    private val categoryId: String = checkNotNull(savedStateHandle[KEY_CATEGORY_ID])
    private val month: YearMonth = savedStateHandle.get<String>(KEY_MONTH)?.let(YearMonth::parse)
        ?: YearMonth.from(today)

    val uiState: StateFlow<BudgetDetailUiState> = combine(
        repository.observeCategories(),
        repository.observeBudgets(month),
        repository.observeMonth(month)
    ) { categories, budgets, items ->
        val limit = if (categoryId == Budget.ALL_EXPENSES_ID) {
            budgets.overall
        } else {
            budgets.categories.firstOrNull { it.category.id == categoryId }?.amount
        }
        BudgetDetailUiState(
            month = month,
            today = today,
            categoryId = categoryId,
            category = categories.firstOrNull { it.id == categoryId },
            detail = BudgetDetail.of(categoryId, limit, items, BudgetPeriod.month(month), today)
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BudgetDetailUiState(month, today, categoryId))

    companion object {
        const val KEY_CATEGORY_ID = "categoryId"
        const val KEY_MONTH = "month"
    }
}
