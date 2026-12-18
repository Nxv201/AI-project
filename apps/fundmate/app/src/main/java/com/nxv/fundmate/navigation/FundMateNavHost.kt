package com.nxv.fundmate.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.feature.budget.BudgetRoute
import com.nxv.fundmate.feature.debts.AddDebtRoute as AddDebtScreenRoute
import com.nxv.fundmate.feature.debts.DebtsRoute as DebtsScreenRoute
import com.nxv.fundmate.feature.groups.AddContributionRoute as AddContributionScreenRoute
import com.nxv.fundmate.feature.groups.AddExpenseRoute as AddExpenseScreenRoute
import com.nxv.fundmate.feature.groups.CreateGroupRoute as CreateGroupScreenRoute
import com.nxv.fundmate.feature.groups.GroupDetailRoute as GroupDetailScreenRoute
import com.nxv.fundmate.feature.groups.GroupListRoute
import com.nxv.fundmate.feature.ledger.AddTransactionRoute as AddTransactionScreenRoute
import com.nxv.fundmate.feature.ledger.LedgerRoute as LedgerScreenRoute
import com.nxv.fundmate.feature.savings.SavingsRoute as SavingsScreenRoute
import com.nxv.fundmate.feature.wallets.WalletsRoute as WalletsScreenRoute

@Composable
fun FundMateNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = LedgerRoute, modifier = modifier) {
        composable<LedgerRoute> {
            LedgerScreenRoute(
                onAddClick = { navController.navigate(AddTransactionRoute) },
                onEditClick = { navController.navigate(EditTransactionRoute(it)) },
                onBudgetsClick = { navController.navigate(BudgetsRoute) },
                onWalletsClick = { navController.navigate(WalletsRoute()) },
                onAdjustCashClick = { navController.navigate(WalletsRoute(adjustWalletId = Wallet.DEFAULT_ID)) }
            )
        }
        composable<WalletsRoute> {
            WalletsScreenRoute(onBack = navController::popBackStack)
        }
        composable<BudgetsRoute> {
            BudgetRoute(onBack = navController::popBackStack)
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

        composable<DebtsRoute> {
            DebtsScreenRoute(onAddClick = { navController.navigate(AddDebtRoute) })
        }
        composable<AddDebtRoute> {
            AddDebtScreenRoute(onBack = navController::popBackStack)
        }

        composable<SavingsRoute> {
            SavingsScreenRoute()
        }

        composable<GroupsRoute> {
            GroupListRoute(
                onGroupClick = { navController.navigate(GroupDetailRoute(it)) },
                onCreateClick = { navController.navigate(CreateGroupRoute) }
            )
        }
        composable<CreateGroupRoute> {
            CreateGroupScreenRoute(
                onBack = navController::popBackStack,
                onCreated = { groupId ->
                    // Replace the form with the new group's page, so Back returns to the list.
                    navController.navigate(GroupDetailRoute(groupId)) {
                        popUpTo<GroupsRoute>()
                    }
                }
            )
        }
        composable<GroupDetailRoute> {
            GroupDetailScreenRoute(
                onBack = navController::popBackStack,
                onContribute = { navController.navigate(AddContributionRoute(it)) },
                onAddExpense = { navController.navigate(AddExpenseRoute(it)) }
            )
        }
        composable<AddContributionRoute> {
            AddContributionScreenRoute(onBack = navController::popBackStack)
        }
        composable<AddExpenseRoute> {
            AddExpenseScreenRoute(onBack = navController::popBackStack)
        }
    }
}
