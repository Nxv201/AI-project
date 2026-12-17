package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.testing.FakeGroupRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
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
}
