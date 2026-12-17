package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.model.MyGroupBalance
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * "Who owes whom" between me and each group fund, from the same calculation as the group screen,
 * so the debts tab and the group tab always agree.
 */
object MyGroupBalances {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(repository: GroupRepository): Flow<List<MyGroupBalance>> =
        repository.observeGroups().flatMapLatest { groups ->
            if (groups.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(
                    groups.map { summary ->
                        val id = summary.group.id
                        combine(
                            repository.observeMembers(id),
                            repository.observeContributions(id),
                            repository.observeExpenses(id)
                        ) { members, contributions, expenses ->
                            val me = members.firstOrNull { it.isMe }
                            val balance = GroupBalanceCalculator.calculate(members, contributions, expenses)
                            MyGroupBalance(summary.group, me?.let { balance.perMember[it.id] } ?: 0L)
                        }
                    }
                ) { it.toList() }
            }
        }
}
