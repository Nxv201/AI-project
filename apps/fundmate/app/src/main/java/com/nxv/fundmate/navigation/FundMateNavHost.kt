package com.nxv.fundmate.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.feature.budget.BudgetDetailRoute as BudgetDetailScreenRoute
import com.nxv.fundmate.feature.budget.BudgetRoute
import com.nxv.fundmate.feature.debts.AddDebtRoute as AddDebtScreenRoute
import com.nxv.fundmate.feature.debts.DebtsRoute as DebtsScreenRoute
import com.nxv.fundmate.feature.groups.AddContributionRoute as AddContributionScreenRoute
import com.nxv.fundmate.feature.groups.AddExpenseRoute as AddExpenseScreenRoute
import com.nxv.fundmate.feature.groups.GroupDetailActions
import com.nxv.fundmate.feature.groups.GroupDetailRoute as GroupDetailScreenRoute
import com.nxv.fundmate.feature.groups.GroupFormRoute
import com.nxv.fundmate.feature.groups.GroupListRoute
import com.nxv.fundmate.feature.groups.PayoutRoute as PayoutScreenRoute
import com.nxv.fundmate.feature.ledger.AddTransactionRoute as AddTransactionScreenRoute
import com.nxv.fundmate.feature.ledger.LedgerRoute as LedgerScreenRoute
import com.nxv.fundmate.feature.savings.SavingsRoute as SavingsScreenRoute
import com.nxv.fundmate.feature.scan.ScanRoute as ScanScreenRoute
import com.nxv.fundmate.feature.wallets.WalletsRoute as WalletsScreenRoute

private const val ENTER_MILLIS = 150
private const val EXIT_MILLIS = 100

@Composable
fun FundMateNavHost(navController: NavHostController, onLedgerLoaded: () -> Unit, modifier: Modifier = Modifier) {
    NavHost(
        navController = navController,
        startDestination = LedgerRoute,
        modifier = modifier,
        // Navigation's default is a 700ms cross-fade, which feels laggy; a short fade keeps it smooth but quick.
        enterTransition = { fadeIn(tween(ENTER_MILLIS)) },
        exitTransition = { fadeOut(tween(EXIT_MILLIS)) },
        popEnterTransition = { fadeIn(tween(ENTER_MILLIS)) },
        popExitTransition = { fadeOut(tween(EXIT_MILLIS)) }
    ) {
        composable<LedgerRoute> {
            LedgerScreenRoute(
                onAddClick = { navController.navigate(AddTransactionRoute()) },
                onScanClick = { navController.navigate(ScanRoute) },
                onAddOnDate = { navController.navigate(AddTransactionRoute(initialDate = it.toString())) },
                onEditClick = { navController.navigate(EditTransactionRoute(it)) },
                onBudgetsClick = { navController.navigate(BudgetsRoute) },
                onWalletsClick = { navController.navigate(WalletsRoute()) },
                onAdjustCashClick = { navController.navigate(WalletsRoute(adjustWalletId = Wallet.DEFAULT_ID)) },
                onLoaded = onLedgerLoaded
            )
        }
        composable<WalletsRoute> {
            WalletsScreenRoute(onBack = navController::popBackStack)
        }
        budgetScreens(navController)
        transactionForms(navController)

        composable<DebtsRoute> {
            DebtsScreenRoute(onAddClick = { navController.navigate(AddDebtRoute) })
        }
        composable<AddDebtRoute> {
            AddDebtScreenRoute(onBack = navController::popBackStack)
        }

        composable<SavingsRoute> {
            SavingsScreenRoute()
        }

        groupScreens(navController)
    }
}

/** Budgets and the detail of one limit. */
private fun NavGraphBuilder.budgetScreens(navController: NavHostController) {
    composable<BudgetsRoute> {
        BudgetRoute(
            onBack = navController::popBackStack,
            onOpenDetail = { categoryId, span, walletId ->
                navController.navigate(BudgetDetailRoute(categoryId, span.toString(), walletId))
            }
        )
    }
    composable<BudgetDetailRoute> {
        BudgetDetailScreenRoute(
            onBack = navController::popBackStack,
            onEditTransaction = { navController.navigate(EditTransactionRoute(it)) }
        )
    }
}

