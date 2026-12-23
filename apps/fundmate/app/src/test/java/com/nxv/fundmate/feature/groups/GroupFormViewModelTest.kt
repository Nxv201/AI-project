package com.nxv.fundmate.feature.groups

import android.content.Context
import android.content.res.Resources
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.testing.FakeGroupAdminRepository
import com.nxv.fundmate.testing.FakeGroupRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.leave
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupFormViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeGroupRepository()
    private val admin = FakeGroupAdminRepository(repository)
    private val resources: Resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val day = LocalDate.of(2026, 12, 17)

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) = GroupFormViewModel(handle, repository, admin)

    private fun GroupFormViewModel.fillBadmintonClub() {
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

    /**
     * A saved group with [treasurer], where Tôi, An, Bình and Chi paid in 200.000 each, An, Bình and Hà share 300.000,
     * and Dũng has no entries. Hà (−100.000) has left.
     */
    private suspend fun club(treasurer: String = "Tôi"): List<Member> {
        val names = listOf("Tôi", "An", "Bình", "Chi", "Dũng", "Hà")
        val groupId = repository.createGroup(
            NewGroup(
                "CLB cầu lông",
                names.map {
                    val role = if (it == treasurer) MemberRole.TREASURER else MemberRole.MEMBER
                    NewMember(it, role, isMe = it == "Tôi")
                }
            )
        )
        val members = repository.observeMembers(groupId).first()
        members.take(4).forEach { repository.addContribution(NewContribution(groupId, it.id, 200_000, day, "")) }
        val players = listOf(members[1], members[2], members[5]).map { it.id }
        repository.addExpense(NewGroupExpense(groupId, "Sân", 300_000, null, players, day, ""))
        repository.leave(members[5].id)
        return members
    }

    private fun editing(members: List<Member>, addRow: Boolean = false) =
        SavedStateHandle(mapOf("groupId" to members.first().groupId, "addRow" to addRow))

    /** The form as the sheet of one member opens it; [request] is the name of the route property. */
    private fun openedFor(member: Member, request: String) =
        SavedStateHandle(mapOf("groupId" to member.groupId, request to member.id))

    private fun GroupFormViewModel.away() = uiState.value.away.map { awayText(resources, it) }

    private fun GroupFormViewModel.remove(name: String) = onRemoveMember(uiState.value.memberNames.indexOf(name))

    private fun GroupFormViewModel.add(name: String) {
        onAddMember()
        onMemberNameChange(uiState.value.rows.lastIndex, name)
    }

    @Test fun editing_startsWithWhoTakesPart_andSavesTheWholeList() = runTest {
        val members = club(treasurer = "Bình")
        val vm = viewModel(editing(members))

        with(vm.uiState.value) {
            assertTrue(isEditing)
            assertEquals("CLB cầu lông", name)
            assertEquals(listOf("Tôi", "An", "Bình", "Chi", "Dũng"), memberNames)
            assertEquals(2, treasurerIndex)
            assertNull(focusRow)
        }
        vm.onNameChange(" CLB Q7 ")
        vm.onMemberNameChange(1, "An Lê ")
        vm.remove("Dũng")
        vm.add("Em")
        vm.onSave()

        val saved = members.take(4).mapIndexed { i, member ->
            val role = if (i == 2) MemberRole.TREASURER else MemberRole.MEMBER
            EditedMember(member.id, if (i == 1) "An Lê" else member.name, role)
        }
        val expected = GroupEdit(
            members.first().groupId,
            "CLB Q7",
            saved + EditedMember(null, "Em", MemberRole.MEMBER)
        )
        assertEquals(expected, admin.edits.single())
        assertEquals(members.first().groupId, vm.uiState.value.savedGroupId)
        assertEquals(1, repository.createdGroups.size)
    }

    @Test fun ac113_openedToAddSomeone_hasAnEmptyRowWithTheCursor() = runTest {
        val vm = viewModel(editing(club(), addRow = true))

        assertEquals("", vm.uiState.value.memberNames.last())
        assertEquals(5, vm.uiState.value.focusRow)
        assertFalse(vm.uiState.value.canSave)
        vm.onFocusMoved()
        assertNull(vm.uiState.value.focusRow)
        vm.onAddMember()
        assertEquals(6, vm.uiState.value.focusRow)
    }

    @Test fun ac115_takingSomeoneOffTheList_saysWhatSavingWillDo() = runTest {
        val members = club()
        val even = listOf(members[2].id)
        repository.addExpense(NewGroupExpense(members[0].groupId, "Cầu", 100_000, null, even, day, ""))
        val vm = viewModel(editing(members))
        assertEquals(listOf("Hà · đã nghỉ, đang nợ 100.000đ"), vm.away())

        vm.remove("Chi")
        vm.remove("Bình")
        vm.remove("Dũng")
        assertEquals(
            listOf(
                "Bình · sẽ nghỉ khi lưu",
                "Chi · sẽ nghỉ khi lưu, đang dư 200.000đ",
                "Dũng · sẽ xoá khỏi nhóm, chưa có khoản nào",
                "Hà · đã nghỉ, đang nợ 100.000đ"
            ),
            vm.away()
        )
        assertTrue(vm.uiState.value.canSave)
        vm.onSave()
        assertEquals(listOf("Tôi", "An"), admin.edits.single().members.map { it.name })
    }

    @Test fun ac118_aTakenNameBlocksSaving_andBringingBackReplacesTheNewRow() = runTest {
        val members = club()
        val vm = viewModel(editing(members))

        vm.add(" an ")
        assertEquals(setOf(5), vm.uiState.value.duplicateIndexes)
        assertTrue(vm.uiState.value.formerNameIndexes.isEmpty())
        assertFalse(vm.uiState.value.canSave)

        vm.onMemberNameChange(5, "hà")
        assertTrue(vm.uiState.value.duplicateIndexes.isEmpty())
        assertEquals(setOf(5), vm.uiState.value.formerNameIndexes)
        assertFalse(vm.uiState.value.canSave)
        vm.onSave()
        assertTrue(admin.edits.isEmpty())

        vm.onBringBack(members[5].id)
        assertEquals(MemberRow("Hà", members[5].id), vm.uiState.value.rows[5])
        assertEquals(6, vm.uiState.value.rows.size)
        assertTrue(vm.uiState.value.away.isEmpty())
        assertTrue(vm.uiState.value.canSave)
    }

    @Test fun ac118_aNameIsTakenByWhoIsAboutToLeave_butNotByWhoIsAboutToBeDeleted() = runTest {
        val vm = viewModel(editing(club()))
        vm.remove("Chi")
        vm.remove("Dũng")

        vm.add("Chi")
        assertEquals(setOf(3), vm.uiState.value.formerNameIndexes)
        vm.onMemberNameChange(3, "Dũng")
        assertTrue(vm.uiState.value.canSave)
    }

    @Test fun ac119_takingTheTreasurerOff_makesMeTheTreasurer_untilTheyAreBack() = runTest {
        val members = club(treasurer = "Bình")
        val vm = viewModel(editing(members))
        vm.onRemoveMember(0)
        assertEquals("Tôi", vm.uiState.value.memberNames.first())
        assertFalse(vm.uiState.value.treasurerFellToMe)

        vm.remove("Bình")
        assertEquals(0, vm.uiState.value.treasurerIndex)
        assertTrue(vm.uiState.value.treasurerFellToMe)

        vm.onBringBack(members[2].id)
        assertEquals(listOf("Tôi", "An", "Bình", "Chi", "Dũng"), vm.uiState.value.memberNames)
        assertEquals(2, vm.uiState.value.treasurerIndex)
        assertFalse(vm.uiState.value.treasurerFellToMe)

        vm.remove("Bình")
        vm.onSave()
        val roles = admin.edits.single().members.associate { it.name to it.role }
        assertEquals(setOf("Tôi"), roles.filterValues { it == MemberRole.TREASURER }.keys)
    }

    @Test fun aNewTreasurerTakenOff_getsTheRoleBack_notTheOneBefore() = runTest {
        val members = club(treasurer = "Bình")
        val vm = viewModel(editing(members))
        fun treasurer() = with(vm.uiState.value) { rows[treasurerIndex].name }

        vm.onTreasurerChange(1)
        vm.remove("An")
        vm.remove("Bình")
        vm.onBringBack(members[2].id)
        assertEquals("Tôi", treasurer())
        assertTrue(vm.uiState.value.treasurerFellToMe)

        vm.onBringBack(members[1].id)
        assertEquals("An", treasurer())
        assertFalse(vm.uiState.value.treasurerFellToMe)
    }

    @Test fun theTreasurerMark_staysOnTheSamePerson() = runTest {
        val members = club()
        val vm = viewModel(editing(members))
        fun treasurer() = with(vm.uiState.value) { rows[treasurerIndex].name }

        vm.onTreasurerChange(3)
        vm.remove("An")
        assertEquals("Chi", treasurer())
        vm.onBringBack(members[1].id)
        assertEquals("Chi", treasurer())

        vm.add("hà")
        vm.onTreasurerChange(vm.uiState.value.rows.lastIndex)
        vm.onBringBack(members[5].id)
        assertEquals("Hà", treasurer())
        assertFalse(vm.uiState.value.treasurerFellToMe)
    }

    @Test fun ac123_editSurvivesProcessDeath() = runTest {
        val members = club(treasurer = "Bình")
        val handle = editing(members)
        viewModel(handle).apply {
            onMemberNameChange(1, "An Lê")
            remove("Chi")
            remove("Bình")
            add("Em")
        }

        val restored = viewModel(handle)

        with(restored.uiState.value) {
            assertEquals(listOf("Tôi", "An Lê", "Dũng", "Em"), memberNames)
            assertEquals(listOf(members[0].id, members[1].id, members[4].id, ""), rows.map { it.id })
            assertEquals(listOf("Bình", "Chi", "Hà"), away.map { it.member.name })
            assertEquals(0, treasurerIndex)
            assertTrue(treasurerFellToMe)
            assertTrue(canSave)
        }
    }

    @Test fun editing_aGroupThatIsGone_closesTheForm() = runTest {
        val vm = viewModel(SavedStateHandle(mapOf("groupId" to "gone")))

        assertEquals("gone", vm.uiState.value.savedGroupId)
    }

    @Test fun ac127_openedToBringSomeoneBack_hasThemOnTheList() = runTest {
        val members = club()
        val vm = viewModel(openedFor(members[5], "bringBackId"))

        assertEquals(listOf("Tôi", "An", "Bình", "Chi", "Dũng", "Hà"), vm.uiState.value.memberNames)
        assertTrue(vm.away().isEmpty())
        assertTrue(vm.uiState.value.canSave)
        assertTrue("nothing is saved yet", admin.edits.isEmpty())
    }

    @Test fun ac128_openedToLetSomeoneLeave_hasThemOffTheList_once() = runTest {
        val members = club(treasurer = "Chi")
        val handle = openedFor(members[3], "leaveId")
        val vm = viewModel(handle)

        assertEquals("Chi · sẽ nghỉ khi lưu, đang dư 200.000đ", vm.away().first())
        assertTrue(vm.uiState.value.treasurerFellToMe)
        assertTrue(vm.uiState.value.canSave)
        assertTrue("nothing is saved yet", admin.edits.isEmpty())

        vm.onBringBack(members[3].id)
        assertEquals("a restored draft counts", listOf("Hà · đã nghỉ, đang nợ 100.000đ"), viewModel(handle).away())
    }

    @Test fun ac128_openedToRenameSomeone_hasTheCursorOnTheirName() = runTest {
        val vm = viewModel(openedFor(club()[3], "renameId"))

        assertEquals(3, vm.uiState.value.focusRow)
        assertEquals("Chi", vm.uiState.value.memberNames[3])
    }
}
