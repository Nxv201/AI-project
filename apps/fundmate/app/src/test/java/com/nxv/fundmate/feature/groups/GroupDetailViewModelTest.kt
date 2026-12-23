package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.testing.FakeGroupAdminRepository
import com.nxv.fundmate.testing.FakeGroupRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.leave
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GroupDetailViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeGroupRepository()
    private val admin = FakeGroupAdminRepository(repository)
    private val day = LocalDate.of(2026, 12, 17)
    private val timeProvider = FakeTimeProvider(today = day)

    private fun viewModel(groupId: String) =
        GroupDetailViewModel(SavedStateHandle(mapOf("groupId" to groupId)), repository, admin, timeProvider)

    private suspend fun club(): String = repository.createGroup(
        NewGroup(
            "CLB cầu lông",
            listOf("Tôi", "An", "Bình", "Chi").mapIndexed { i, name ->
                NewMember(name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, isMe = i == 0)
            }
        )
    )

    @Test fun ac3_specExample() = runTest {
        val groupId = club()
        val members = repository.observeMembers(groupId).first()
        members.forEach { repository.addContribution(NewContribution(groupId, it.id, 200_000, day, "")) }
        repository.addExpense(NewGroupExpense(groupId, "Sân", 300_000, null, members.take(3).map { it.id }, day, ""))

        viewModel(groupId).uiState.test {
            val state = awaitItem() as GroupDetailUiState.Success
            assertEquals(500_000L, state.balance.fund)
            assertEquals(listOf(100_000L, 100_000L, 100_000L, 200_000L), members.map { state.balance.perMember[it.id] })
            assertEquals(5, state.history.size)
        }
    }

    @Test fun ac7_deleteExpenseRecomputesBalances() = runTest {
        val groupId = club()
        val members = repository.observeMembers(groupId).first()
        repository.addExpense(NewGroupExpense(groupId, "Cầu", 90_000, members[1].id, members.map { it.id }, day, ""))
        val vm = viewModel(groupId)

        vm.uiState.test {
            val before = awaitItem() as GroupDetailUiState.Success
            assertEquals(67_500L, before.balance.perMember[members[1].id])

            vm.onDelete(before.history)
            val after = awaitItem() as GroupDetailUiState.Success
            assertTrue(after.history.isEmpty())
            assertTrue(after.balance.perMember.values.all { it == 0L })
        }
    }

    @Test fun ac102_oneOfAFewSavedTogether_canBeDeletedAloneOrWithTheOthers() = runTest {
        val groupId = club()
        val members = repository.observeMembers(groupId).first()
        members.forEach { repository.addContribution(NewContribution(groupId, it.id, 200_000, day, "")) }
        repository.addExpense(NewGroupExpense(groupId, "Sân", 300_000, null, members.take(3).map { it.id }, day, ""))
        repository.addContributions(members.take(3).map { NewContribution(groupId, it.id, 250_000, day, "") })
        val vm = viewModel(groupId)

        vm.uiState.test {
            val before = awaitItem() as GroupDetailUiState.Success
            assertEquals(1_250_000L, before.balance.fund)
            val ofAn = before.history.filterIsInstance<GroupHistoryItem.ContributionItem>()
                .filter { it.contribution.memberId == members[1].id }
            val (wrong, right) = ofAn.partition { it.contribution.amount == 250_000L }

            // The first four were saved one at a time, and so was the expense.
            assertEquals(right, savedTogether(right.single(), before.history))
            val expense = before.history.single { it is GroupHistoryItem.ExpenseItem }
            assertEquals(listOf(expense), savedTogether(expense, before.history))

            val together = savedTogether(wrong.single(), before.history)
            assertEquals(3, together.size)
            vm.onDelete(wrong)
            assertEquals(1_000_000L, (awaitItem() as GroupDetailUiState.Success).balance.fund)
            vm.onDelete(together - wrong.toSet())
            val after = awaitItem() as GroupDetailUiState.Success
            assertEquals(500_000L, after.balance.fund)
            assertEquals(before.history - together.toSet(), after.history)
        }
    }

    /** Chi, who paid in 200.000, left. */
    private suspend fun clubChiLeft(): Pair<String, List<String>> {
        val groupId = club()
        val ids = repository.observeMembers(groupId).first().map { it.id }
        repository.addContribution(NewContribution(groupId, ids.last(), 200_000, day, ""))
        repository.leave(ids.last())
        return groupId to ids
    }

    @Test fun ac148_sharingOutABalance_happensOnce_howeverOftenItIsTapped() = runTest {
        val (groupId, ids) = clubChiLeft()
        val vm = viewModel(groupId)
        val sharing = CompletableDeferred<Unit>()
        admin.beforeShareOut = { sharing.await() }

        vm.uiState.test {
            assertEquals(200_000L, (awaitItem() as GroupDetailUiState.Success).balance.perMember[ids.last()])
            repeat(2) { vm.onShareOut(ids.last(), ids.take(3)) }
            sharing.complete(Unit)

            val after = awaitItem() as GroupDetailUiState.Success
            assertEquals(listOf(66_667L, 66_667L, 66_666L, 0L), ids.map { after.balance.perMember[it] })
            assertEquals(200_000L, after.balance.fund)
            assertEquals(2, after.history.size)
            expectNoEvents()

            // Deleted, it can be done again.
            vm.onDelete(after.history.filterIsInstance<GroupHistoryItem.ExpenseItem>())
            assertEquals(200_000L, (awaitItem() as GroupDetailUiState.Success).balance.perMember[ids.last()])
            vm.onShareOut(ids.last(), ids.take(1))
            assertEquals(200_000L, (awaitItem() as GroupDetailUiState.Success).balance.perMember[ids.first()])
        }
    }

    @Test fun ac148_leavingTheScreen_doesNotCallTheSharingOff() = runTest {
        val (groupId, ids) = clubChiLeft()
        val vm = viewModel(groupId)
        val sharing = CompletableDeferred<Unit>()
        admin.beforeShareOut = { sharing.await() }
        vm.onShareOut(ids.last(), ids.take(3))

        vm.viewModelScope.cancel()
        sharing.complete(Unit)

        assertEquals(1, repository.expenses.value.size)
    }

    @Test fun ac144_deletingTheGroup_endsTheScreen_withoutSayingItCannotBeFound() = runTest {
        val vm = viewModel(club())
        val deleting = CompletableDeferred<Unit>()
        admin.beforeDeleted = { deleting.await() }

        vm.uiState.test {
            assertTrue(awaitItem() is GroupDetailUiState.Success)

            vm.onDeleteGroup()
            vm.onDeleteGroup()
            assertEquals(GroupDetailUiState.Loading, awaitItem())
            assertTrue(repository.groups.value.isEmpty())
            expectNoEvents()

            deleting.complete(Unit)
            assertEquals(GroupDetailUiState.Deleted, awaitItem())
            expectNoEvents()
        }
    }

    @Test fun unknownGroupIsNotFound() = runTest {
        viewModel("nope").uiState.test {
            assertEquals(GroupDetailUiState.NotFound, awaitItem())
        }
    }

    @Test fun reportDate_isToday() {
        assertEquals(day, viewModel("g").reportDate())
    }
}
