package com.nxv.fundmate.feature.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberBalance
import com.nxv.fundmate.core.model.MemberRole
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class GroupFormScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val chi = Member("m3", "g", "Chi", MemberRole.MEMBER, isMe = false, position = 3)
    private var uiState by mutableStateOf(
        GroupFormUiState(
            name = "CLB",
            rows = listOf(MemberRow("Tôi", "m0"), MemberRow("An", "m1")),
            saved = listOf(MemberBalance(chi, 200_000, hasEntries = true)),
            isEditing = true
        )
    )
    private val broughtBack = mutableListOf<String>()

    private fun show() = composeRule.setContent {
        FundMateTheme(dynamicColor = false) {
            GroupFormScreen(
                uiState = uiState,
                onBack = {},
                onNameChange = {},
                onMemberNameChange = { index, name ->
                    val rows = uiState.rows.toMutableList().also { it[index] = it[index].copy(name = name) }
                    uiState = uiState.copy(rows = rows)
                },
                onAddMember = {},
                onRemoveMember = {},
                onTreasurerChange = {},
                onSave = {},
                onBringBack = { broughtBack += it },
                onFocusMoved = { uiState = uiState.copy(focusRow = null) }
            )
        }
    }

    @Test fun ac115_whoIsAway_isListedWithAWayBack() {
        show()

        composeRule.onNodeWithText("Chi · sẽ nghỉ khi lưu, đang dư 200.000đ").assertIsDisplayed()
        composeRule.onNodeWithText("Lưu").assertIsEnabled()
        composeRule.onNodeWithText("Cho tham gia lại").performClick()
        assertEquals(listOf("m3"), broughtBack)
    }

    @Test fun ac118_eachKindOfTakenName_hasItsOwnMessage() {
        uiState = uiState.copy(rows = uiState.rows + MemberRow(" an ") + MemberRow("chi"))
        show()

        composeRule.onNodeWithText("Tên bị trùng").assertIsDisplayed()
        composeRule.onNodeWithText("Trùng tên người đã nghỉ. Cho tham gia lại ở dưới, hoặc đặt tên khác.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Lưu").assertIsNotEnabled()
    }

    @Test fun ac119_iCannotBeTakenOff_andTheFormSaysWhenIBecomeTheTreasurer() {
        show()
        composeRule.onAllNodesWithContentDescription("Bỏ thành viên", substring = true).assertCountEquals(1)
        composeRule.onNodeWithText("Thủ quỹ sẽ là", substring = true).assertDoesNotExist()

        uiState = uiState.copy(treasurerFellToMe = true)
        composeRule.onNodeWithText("Thủ quỹ sẽ là Tôi.").assertIsDisplayed()
    }

    @Test fun ac113_theCursorMovesToTheNewRow_once() {
        show()

        uiState = uiState.copy(rows = uiState.rows + MemberRow(), focusRow = 2)

        composeRule.onNodeWithText("Tên thành viên 3").assertIsFocused()
        assertEquals(null, uiState.focusRow)
    }

    @Test fun ac128_renaming_putsTheCursorAfterTheName() {
        uiState = uiState.copy(focusRow = 1)
        show()

        composeRule.onNodeWithText("Tên thành viên 2").assertIsFocused().performTextInput(" Lê")

        assertEquals("An Lê", uiState.rows[1].name)
    }

    @Test fun ac113_inABigGroup_theFormScrollsToTheNewRow() {
        val rows = (0..34).map { MemberRow("Người $it", "m$it") }
        uiState = uiState.copy(rows = rows + MemberRow(), focusRow = 35)
        show()
        composeRule.onNodeWithText("Tên thành viên 36").assertIsFocused().assertIsDisplayed()

        uiState = uiState.copy(rows = uiState.rows + MemberRow() + MemberRow(), focusRow = 37)
        composeRule.onNodeWithText("Tên thành viên 38").assertIsFocused().assertIsDisplayed()
    }
}
