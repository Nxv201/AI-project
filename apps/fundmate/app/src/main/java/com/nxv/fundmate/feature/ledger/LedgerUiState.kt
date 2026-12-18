package com.nxv.fundmate.feature.ledger

import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.Transfer
import java.time.YearMonth

sealed interface LedgerUiState {
    data object Loading : LedgerUiState

    data class Success(
        val month: YearMonth,
        val summary: MonthSummary,
        val items: List<Transaction>,
        /** False on the current month: the ledger does not go into the future. */
        val canGoNext: Boolean = false,
        /** Every budget with this month's spending, including categories with nothing spent. */
        val budgets: List<BudgetStatus> = emptyList(),
        /** "Tổng các ví": what the wallets that count in the total hold now. */
        val walletsTotal: Long = 0,
        /** The month's transfers between wallets, newest first. Not part of [summary]. */
        val transfers: List<TransferRow> = emptyList()
    ) : LedgerUiState
}

/** A transfer with the names of its two wallets. */
data class TransferRow(val transfer: Transfer, val fromName: String, val toName: String)
