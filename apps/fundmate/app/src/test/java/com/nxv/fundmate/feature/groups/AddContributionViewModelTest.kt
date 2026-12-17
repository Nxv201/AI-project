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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AddContributionViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeGroupRepository()
    private lateinit var groupId: String

    @Before fun setUp() = runTest {
        groupId = repository.createGroup(
            NewGroup(
                "CLB",
                listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true), NewMember("An", MemberRole.MEMBER, false))
            )
        )
    }

    private fun viewModel() =
        AddContributionViewModel(SavedStateHandle(mapOf("groupId" to groupId)), repository, FakeTimeProvider())

    @Test fun defaultsToMe_andWarnsAboutPersonalEntry() {
        val state = viewModel().uiState.value
        assertEquals("Tôi", state.selectedMember?.name)
        assertTrue(state.writesPersonalEntry)
    }

    @Test fun ac2_zeroAmountIsRejected() {
        val vm = viewModel()
        vm.onSave()
        assertTrue(vm.uiState.value.showAmountError)
        assertTrue(repository.contributions.value.isEmpty())
    }

    @Test fun savesContributionForChosenMember() {
        val vm = viewModel()
        val an = vm.uiState.value.members.last()
        vm.onMemberChange(an.id)
        assertFalse(vm.uiState.value.writesPersonalEntry)
        vm.onAmountChange("200.000")
        vm.onSave()

        val saved = repository.contributions.value.single()
        assertEquals(an.id, saved.memberId)
        assertEquals(200_000L, saved.amount)
        assertTrue(vm.uiState.value.saved)
    }
}
