package com.nxv.fundmate.feature.groups

import android.content.Context
import android.content.res.Resources
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.testing.FakeGroupRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.addContribution
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddContributionViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeGroupRepository()
    private val resources: Resources = ApplicationProvider.getApplicationContext<Context>().resources

    private suspend fun group(vararg names: String): SavedStateHandle {
        val id = repository.createGroup(
            NewGroup(
                "CLB",
                names.mapIndexed { i, name ->
                    NewMember(name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, isMe = i == 0)
                }
            )
        )
        return SavedStateHandle(mapOf("groupId" to id))
    }

    private suspend fun club() = group("Tôi", "An", "Bình", "Chi")

    private fun viewModel(handle: SavedStateHandle) = AddContributionViewModel(handle, repository, FakeTimeProvider())

    private suspend fun paidIn(handle: SavedStateHandle, names: Set<String>, date: LocalDate) {
        val groupId = checkNotNull(handle.get<String>("groupId"))
        repository.observeMembers(groupId).first().filter { it.name in names }.forEach {
            repository.addContribution(NewContribution(groupId, it.id, 200_000, date, ""))
        }
    }

    private fun AddContributionViewModel.toggle(name: String) =
        onMemberToggle(uiState.value.members.single { it.name == name }.id)

    private fun AddContributionViewModel.picked() = uiState.value.selectedMembers.map { it.name }

    private fun AddContributionViewModel.notice() = paidNoticeText(resources, uiState.value)

    @Test fun ac2_zeroAmountIsRejected() = runTest {
        val vm = viewModel(club())
        vm.onSave()
        assertTrue(vm.uiState.value.showAmountError)
        assertTrue(repository.contributions.value.isEmpty())
    }

    @Test fun ac99_nobodyIsPickedAtFirst_thenEveryoneAtOnce() = runTest {
        val vm = viewModel(club())
        vm.onAmountChange("200.000")
        assertTrue(vm.picked().isEmpty())
        assertFalse(vm.uiState.value.canSave)
        vm.onSave()
        assertTrue(repository.contributions.value.isEmpty())

        vm.onToggleAll()

        assertEquals(listOf("Tôi", "An", "Bình", "Chi"), vm.picked())
        assertTrue(vm.uiState.value.allSelected)
        assertEquals(800_000L, vm.uiState.value.total)
        assertTrue(vm.uiState.value.canSave)
        vm.onToggleAll()
        assertTrue(vm.picked().isEmpty())
    }

    @Test fun savesOneContributionForEachPersonPicked() = runTest {
        val vm = viewModel(club())
        vm.toggle("Chi")
        vm.toggle("Tôi")
        assertTrue(vm.uiState.value.writesPersonalEntry)
        vm.toggle("Tôi")
        vm.toggle("An")
        assertFalse(vm.uiState.value.writesPersonalEntry)
        vm.onAmountChange("200.000")
        val expected = vm.uiState.value.selectedMembers.map { it.id to 200_000L }

        vm.onSave()

        assertEquals(listOf("An", "Chi"), vm.picked())
        assertEquals(expected, repository.contributions.value.map { it.memberId to it.amount })
        assertTrue(vm.uiState.value.saved)
        assertNull("saving must not warn about the people just saved", vm.notice())
    }

    @Test fun ac100_warnsAboutPeopleWhoAlreadyPaidThatMonth() = runTest {
        val handle = club()
        paidIn(handle, setOf("An", "Bình"), LocalDate.of(2026, 12, 3))
        paidIn(handle, setOf("Chi"), LocalDate.of(2025, 12, 31))
        val vm = viewModel(handle)
        vm.onDateChange(LocalDate.of(2026, 12, 5))
        vm.onAmountChange("200.000")
        assertEquals("Đã đóng trong tháng 12: An, Bình", vm.notice())

        vm.onToggleAll()
        assertEquals("An, Bình đã có khoản đóng trong tháng 12.", vm.notice())
        assertTrue(vm.uiState.value.canSave)

        vm.onSkipPaid()
        assertEquals(listOf("Tôi", "Chi"), vm.picked())
        assertEquals("Đã đóng trong tháng 12: An, Bình", vm.notice())

        vm.onDateChange(LocalDate.of(2026, 11, 30))
        assertNull(vm.notice())
        vm.onDateChange(LocalDate.of(2025, 12, 1))
        assertEquals("Chi đã có khoản đóng trong tháng 12/2025.", vm.notice())
    }

    @Test fun ac100_manyNamesAreShortened() = runTest {
        val names = listOf("Tôi", "An", "Bình") + (1..18).map { "Người $it" }
        val handle = group(*names.toTypedArray())
        paidIn(handle, names.drop(1).toSet(), LocalDate.of(2026, 12, 3))
        val vm = viewModel(handle)
        assertEquals("Đã đóng trong tháng 12: An, Bình và 18 người khác", vm.notice())

        vm.onToggleAll()

        assertEquals("An, Bình và 18 người khác đã có khoản đóng trong tháng 12.", vm.notice())
    }

    @Test fun draftSurvivesProcessDeath() = runTest {
        val handle = club()
        viewModel(handle).apply {
            toggle("An")
            toggle("Chi")
            onAmountChange("50000")
        }

        val restored = viewModel(handle)

        assertEquals(listOf("An", "Chi"), restored.picked())
        assertEquals(100_000L, restored.uiState.value.total)
    }
}
