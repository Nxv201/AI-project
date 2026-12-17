package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.testing.FakeGroupRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CreateGroupViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeGroupRepository()

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) = CreateGroupViewModel(handle, repository)

    private fun CreateGroupViewModel.fillBadmintonClub() {
        onNameChange("CLB cầu lông")
        listOf("An", "Bình", "Chi").forEach {
            onAddMember()
            onMemberNameChange(uiState.value.memberNames.lastIndex, it)
        }
    }

    @Test fun startsWithMeAsTreasurer() {
        val state = viewModel().uiState.value
        assertEquals(listOf("Tôi"), state.memberNames)
        assertEquals(0, state.treasurerIndex)
        assertFalse(state.canSave)
    }

    @Test fun ac1_savesGroupWithOneMeAndOneTreasurer() {
        val vm = viewModel()
        vm.fillBadmintonClub()
        vm.onTreasurerChange(2)
        vm.onSave()

        val created = repository.createdGroups.single()
        assertEquals("CLB cầu lông", created.name)
        assertEquals(listOf("Tôi", "An", "Bình", "Chi"), created.members.map { it.name })
        assertEquals(listOf(true, false, false, false), created.members.map { it.isMe })
        assertEquals("Bình", created.members.single { it.role == MemberRole.TREASURER }.name)
        assertNotNull(vm.uiState.value.savedGroupId)
    }

    @Test fun ac2_blankOrDuplicateNamesBlockSaving() {
        val vm = viewModel()
        vm.fillBadmintonClub()
        vm.onMemberNameChange(3, " an ")
        assertEquals(setOf(3), vm.uiState.value.duplicateIndexes)
        assertFalse(vm.uiState.value.canSave)

        vm.onMemberNameChange(3, "Chi")
        vm.onNameChange("  ")
        assertFalse(vm.uiState.value.canSave)
        vm.onSave()
        assertTrue(repository.createdGroups.isEmpty())
    }

    @Test fun removingTreasurer_givesRoleBackToMe_andMeCannotBeRemoved() {
        val vm = viewModel()
        vm.fillBadmintonClub()
        vm.onTreasurerChange(1)
        vm.onRemoveMember(1)
        vm.onRemoveMember(0)
        assertEquals(listOf("Tôi", "Bình", "Chi"), vm.uiState.value.memberNames)
        assertEquals(0, vm.uiState.value.treasurerIndex)
    }

    @Test fun ac9_draftSurvivesProcessDeath() {
        val handle = SavedStateHandle()
        viewModel(handle).fillBadmintonClub()

        val restored = viewModel(handle).uiState.value

        assertEquals("CLB cầu lông", restored.name)
        assertEquals(listOf("Tôi", "An", "Bình", "Chi"), restored.memberNames)
    }
}
