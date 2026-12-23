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
import com.nxv.fundmate.testing.deleteContribution
import com.nxv.fundmate.testing.leave
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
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

    /** The state of the form that edits what [name] paid in on 3/12, and the id of that contribution. */
    private suspend fun editing(name: String): Pair<SavedStateHandle, String> {
        val handle = club()
        paidIn(handle, setOf(name), LocalDate.of(2026, 12, 3))
        val id = repository.contributions.value.single().id
        handle["contributionId"] = id
        return handle to id
    }

    @Test fun editing_startsWithWhatWasSaved_andChangesItInPlace() = runTest {
        val (handle, id) = editing("An")
        val vm = viewModel(handle)
        val before = vm.uiState.value
        assertTrue(before.isEditing)
        assertEquals(listOf("An"), vm.picked())
        assertEquals("200000", before.amountText)
        assertEquals(LocalDate.of(2026, 12, 3), before.date)
        assertNull("this is that payment, not a second one", vm.notice())

        vm.toggle("An")
        assertEquals("one person at a time, and always one", listOf("An"), vm.picked())
        vm.toggle("Bình")
        vm.onAmountChange("250.000")
        vm.onDateChange(LocalDate.of(2026, 12, 2))
        vm.onNoteChange("Đợt 1")
        val binh = vm.uiState.value.selectedMembers.single()
        assertFalse(vm.uiState.value.removesPersonalEntry)
        vm.onSave()

        val saved = repository.contributions.value.single()
        assertEquals(id, saved.id)
        assertEquals(binh.id, saved.memberId)
        assertEquals(250_000L, saved.amount)
        assertEquals(LocalDate.of(2026, 12, 2), saved.date)
        assertEquals("Đợt 1", saved.note)
        assertTrue(vm.uiState.value.saved)
    }

    @Test fun editing_saveBeforeTheContributionIsLoaded_changesNothing() = runTest {
        val (handle, _) = editing("An")
        val before = repository.contributions.value
        val loading = CompletableDeferred<Unit>()
        repository.beforeRead = { loading.await() }
        val vm = viewModel(handle)

        vm.toggle("Bình")
        vm.onAmountChange("1000")
        vm.onSave()
        assertEquals(before, repository.contributions.value)

        loading.complete(Unit)
        assertEquals(listOf("An"), vm.picked())
        assertTrue(vm.uiState.value.canSave)
    }

    @Test fun ac109_handingMyContributionToSomeoneElse_warnsFirst() = runTest {
        val vm = viewModel(editing("Tôi").first)
        assertTrue(vm.uiState.value.writesPersonalEntry)
        assertFalse(vm.uiState.value.removesPersonalEntry)

        vm.toggle("An")
        assertTrue(vm.uiState.value.removesPersonalEntry)
        assertTrue(vm.uiState.value.canSave)

        vm.toggle("Tôi")
        assertFalse(vm.uiState.value.removesPersonalEntry)
    }

    @Test fun ac120_whoLeft_isOnlyOnTheFormOfWhatTheyPaidIn() = runTest {
        val (handle, _) = editing("Chi")
        repository.leave(repository.members.value.single { it.name == "Chi" }.id)
        fun AddContributionViewModel.names() = uiState.value.members.map { it.name }
        val newEntry = SavedStateHandle(mapOf("groupId" to handle.get<String>("groupId")))
        assertEquals(listOf("Tôi", "An", "Bình"), viewModel(newEntry).names())

        val before = repository.contributions.value
        viewModel(handle).onSave()
        assertEquals(before, repository.contributions.value)

        viewModel(handle).toggle("An")
        val restored = viewModel(handle)
        assertEquals(listOf("An"), restored.picked())
        assertEquals("still there to be picked again", listOf("Tôi", "An", "Bình", "Chi"), restored.names())
    }

    @Test fun ac110_editSurvivesProcessDeath_andClosesWhenTheContributionIsGone() = runTest {
        val (handle, id) = editing("Tôi")
        viewModel(handle).apply {
            toggle("Bình")
            onAmountChange("300000")
        }

        val restored = viewModel(handle)
        assertEquals(listOf("Bình"), restored.picked())
        assertEquals(300_000L, restored.uiState.value.amount)
        assertTrue(restored.uiState.value.removesPersonalEntry)
        assertFalse(restored.uiState.value.saved)

        repository.deleteContribution(id)
        assertTrue(viewModel(handle).uiState.value.saved)
    }
}
