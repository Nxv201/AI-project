package com.nxv.fundmate.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.nxv.fundmate.feature.groups.GroupsPlaceholderScreen
import com.nxv.fundmate.feature.ledger.AddTransactionRoute as AddTransactionScreenRoute
import com.nxv.fundmate.feature.ledger.LedgerRoute as LedgerScreenRoute

@Composable
fun FundMateNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = LedgerRoute, modifier = modifier) {
        composable<LedgerRoute> {
            LedgerScreenRoute(onAddClick = { navController.navigate(AddTransactionRoute) })
        }
        composable<GroupsRoute> {
            GroupsPlaceholderScreen()
        }
        composable<AddTransactionRoute> {
            AddTransactionScreenRoute(
                onBack = navController::popBackStack,
                onSaved = navController::popBackStack
            )
        }
    }
}
