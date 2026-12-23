package com.nxv.fundmate.feature.scan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp")
class ScanScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val taps = mutableListOf<String>()
    private var cameraShown = false

    private fun show(uiState: ScanUiState = ScanUiState(), cameraAllowed: Boolean = true, torchOn: Boolean? = null) {
        val actions = ScanActions(
            onBack = { taps += "back" },
            onTorchChange = { taps += "torch $it" },
            onAllowCamera = { taps += "allow" },
            onPickPicture = { taps += "picture" },
            onManual = { taps += "manual" }
        )
        composeRule.setContent {
            ScanScreen(uiState, cameraAllowed, torchOn, actions) { cameraShown = true }
        }
    }

    @Test fun ac64_withoutTheCamera_saysWhy_andOffersTheOtherWays() {
        show(cameraAllowed = false)

        composeRule.onNodeWithText("FundMate cần camera để quét mã QR").assertIsDisplayed()
        listOf("Cho phép camera", "Chọn ảnh", "Ghi tay").forEach { composeRule.onNodeWithText(it).performClick() }
        assertEquals(listOf("allow", "picture", "manual"), taps)
        assertFalse(cameraShown)
    }

    @Test fun withTheCamera_showsWhereToHoldTheCode_andTheTorch() {
        show(torchOn = false)

        composeRule.onNodeWithText("Đưa mã QR vào khung").assertIsDisplayed()
        composeRule.onNodeWithText("Cho phép camera").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Bật đèn pin").performClick()
        composeRule.onNodeWithContentDescription("Đóng").performClick()
        assertEquals(listOf("torch true", "back"), taps)
        assertTrue(cameraShown)
    }

    @Test fun ac66_wrongCode_saysWhy_andPhonesWithoutAFlashHaveNoTorch() {
        show(ScanUiState(problem = ScanProblem.NOT_PAYMENT))

        composeRule.onNodeWithText("Mã QR này không phải mã chuyển khoản").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("đèn pin", substring = true).assertDoesNotExist()
    }
}
