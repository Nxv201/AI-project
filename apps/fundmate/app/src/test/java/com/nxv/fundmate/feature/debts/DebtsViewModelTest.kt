package com.nxv.fundmate.feature.debts

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewDebt
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.feature.groups.GroupDetailUiState
import com.nxv.fundmate.feature.groups.GroupDetailViewModel
import com.nxv.fundmate.testing.FakeDebtRepository
import com.nxv.fundmate.testing.FakeGroupAdminRepository
import com.nxv.fundmate.testing.FakeGroupRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.leave
import com.nxv.fundmate.testing.newIncome
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Release 3 criteria AC9-AC11 (see docs/plans/2026-12-17-personal-release-3.md). */
class DebtsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val debts = FakeDebtRepository()
    private val groups = FakeGroupRepository()
    private val admin = FakeGroupAdminRepository(groups)
    private val today = LocalDate.of(2026, 12, 17)

    /** With somebody looking at the tab: without that the data is not read. */
    private fun TestScope.viewModel(handle: SavedStateHandle = SavedStateHandle()): DebtsViewModel {
        val vm = DebtsViewModel(handle, debts, admin, FakeTimeProvider(today))
        backgroundScope.launch(mainDispatcherRule.dispatcher) { vm.uiState.collect {} }
        return vm
    }

    @Test fun ac9_lentAndBorrowed_showInTotals() = runTest {
        debts.addDebt(NewDebt("An", DebtDirection.LENT, 500_000, today, ""))
        debts.addDebt(NewDebt("Bình", DebtDirection.BORROWED, 1_000_000, today, ""))

        val state = viewModel().uiState.value

        assertEquals(500_000L, state.totals.owedToMe)
        assertEquals(1_000_000L, state.totals.iOwe)
        assertEquals(2, state.open.size)
    }

    @Test fun ac10_1_partialPayment_leavesRemaining() = runTest {
        debts.addDebt(NewDebt("An", DebtDirection.LENT, 500_000, today, ""))
        val vm = viewModel()
        vm.onSelect(vm.uiState.value.open.single())
        assertEquals("500000", vm.uiState.value.paymentText)

        vm.onPaymentChange("200000")
        vm.onRecordPayment()

        val debt = vm.uiState.value.open.single()
        assertEquals(300_000L, debt.remaining)
        assertEquals(300_000L, vm.uiState.value.totals.owedToMe)
        assertNull(vm.uiState.value.selected)
    }

    @Test fun ac10_2_fullPayment_movesToSettled_andOverpayIsRejected() = runTest {
        debts.addDebt(NewDebt("An", DebtDirection.LENT, 500_000, today, ""))
        val vm = viewModel()
        vm.onSelect(vm.uiState.value.open.single())

        vm.onPaymentChange("500001")
        vm.onRecordPayment()
        assertTrue(vm.uiState.value.showPaymentError)
        vm.onPaymentChange("0")
        vm.onRecordPayment()
        assertTrue(vm.uiState.value.showPaymentError)

        vm.onPaymentChange("500000")
        vm.onRecordPayment()

        assertTrue(vm.uiState.value.open.isEmpty())
        assertTrue(vm.uiState.value.settled.single().isSettled)
        assertEquals(0L, vm.uiState.value.totals.owedToMe)
    }

    @Test fun ac10_3_deleteNeedsConfirmation() = runTest {
        debts.addDebt(NewDebt("An", DebtDirection.LENT, 500_000, today, ""))
        val vm = viewModel()
        vm.onSelect(vm.uiState.value.open.single())
        vm.onDeleteRequest()
        assertTrue(vm.uiState.value.confirmDelete)
        assertEquals(1, debts.observeDebts().first().size)

        vm.onDeleteConfirm()

        assertTrue(debts.observeDebts().first().isEmpty())
        assertFalse(vm.uiState.value.confirmDelete)
    }

    @Test fun ac11_groupBalances_ofMe_areShownAndCounted() = runTest {
        val groupId = groups.createGroup(
            NewGroup(
                "CLB",
                listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true), NewMember("An", MemberRole.MEMBER, false))
            )
        )
        val members = groups.observeMembers(groupId).first()
        groups.addContribution(NewContribution(groupId, members[1].id, 300_000, today, ""))
        // 200.000 court from the fund for both: I owe the fund 100.000.
        groups.addExpense(NewGroupExpense(groupId, "Sân", 200_000, null, members.map { it.id }, today, ""))

        val state = viewModel().uiState.value

        assertEquals(-100_000L, state.groups.single().balance)
        assertEquals("CLB", state.groups.single().group.name)
        assertEquals(100_000L, state.totals.iOwe)
    }

    @Test fun ac154_myBalance_isTheOneOnTheScreenOfEachGroup() = runTest {
        val clubs = listOf("CLB", "Lớp").mapIndexed { i, name ->
            val people = listOf("Tôi", "An", "Chi").map { NewMember(it, MemberRole.MEMBER, isMe = it == "Tôi") }
            val groupId = groups.createGroup(NewGroup(name, people))
            val (me, an, chi) = groups.observeMembers(groupId).first()
            groups.addContributions(listOf(me, chi).map { NewContribution(groupId, it.id, 200_000, today, "") })
            if (i == 1) groups.addContribution(NewContribution(groupId, me.id, -30_000, today, ""))
            groups.addExpense(NewGroupExpense(groupId, "Sân", 90_000, an.id, listOf(me.id, an.id), today, ""))
            groups.addExpense(newIncome(groupId, 10_000, listOf(me.id, an.id, chi.id), today))
            groups.leave(chi.id)
            admin.shareOutBalance(groupId, chi.id, listOf(me.id, an.id))
            groupId
        }

        val state = viewModel().uiState.value

        val onTheirScreens = clubs.map { groupId ->
            val handle = SavedStateHandle(mapOf("groupId" to groupId))
            val screen = GroupDetailViewModel(handle, groups, admin, FakeTimeProvider(today)).uiState
                .first { it is GroupDetailUiState.Success } as GroupDetailUiState.Success
            screen.balanceOf(screen.members.single { it.isMe })
        }
        // 200.000 paid in, 45.000 of the court, 3.334 of the income and half of what Chi left; 30.000 came back once.
        assertEquals(listOf(260_001L, 230_001L), onTheirScreens)
        assertEquals(onTheirScreens, state.groups.map { it.balance })
        assertEquals(onTheirScreens.sum(), state.totals.owedToMe)
    }

    @Test fun groupsWhereImEven_areHidden() = runTest {
        groups.createGroup(NewGroup("CLB", listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true))))
        assertTrue(viewModel().uiState.value.groups.isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun ac104_leavingTheTab_stopsReadingTheGroups() = runTest {
        groups.createGroup(NewGroup("CLB", listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true))))
        val vm = DebtsViewModel(SavedStateHandle(), debts, admin, FakeTimeProvider(today))
        val tab = launch(mainDispatcherRule.dispatcher) { vm.uiState.collect {} }
        assertTrue(groups.contributions.subscriptionCount.value > 0)

        tab.cancel()
        advanceTimeBy(5_001)

        assertEquals(0, groups.contributions.subscriptionCount.value)
        assertEquals(0, groups.expenses.subscriptionCount.value)
    }

    @Test fun openDialogSurvivesProcessDeath() = runTest {
        debts.addDebt(NewDebt("An", DebtDirection.LENT, 500_000, today, ""))
        val handle = SavedStateHandle()
        viewModel(handle).apply {
            onSelect(uiState.value.open.single())
            onPaymentChange("1000")
        }
        val restored = viewModel(handle).uiState.value
        assertEquals("An", restored.selected?.person)
        assertEquals("1000", restored.paymentText)
    }
}
