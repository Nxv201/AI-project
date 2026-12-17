package com.nxv.fundmate.feature.ledger

import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import java.time.YearMonth

sealed interface LedgerUiState {
    data object Loading : LedgerUiState

    data class Success(val month: YearMonth, val summary: MonthSummary, val items: List<Transaction>) : LedgerUiState
}
