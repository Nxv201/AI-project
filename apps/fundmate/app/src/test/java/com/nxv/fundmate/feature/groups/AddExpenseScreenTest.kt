package com.nxv.fundmate.feature.groups

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class AddExpenseScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 17)

    @Test fun ac120_whoLeft_isMarked_asPayerAndAmongTheParticipants() {
        val members = listOf("Tôi", "Dũng").mapIndexed { i, name ->
            Member("m$i", "g", name, MemberRole.MEMBER, isMe = i == 0, position = i, leftOn = today.takeIf { i == 1 })
        }
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                AddExpenseScreen(
                    uiState = AddExpenseUiState(
                        members = members,
                        title = "Nước",
                        amountText = "60000",
                        payerId = "m1",
                        selectedIds = setOf("m0"),
                        date = today,
                        maxDate = today,
                        isEditing = true
                    ),
                    onBack = {},
                    onTitleChange = {},
                    onAmountChange = {},
                    onPayerChange = {},
                    onParticipantToggle = {},
                    onDateChange = {},
                    onNoteChange = {},
                    onSave = {}
                )
            }
        }

        composeRule.onAllNodesWithText("Dũng (đã nghỉ)").assertCountEquals(2)
        composeRule.onNodeWithText("Tôi: 60.000đ").assertIsDisplayed()
    }
}
