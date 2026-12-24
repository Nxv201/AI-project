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

// GroupFormViewModel reads `groupId` and `addRow`: true opens the form with an empty line for somebody new.
@Serializable
data class EditGroupRoute(val groupId: String, val addRow: Boolean = false)

// ViewModels read `groupId` from SavedStateHandle: Navigation stores route properties under their names.
@Serializable
data class GroupDetailRoute(val groupId: String)

// AddContributionViewModel also reads `contributionId`: when set, the form edits that contribution.
@Serializable
data class AddContributionRoute(val groupId: String, val contributionId: String? = null)

// AddExpenseViewModel also reads `expenseId`: when set, the form edits that expense.
@Serializable
data class AddExpenseRoute(val groupId: String, val expenseId: String? = null)
