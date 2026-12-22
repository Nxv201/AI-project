package com.nxv.fundmate.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nxv.fundmate.R
import kotlin.reflect.KClass

private enum class TopLevelTab(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    PERSONAL(
        LedgerRoute,
        LedgerRoute::class,
        R.string.tab_personal,
        Icons.Outlined.AccountBalanceWallet,
        Icons.Filled.AccountBalanceWallet
    ),
    GROUPS(GroupsRoute, GroupsRoute::class, R.string.tab_groups, Icons.Outlined.Groups, Icons.Filled.Groups),
    DEBTS(DebtsRoute, DebtsRoute::class, R.string.tab_debts, Icons.Outlined.SwapHoriz, Icons.Filled.SwapHoriz),
    SAVINGS(SavingsRoute, SavingsRoute::class, R.string.tab_savings, Icons.Outlined.Savings, Icons.Filled.Savings)
}

/**
 * App shell: bottom bar with the top-level tabs, hidden on detail screens. [onFirstScreenLoaded] is called once the
 * personal ledger, where the app opens, has its data.
 */
@Composable
fun FundMateApp(onFirstScreenLoaded: () -> Unit = {}) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val currentTab = TopLevelTab.entries.firstOrNull { tab ->
        destination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true
    }

    Scaffold(
        bottomBar = {
            if (currentTab != null) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = DIVIDER_ALPHA))
                    FundMateNavigationBar(currentTab) { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }
        }
    ) { padding ->
        // Screens have their own Scaffold; consume the insets handled here so they are not applied twice.
        FundMateNavHost(
            navController = navController,
            onLedgerLoaded = onFirstScreenLoaded,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        )
    }
}

private const val DIVIDER_ALPHA = 0.5f

/** White bar; the chosen tab gets a filled icon on a mint pill and the brand green label, as in the mockup. */
@Composable
private fun FundMateNavigationBar(currentTab: TopLevelTab?, onSelect: (TopLevelTab) -> Unit) {
    val selectedColor = MaterialTheme.colorScheme.onPrimaryContainer
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        TopLevelTab.entries.forEach { tab ->
            val selected = tab == currentTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                label = {
                    Text(
                        stringResource(tab.label),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = selectedColor,
                    selectedTextColor = selectedColor,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}
