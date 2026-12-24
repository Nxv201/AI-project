package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupSummary
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

interface GroupRepository {
    /** All groups with their fund balance, newest first. */
    fun observeGroups(): Flow<List<GroupSummary>>

    fun observeGroup(groupId: String): Flow<Group?>

    /** Everyone the group ever had, also those who left, in [Member.position] order. */
    fun observeMembers(groupId: String): Flow<List<Member>>

    /** Newest first. With a [month], only the contributions dated in it are read. */
    fun observeContributions(groupId: String, month: YearMonth? = null): Flow<List<Contribution>>

    fun observeExpenses(groupId: String): Flow<List<GroupExpense>>

    suspend fun getContribution(id: String): Contribution?

    suspend fun getExpense(id: String): GroupExpense?

    /** Needs exactly one "me" and exactly one treasurer. Returns the new group id. */
    suspend fun createGroup(input: NewGroup): String

    /**
     * Saves every contribution or none of them, all for one group and all with the same createdAt, which is how the
     * ones saved together are found again. Money given back is a negative amount, saved on its own. When the member is
     * "me", also writes a personal entry linked to the contribution, as [NewContribution.personal] says: an expense for
     * what I pay in, an income for what I get back beyond what I paid out of pocket. Returns the new ids in the order
     * given.
     */
    suspend fun addContributions(inputs: List<NewContribution>): List<String>

    /**
     * Splits the amount equally among the participants: what they carry of an expense, or what each gets of money that
     * came in and is nobody's ([NewGroupExpense.kind]).
     */
    suspend fun addExpense(input: NewGroupExpense): String

    /**
     * Changes a contribution in place, within its group. My personal ledger follows: the linked entry is changed too,
     * added when the money is now mine, and removed when it is now someone else's. [NewContribution.personal] can move
     * it to another wallet, or remove it. Money given back stays that, and stays the same member's.
     */
    suspend fun updateContribution(id: String, input: NewContribution)

    /** Changes an expense in place, within its group and its kind, and splits it again from scratch. */
    suspend fun updateExpense(id: String, input: NewGroupExpense)

    /** Also removes the linked personal entries, if any. */
    suspend fun deleteContributions(ids: List<String>)

    suspend fun deleteExpense(id: String)
}
