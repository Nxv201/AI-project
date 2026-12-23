package com.nxv.fundmate.feature.groups

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class AddContributionScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 17)
    private val members = listOf("Tôi", "An", "Bình", "Chi").mapIndexed { i, name ->
        Member("m$i", "g", name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, i == 0, i)
    }
    private val taps = mutableListOf<String>()

    private fun show(selectedIds: Set<String>, paidIds: Set<String> = emptySet()) {
        show(
            AddContributionUiState(
                members = members,
                selectedIds = selectedIds,
                paidIds = paidIds,
                amountText = "200000",
                date = today,
                maxDate = today
            )
        )
    }

    private fun show(uiState: AddContributionUiState) = composeRule.setContent {
        FundMateTheme(dynamicColor = false) {
            AddContributionScreen(
                uiState = uiState,
                onBack = {},
                onMemberToggle = { taps += it },
                onAmountChange = {},
                onDateChange = {},
                onNoteChange = {},
                onSave = {},
                onToggleAll = { taps += "all" },
                onSkipPaid = { taps += "skip" },
                onPersonalChange = { taps += "$it" },
                onIncomeChange = { taps += "income $it" }
            )
        }
    }

    @Test fun ac99_everyonePicked_showsTheTotal_andOffersToPickNobody() {
        show(members.map { it.id }.toSet())

        composeRule.onNodeWithText("Tổng 800.000đ cho 4 người").assertIsDisplayed()
        composeRule.onNodeWithText("Số tiền mỗi người (đ)").assertExists()
        composeRule.onNodeWithText("Lưu").assertIsEnabled()
        composeRule.onNodeWithText("Bỏ chọn hết").performClick()
        assertEquals(listOf("all"), taps)
    }

    @Test fun ac99_nobodyPicked_cannotBeSaved() {
        show(emptySet())

        composeRule.onNodeWithText("Chọn hết").assertIsDisplayed()
        composeRule.onNodeWithText("Tổng", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Lưu").assertIsNotEnabled()
        composeRule.onNodeWithText("Bình").performClick()
        assertEquals(listOf("m2"), taps)
    }

    @Test fun ac100_payingAgain_warnsAndOffersAWayOut() {
        show(selectedIds = setOf("m1"), paidIds = setOf("m1", "m2"))

        composeRule.onNodeWithText("An đã có khoản đóng trong tháng 12.").assertIsDisplayed()
        composeRule.onNodeWithText("Lưu").assertIsEnabled()
        composeRule.onNodeWithText("Bỏ chọn").performClick()
        assertEquals(listOf("skip"), taps)
    }

    @Test fun ac109_editing_hasNoPickAll_andWarnsAboutMyLedger() {
        show(
            AddContributionUiState(
                members = members,
                selectedIds = setOf("m1"),
                amountText = "200000",
                date = today,
                maxDate = today,
                isEditing = true,
                hasPersonalEntry = true
            )
        )

        composeRule.onNodeWithText("Sửa khoản").assertIsDisplayed()
        composeRule.onNodeWithText("Khoản trong sổ cá nhân của bạn sẽ bị xoá.").assertIsDisplayed()
        composeRule.onNodeWithText("Chọn hết").assertDoesNotExist()
        composeRule.onNodeWithText("Lưu").assertIsEnabled()
    }

    @Test fun ac120_whoLeft_isMarkedOnTheForm() {
        show(
            AddContributionUiState(
                members = members.take(2) + members[3].copy(leftOn = today),
                selectedIds = setOf("m3"),
                amountText = "200000",
                date = today,
                maxDate = today,
                isEditing = true
            )
        )

        composeRule.onNodeWithText("Chi (đã nghỉ)").assertIsDisplayed()
        composeRule.onNodeWithText("An").assertIsDisplayed()
    }

    @Test fun ac145_income_saysWhatItIs_andAsksWhoItIsFor() {
        show(
            AddContributionUiState(
                isIncome = true,
                members = members,
                selectedIds = members.map { it.id }.toSet(),
                amountText = "500000",
                date = today,
                maxDate = today
            )
        )

        composeRule.onNodeWithText("Thu khác").assertIsSelected()
        composeRule.onNodeWithText("Tiền không của riêng ai: tài trợ, tiền phạt, tiền dư cũ.").assertIsDisplayed()
        composeRule.onNodeWithText("Chia cho ai?").assertIsDisplayed()
        composeRule.onNodeWithText("Bỏ chọn hết").assertIsDisplayed()
        composeRule.onNodeWithText("Số tiền (đ)").assertExists()
        composeRule.onNodeWithText("Chia đều cho 4 người").assertIsDisplayed()
        listOf("Ai đóng?", "Trừ từ ví nào của bạn?").forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }
        composeRule.onNodeWithText("Tổng", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Lưu").assertIsEnabled()

        composeRule.onNodeWithText("Thành viên đóng").assertIsNotSelected().performClick()
        assertEquals(listOf("income false"), taps)
    }

    @Test fun ac147_editingAnIncome_cannotTurnItIntoAnythingElse() {
        show(
            AddContributionUiState(
                isIncome = true,
                members = members.take(3) + members[3].copy(leftOn = today),
                selectedIds = members.map { it.id }.toSet(),
                amountText = "500000",
                date = today,
                maxDate = today,
                isEditing = true
            )
        )

        composeRule.onNodeWithText("Sửa khoản").assertIsDisplayed()
        composeRule.onNodeWithText("Chi (đã nghỉ)").assertIsSelected()
        composeRule.onNodeWithText("Bỏ chọn hết").assertIsDisplayed()
        listOf("Thành viên đóng", "Thu khác").forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }
    }

    @Test fun ac129_iPickMyWallet_orNoPersonalEntry() {
        show(
            AddContributionUiState(
                members = members,
                selectedIds = setOf("m0", "m1"),
                date = today,
                maxDate = today,
                wallets = listOf("Tiền mặt", "MB").map { Wallet(it, it, WalletType.BANK, 0) },
                personal = PersonalEntry.InWallet("Tiền mặt")
            )
        )

        composeRule.onNodeWithText("Trừ từ ví nào của bạn?").assertIsDisplayed()
        composeRule.onNodeWithText("Tiền mặt").assertIsSelected()
        composeRule.onNodeWithText("MB").assertIsNotSelected().performClick()
        composeRule.onNodeWithText("Không ghi sổ cá nhân").assertIsNotSelected().performClick()
        assertEquals(listOf("${PersonalEntry.InWallet("MB")}", "${PersonalEntry.None}"), taps)
    }
}
