package com.nxv.fundmate.feature.ledger

import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.Transfer
import com.nxv.fundmate.core.model.Wallet
import java.time.LocalDate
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
        val transfers: List<TransferRow> = emptyList(),
        /** The wallet the list is narrowed to, or null for every wallet. */
        val walletFilter: String? = null,
        /** Wallets to filter by: those in use, plus the selected one. Empty when there is only one. */
        val filterWallets: List<Wallet> = emptyList(),
        /** Wallet name per id, shown on each entry when there is more than one wallet. */
        val walletNames: Map<String, String> = emptyMap(),
        /** "Is your cash balance right?": shown once while "Tiền mặt" is the only wallet. */
        val showBalanceHint: Boolean = false,
        /** The last day an entry can be copied to; null in previews, which use the device date. */
        val today: LocalDate? = null
    ) : LedgerUiState
}

/** A transfer with the names of its two wallets. */
data class TransferRow(val transfer: Transfer, val fromName: String, val toName: String)