/** Scanning a QR code, and the form that adds or edits an entry. */
private fun NavGraphBuilder.transactionForms(navController: NavHostController) {
    composable<ScanRoute> {
        // The form takes the scanner's place, so Back and "Lưu" lead to the ledger.
        fun openForm(route: AddTransactionRoute) = navController.navigate(route) {
            popUpTo<ScanRoute> { inclusive = true }
        }
        ScanScreenRoute(
            onBack = navController::popBackStack,
            onCode = { openForm(AddTransactionRoute(qr = it)) },
            onManual = { openForm(AddTransactionRoute()) }
        )
    }
    composable<AddTransactionRoute> {
        AddTransactionScreenRoute(
            onBack = navController::popBackStack,
            onSaved = navController::popBackStack
        )
    }
    composable<EditTransactionRoute> {
        AddTransactionScreenRoute(
            onBack = navController::popBackStack,
            onSaved = navController::popBackStack
        )
    }
}

/** The groups, one group, and the forms that write to it. */
private fun NavGraphBuilder.groupScreens(navController: NavHostController) {
    composable<GroupsRoute> {
        GroupListRoute(
            onGroupClick = { navController.navigate(GroupDetailRoute(it)) },
            onCreateClick = { navController.navigate(CreateGroupRoute) }
        )
    }
    composable<CreateGroupRoute> {
        GroupFormRoute(
            onBack = navController::popBackStack,
            onSaved = { groupId ->
                // Replace the form with the new group's page, so Back returns to the list.
                navController.navigate(GroupDetailRoute(groupId)) {
                    popUpTo<GroupsRoute>()
                }
            }
        )
    }
    composable<EditGroupRoute> {
        GroupFormRoute(onBack = navController::popBackStack, onSaved = { navController.popBackStack() })
    }
    composable<GroupDetailRoute> {
        val actions = remember(navController) {
            GroupDetailActions(
                onEdit = navController::openEditForm,
                onEditGroup = { groupId, addRow -> navController.navigate(EditGroupRoute(groupId, addRow)) },
                onContributeFor = { member, owed ->
                    navController.navigate(
                        AddContributionRoute(member.groupId, forMemberId = member.id, owed = owed)
                    )
                },
                onPayOut = { navController.navigate(PayoutRoute(it.groupId, forMemberId = it.id)) },
                onRename = { navController.navigate(EditGroupRoute(it.groupId, renameId = it.id)) },
                onLeave = { navController.navigate(EditGroupRoute(it.groupId, leaveId = it.id)) },
                onBringBack = { navController.navigate(EditGroupRoute(it.groupId, bringBackId = it.id)) }
            )
        }
        GroupDetailScreenRoute(
            onBack = navController::popBackStack,
            onContribute = { navController.navigate(AddContributionRoute(it)) },
            onAddExpense = { navController.navigate(AddExpenseRoute(it)) },
            actions = actions
        )
    }
    composable<AddContributionRoute> {
        AddContributionScreenRoute(onBack = navController::popBackStack)
    }
    composable<PayoutRoute> {
        PayoutScreenRoute(onBack = navController::popBackStack)
    }
    composable<AddExpenseRoute> {
        AddExpenseScreenRoute(onBack = navController::popBackStack)
    }
}

private fun NavHostController.openEditForm(item: GroupHistoryItem) = when (item) {
    is GroupHistoryItem.ContributionItem -> with(item.contribution) {
        navigate(if (isPayout) PayoutRoute(groupId, contributionId = id) else AddContributionRoute(groupId, id))
    }

    is GroupHistoryItem.ExpenseItem -> with(item.expense) {
        when (kind) {
            GroupExpenseKind.EXPENSE -> navigate(AddExpenseRoute(groupId, id))

            GroupExpenseKind.INCOME -> navigate(AddContributionRoute(groupId, incomeId = id))

            // Follows from the balance on that day: it can only be deleted.
            GroupExpenseKind.SHARE_OUT -> Unit
        }
    }
}
