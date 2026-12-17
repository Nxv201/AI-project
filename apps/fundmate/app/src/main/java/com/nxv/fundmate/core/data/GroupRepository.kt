package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupSummary
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import kotlinx.coroutines.flow.Flow

interface GroupRepository {
    /** All groups with their fund balance, newest first. */
    fun observeGroups(): Flow<List<GroupSummary>>

    fun observeGroup(groupId: String): Flow<Group?>

    /** Members in [Member.position] order. */
    fun observeMembers(groupId: String): Flow<List<Member>>

    fun observeContributions(groupId: String): Flow<List<Contribution>>

    fun observeExpenses(groupId: String): Flow<List<GroupExpense>>

    /** Needs exactly one "me" and exactly one treasurer. Returns the new group id. */
    suspend fun createGroup(input: NewGroup): String

    /** When the member is "me", also writes a personal expense linked to the contribution. */
    suspend fun addContribution(input: NewContribution): String

    /** Splits the amount equally among the participants. */
    suspend fun addExpense(input: NewGroupExpense): String

    /** Also removes the linked personal expense, if any. */
    suspend fun deleteContribution(id: String)

    suspend fun deleteExpense(id: String)
}
