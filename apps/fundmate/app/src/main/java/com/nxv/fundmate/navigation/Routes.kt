package com.nxv.fundmate.navigation

import kotlinx.serialization.Serializable

@Serializable
data object LedgerRoute

@Serializable
data object GroupsRoute

@Serializable
data object AddTransactionRoute

@Serializable
data object CreateGroupRoute

// ViewModels read `groupId` from SavedStateHandle: Navigation stores route properties under their names.
@Serializable
data class GroupDetailRoute(val groupId: String)

@Serializable
data class AddContributionRoute(val groupId: String)

@Serializable
data class AddExpenseRoute(val groupId: String)
