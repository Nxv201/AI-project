package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.Category
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A month before any test date: a limit set from here applies to every month a test looks at. */
val EARLY_MONTH: YearMonth = YearMonth.of(2000, 1)

/** A month after any test date, to read limits set from [EARLY_MONTH]. */
private val LATE_MONTH: YearMonth = YearMonth.of(2099, 12)

/** Sets [category]'s limit for every month, as budgets worked before they had a start month. */
suspend fun LedgerRepository.setBudget(category: Category, amount: Long) = setBudget(category.id, amount, EARLY_MONTH)

/** The category limits set with [setBudget]. */
fun LedgerRepository.observeBudgets(): Flow<List<Budget>> = observeBudgets(LATE_MONTH).map { it.categories }
