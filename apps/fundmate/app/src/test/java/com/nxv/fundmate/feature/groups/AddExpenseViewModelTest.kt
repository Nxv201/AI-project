package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.testing.FakeGroupRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.leave
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AddExpenseViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeGroupRepository()
    private lateinit var groupId: String

    @Before fun setUp() = runTest {
        groupId = repository.createGroup(
            NewGroup(
                "CLB",
                listOf("Tôi", "An", "Bình").mapIndexed { i, name ->
                    NewMember(name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, isMe = i == 0)
                }
            )
        )
    }

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle(mapOf("groupId" to groupId))) =
        AddExpenseViewModel(handle, repository, FakeTimeProvider())

    @Test fun ac4_previewUsesRemainderRule_andEveryoneByDefault() {
        val vm = viewModel()
        vm.onAmountChange("100000")
        assertEquals(listOf(33_334L, 33_333L, 33_333L), vm.uiState.value.preview.map { it.amount })
    }

    @Test fun ac2_noParticipantsOrTitleBlocksSaving() {
        val vm = viewModel()
        vm.onAmountChange("90000")
        assertFalse(vm.uiState.value.canSave) // no title

        vm.onTitleChange("Cầu")
        vm.uiState.value.members.forEach { vm.onParticipantToggle(it.id) }
        assertTrue(vm.uiState.value.participants.isEmpty())
        assertFalse(vm.uiState.value.canSave)
        vm.onSave()
        assertTrue(repository.expenses.value.isEmpty())
    }

    @Test fun savesMemberPaidExpenseForSelectedParticipants() {
        val vm = viewModel()
        val (me, an, binh) = vm.uiState.value.members
        vm.onTitleChange("Cầu")
        vm.onAmountChange("90000")
        vm.onPayerChange(an.id)
        vm.onParticipantToggle(me.id)
        vm.onSave()

        val saved = repository.expenses.value.single()
        assertEquals(an.id, saved.paidByMemberId)
        assertEquals(listOf(an.id, binh.id), saved.shares.map { it.memberId })
        assertTrue(vm.uiState.value.saved)
    }

    @Test fun ac9_draftSurvivesProcessDeath() {
        val handle = SavedStateHandle(mapOf("groupId" to groupId))
        viewModel(handle).apply {
            onTitleChange("Sân")
            onAmountChange("300000")
            onPayerChange(null)
            onParticipantToggle(uiState.value.members.last().id)
        }

        val restored = viewModel(handle).uiState.value

        assertEquals("Sân", restored.title)
        assertEquals("300000", restored.amountText)
        assertNull(restored.payerId)
        assertEquals(2, restored.participants.size)
    }

    @Test fun ac103_pickNobody_thenAFewOfManyMembers() = runTest {
        val bigGroup = repository.createGroup(
            NewGroup("Công ty", (1..35).map { NewMember("Người $it", MemberRole.MEMBER, isMe = it == 1) })
        )
        val vm = viewModel(SavedStateHandle(mapOf("groupId" to bigGroup)))
        vm.onTitleChange("Liên hoan")
        vm.onAmountChange("500000")
        assertTrue(vm.uiState.value.allSelected)

        vm.onToggleAll()
        assertTrue(vm.uiState.value.participants.isEmpty())
        assertFalse(vm.uiState.value.canSave)
        val five = vm.uiState.value.members.map { it.id }.filterIndexed { i, _ -> i % 7 == 0 }
        five.forEach(vm::onParticipantToggle)
        vm.onSave()

        val shares = repository.expenses.value.single().shares
        assertEquals(five, shares.map { it.memberId })
        assertTrue(shares.all { it.amount == 100_000L })
    }

    @Test fun pickAll_afterLeavingSomeoneOut() {
        val vm = viewModel()
        vm.onParticipantToggle(vm.uiState.value.members.last().id)
        assertFalse(vm.uiState.value.allSelected)

        vm.onToggleAll()

        assertEquals(3, vm.uiState.value.participants.size)
        assertTrue(vm.uiState.value.allSelected)
    }

    @Test fun guests_previewAndSave() {
        val vm = viewModel()
        vm.onTitleChange("Thuê sân")
        vm.onAmountChange("400000")
        vm.onAddGuest()
        vm.onGuestNameChange(0, "Dũng")

        assertEquals(listOf(100_000L, 100_000L, 100_000L), vm.uiState.value.preview.map { it.amount })
        assertEquals(listOf(GuestPayment("Dũng", 100_000)), vm.uiState.value.guestPreview)
        vm.onSave()
        assertEquals(listOf(GuestPayment("Dũng", 100_000)), repository.expenses.value.single().guests)
    }

    @Test fun guests_blankOrDuplicateBlockSaving_andGuestOnlyIsAllowed() {
        val vm = viewModel()
        vm.onTitleChange("Cầu")
        vm.onAmountChange("50000")
        vm.uiState.value.members.forEach { vm.onParticipantToggle(it.id) }
        vm.onAddGuest()
        assertEquals(setOf(0), vm.uiState.value.guestErrors)
        assertFalse(vm.uiState.value.canSave)

        vm.onGuestNameChange(0, "Em")
        vm.onAddGuest()
        vm.onGuestNameChange(1, " em")
        assertEquals(setOf(1), vm.uiState.value.guestErrors)

        vm.onRemoveGuest(1)
        assertTrue(vm.uiState.value.canSave)
    }

    @Test fun guests_surviveProcessDeath() {
        val handle = SavedStateHandle(mapOf("groupId" to groupId))
        viewModel(handle).apply {
            onAddGuest()
            onGuestNameChange(0, "Dũng")
            onAddGuest()
            onGuestNameChange(1, "Em")
        }
        assertEquals(listOf("Dũng", "Em"), viewModel(handle).uiState.value.guestNames)
    }

    /** The state of the form that edits "Thuê sân": 300.000 that An paid on 3/12 for An, Bình and the guest Dũng. */
    private suspend fun editing(): SavedStateHandle {
        val (_, an, binh) = repository.observeMembers(groupId).first().map { it.id }
        val day = LocalDate.of(2026, 12, 3)
        val id = repository.addExpense(
            NewGroupExpense(groupId, "Thuê sân", 300_000, an, listOf(an, binh), day, "Sân 2", listOf("Dũng"))
        )
        return SavedStateHandle(mapOf("groupId" to groupId, "expenseId" to id))
    }

    @Test fun editing_startsWithWhatWasSaved_andChangesItInPlace() = runTest {
        val handle = editing()
        val before = repository.expenses.value.single()
        val vm = viewModel(handle)

        with(vm.uiState.value) {
            assertTrue(isEditing)
            assertEquals("Thuê sân", title)
            assertEquals("300000", amountText)
            assertEquals(before.paidByMemberId, payerId)
            assertEquals(before.shares, preview)
            assertEquals(before.guests, guestPreview)
            assertEquals(before.date, date)
            assertEquals("Sân 2", note)
        }
        vm.onPayerChange(null)
        vm.onToggleAll()
        vm.onRemoveGuest(0)
        vm.onSave()

        val after = repository.expenses.value.single()
        assertEquals(before.id, after.id)
        assertNull(after.paidByMemberId)
        assertEquals(listOf(100_000L, 100_000L, 100_000L), after.shares.map { it.amount })
        assertTrue(after.guests.isEmpty())
        assertTrue(vm.uiState.value.saved)
    }

    @Test fun editing_saveBeforeTheExpenseIsLoaded_changesNothing() = runTest {
        val handle = editing()
        val before = repository.expenses.value
        val loading = CompletableDeferred<Unit>()
        repository.beforeRead = { loading.await() }
        val vm = viewModel(handle)

        vm.onTitleChange("Nước")
        vm.onAmountChange("1000")
        vm.onSave()
        assertEquals(before, repository.expenses.value)

        loading.complete(Unit)
        assertEquals(2, vm.uiState.value.participants.size)
        assertTrue(vm.uiState.value.canSave)
    }

    @Test fun ac113_someoneNew_isInNewExpenses_andCanBeAddedToAnOldOne() = runTest {
        val handle = editing()
        repository.members.update { it + Member("new", groupId, "Em", MemberRole.MEMBER, isMe = false, position = 3) }
        assertEquals("Em", viewModel().uiState.value.participants.last().name)

        val vm = viewModel(handle)
        assertFalse("new" in vm.uiState.value.participants.map { it.id })
        vm.onParticipantToggle("new")
        vm.onSave()

        // 300.000 for An, Bình, Em and the guest Dũng.
        assertEquals(listOf(75_000L, 75_000L, 75_000L), repository.expenses.value.single().shares.map { it.amount })
    }

    @Test fun ac120_whoLeft_isOnlyInTheEntriesTheyWereIn() = runTest {
        val handle = editing()
        val (_, an, binh) = repository.members.value.map { it.id }
        repository.leave(an)
        repository.leave(binh)
        val before = repository.expenses.value
        assertEquals(listOf("Tôi"), viewModel().uiState.value.members.map { it.name })

        viewModel(handle).onSave()
        assertEquals(before, repository.expenses.value)

        viewModel(handle).apply {
            onPayerChange(null)
            onParticipantToggle(an)
        }
        // Still there to be picked again, also after the app was killed.
        val restored = viewModel(handle).uiState.value
        assertEquals(listOf("Tôi", "An", "Bình"), restored.members.map { it.name })
        assertEquals(listOf(binh), restored.participants.map { it.id })
    }

    @Test fun ac120_whoLeft_andOnlyPaid_staysThePayer() = runTest {
        val (me, an, binh) = repository.members.value.map { it.id }
        val shuttles = NewGroupExpense(groupId, "Cầu", 90_000, binh, listOf(me, an), LocalDate.of(2026, 12, 3), "")
        val id = repository.addExpense(shuttles)
        repository.leave(binh)
        val before = repository.expenses.value
        val vm = viewModel(SavedStateHandle(mapOf("groupId" to groupId, "expenseId" to id)))

        assertEquals(listOf("Tôi", "An", "Bình"), vm.uiState.value.members.map { it.name })
        assertEquals(binh, vm.uiState.value.payerId)
        assertEquals(listOf(me, an), vm.uiState.value.participants.map { it.id })
        vm.onSave()
        assertEquals(before, repository.expenses.value)
    }

    @Test fun ac110_editSurvivesProcessDeath_andClosesWhenTheExpenseIsGone() = runTest {
        val handle = editing()
        viewModel(handle).apply {
            onTitleChange("Sân số 3")
            onAddGuest()
            onGuestNameChange(1, "Em")
        }

        val restored = viewModel(handle).uiState.value
        assertEquals("Sân số 3", restored.title)
        assertEquals(listOf("Dũng", "Em"), restored.guestNames)
        assertEquals(2, restored.participants.size)
        assertFalse(restored.saved)

        repository.deleteExpense(repository.expenses.value.single().id)
        assertTrue(viewModel(handle).uiState.value.saved)
    }
}
