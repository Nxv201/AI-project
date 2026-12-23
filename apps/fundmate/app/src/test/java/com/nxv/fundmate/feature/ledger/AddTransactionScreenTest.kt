package com.nxv.fundmate.feature.ledger

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.PaymentQr
import com.nxv.fundmate.core.payment.SampleCodes
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class AddTransactionScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)
    private val saves = mutableListOf<BankApp?>()

    private fun show(code: String?, bankApps: List<BankApp> = emptyList(), isKnownPayee: Boolean = false) {
        val payee = code?.let { PaymentQr.parse(it) } as? PaymentQr.Payable
        val uiState = AddTransactionUiState(
            amountText = "45000",
            walletId = "cash",
            date = today,
            maxDate = today,
            payee = payee,
            isKnownPayee = isKnownPayee,
            bankApps = bankApps
        )
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                AddTransactionScreen(
                    uiState = uiState,
                    onBack = {},
                    onTypeChange = {},
                    onAmountChange = {},
                    onCategoryChange = {},
                    onNoteChange = {},
                    onDateChange = {},
                    onSave = { saves += it }
                )
            }
        }
    }

    @Test fun payeeCard_takesThePlaceOfTheTypeSwitch() {
        show(SampleCodes.TRANSFER_NO_AMOUNT)

        composeRule.onNode(hasText("Sacombank") and hasText("0011 0123 4567 8")).assertIsDisplayed()
        composeRule.onNodeWithText("Khoản thu", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Quán quen", substring = true).assertDoesNotExist()
    }

    @Test fun ac60_someonePaidBefore_isTagged() {
        show(SampleCodes.TRANSFER_NO_AMOUNT, isKnownPayee = true)

        composeRule.onNode(hasText("Sacombank") and hasText("Quán quen")).assertIsDisplayed()
    }

    @Test fun payeeCard_showsAShopByItsName() {
        show(SampleCodes.shop("COM TAM CO BA"))

        composeRule.onNode(hasText("COM TAM CO BA") and hasText("Mã không có số tài khoản")).assertIsDisplayed()
    }

    @Test fun ac73_oneButtonSavesAndOpensTheBankApp() {
        show(SampleCodes.TRANSFER_NO_AMOUNT, listOf(BankApp.MB))

        composeRule.onNodeWithText("Nhớ kiểm tra tên người nhận trong MB.").assertIsDisplayed()
        composeRule.onNodeWithText("Lưu và mở MB").performClick()

        assertEquals(listOf<BankApp?>(BankApp.MB), saves)
    }

    @Test fun ac73_openingNoApp_onlySaves() {
        show(SampleCodes.TRANSFER_NO_AMOUNT, listOf(BankApp.MB))

        composeRule.onNodeWithText("Mở: MB").performClick()
        composeRule.onNodeWithText("Không mở app").performClick()
        composeRule.onNodeWithText("trong MB", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Lưu").performClick()

        assertEquals(listOf<BankApp?>(null), saves)
    }

    @Test fun ac97_shopCode_saysToScanItAgain_andTheAmountToType() {
        show(SampleCodes.shop(amount = "0"), listOf(BankApp.MB))
        composeRule.onNodeWithText("MB không tự điền mã này.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("gõ 45.000đ", substring = true).assertIsDisplayed()
    }

    @Test fun ac77_withoutABankApp_theButtonOnlySaves() {
        show(SampleCodes.TRANSFER_NO_AMOUNT)

        composeRule.onNodeWithText("Mở:", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Lưu").assertIsDisplayed()
    }

    @Test fun withoutACode_theTypeSwitchStays() {
        show(null)

        composeRule.onNodeWithText("Khoản thu", substring = true).assertIsDisplayed()
    }
}
