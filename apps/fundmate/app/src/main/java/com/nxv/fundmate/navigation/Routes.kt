package com.nxv.fundmate.navigation

import kotlinx.serialization.Serializable

@Serializable
data object LedgerRoute

@Serializable
data object GroupsRoute

@Serializable
data object DebtsRoute

@Serializable
data object AddDebtRoute

@Serializable
data object SavingsRoute

@Serializable
data object ScanRoute

// AddTransactionViewModel reads `initialDate` ("2026-12-20", null = today): "+" on a calendar day starts there.
// It also reads `qr`, the text of a scanned payment code: the form starts with its payee and amount.
@Serializable
data class AddTransactionRoute(val initialDate: String? = null, val qr: String? = null)

// AddTransactionViewModel reads `transactionId` (AddTransactionViewModel.KEY_TRANSACTION_ID).
@Serializable
data class EditTransactionRoute(val transactionId: String)

@Serializable
data object BudgetsRoute

// BudgetDetailViewModel reads `categoryId` (a category id or "ALL_EXPENSES"), `month` ("2026-12") and
// `walletId` (null = limits on every wallet).
@Serializable
data class BudgetDetailRoute(val categoryId: String, val month: String, val walletId: String? = null)

// WalletsViewModel reads `adjustWalletId`: when set, the screen opens on "Điều chỉnh số dư" for that wallet.
@Serializable
data class WalletsRoute(val adjustWalletId: String? = null)

@Serializable
data object CreateGroupRoute

// GroupFormViewModel reads `groupId` and what the form starts with: `addRow` an empty line for somebody new, `renameId`
// the cursor on that member's name, `leaveId` that member taken off the list, `bringBackId` that member back on it.
@Serializable
data class EditGroupRoute(
    val groupId: String,
    val addRow: Boolean = false,
    val renameId: String? = null,
    val leaveId: String? = null,
    val bringBackId: String? = null
)

// ViewModels read `groupId` from SavedStateHandle: Navigation stores route properties under their names.
@Serializable
data class GroupDetailRoute(val groupId: String)

// AddContributionViewModel also reads `contributionId` or `incomeId`: when set, the form edits that contribution, or
// that income (a group expense). Else, with `forMemberId` the form starts with that member picked, and `owed` as the
// amount unless it is 0.
@Serializable
data class AddContributionRoute(
    val groupId: String,
    val contributionId: String? = null,
    val forMemberId: String? = null,
    val owed: Long = 0,
    val incomeId: String? = null
)

// PayoutViewModel also reads `forMemberId`, who gets money back, or `contributionId`, the payout to edit: exactly one.
@Serializable
data class PayoutRoute(val groupId: String, val forMemberId: String? = null, val contributionId: String? = null)

// AddExpenseViewModel also reads `expenseId`: when set, the form edits that expense.
@Serializable
data class AddExpenseRoute(val groupId: String, val expenseId: String? = null)
