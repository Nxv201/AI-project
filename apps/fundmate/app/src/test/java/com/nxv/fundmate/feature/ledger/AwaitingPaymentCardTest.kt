package com.nxv.fundmate.feature.ledger

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.SampleCodes
import com.nxv.fundmate.testing.FakeBankLauncher
import com.nxv.fundmate.testing.FakeLedgerRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/** The question over the ledger, from the view model to what the person sees and taps. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class AwaitingPaymentCardTest {
    @get:Rule val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)
    private val lunch = Transaction(
        "lunch",
        TransactionType.EXPENSE,
        180_000,
        Category.FOOD,
        "Cơm tấm Cô Ba",
        today,
        LocalDateTime.of(2026, 12, 23, 12, 5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        walletId = "mb",
        awaitingQr = SampleCodes.TRANSFER_180K
    )
    private val repository = FakeLedgerRepository()
    private val bank = FakeBankLauncher()
    private var edited: Transaction? = null
    private var deleted: Transaction? = null

    private fun show(vararg entries: Transaction, mode: LedgerViewMode = LedgerViewMode.LIST) {
        repository.set(*entries)
        val viewModel = AwaitingPaymentViewModel(repository, bank)
        val items = entries.toList()
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LedgerScreen(
                    uiState = LedgerUiState.Success(
                        YearMonth.from(today),
                        MonthSummary.from(items),
                        items,
                        walletNames = mapOf("mb" to "MB"),
                        today = today
                    ),
                    onAddClick = {},
                    onDelete = { deleted = it },
                    onEdit = { edited = it },
                    calendar = LedgerCalendarState(mode),
                    awaiting = awaitingPaymentState(viewModel)
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun saved(id: String) = runBlocking { repository.getById(id) }

    private fun chooseAfterNotYet(label: String) {
        composeRule.onNodeWithText("Chưa").performClick()
        composeRule.onNodeWithTag(LedgerTestTags.NOT_PAID).assertIsDisplayed()
        composeRule.onNodeWithText(label).performClick()
        composeRule.waitForIdle()
    }

    @Test fun ac81_theListAsksAboutThePayment() {
        show(lunch)
        composeRule.onNodeWithText("Đã chuyển 180.000đ cho Cơm tấm Cô Ba chưa?").assertIsDisplayed()
        composeRule.onNodeWithText("Khoản chi đã lưu lúc 12:05 · Ví: MB").assertIsDisplayed()
        composeRule.onNodeWithText("chưa rõ đã chuyển").assertDoesNotExist()
    }

    @Test fun ac81_theCalendarAsksToo_byAccountWhenThereIsNoNote() {
        show(lunch.copy(note = ""), mode = LedgerViewMode.CALENDAR)
        composeRule.onNodeWithTag(LedgerTestTags.CALENDAR).assertIsDisplayed()
        composeRule.onNodeWithText("Đã chuyển 180.000đ cho Sacombank 0011 0123 4567 8 chưa?").assertIsDisplayed()
    }

    @Test fun ac82_yes_takesTheQuestionAway() {
        show(lunch)
        composeRule.onNodeWithText("Đã chuyển").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(LedgerTestTags.AWAITING).assertDoesNotExist()
        assertFalse(checkNotNull(saved("lunch")).isAwaitingPayment)
    }

    @Test fun ac83_notYet_offersToDeleteOrFixTheEntry() {
        show(lunch)
        chooseAfterNotYet("Xoá khoản này")
        assertEquals("lunch", deleted?.id)

        chooseAfterNotYet("Sửa số tiền")
        assertEquals("lunch", edited?.id)
    }

    @Test fun ac84_openAgain_handsOverTheCodeFromTheFirstTime() {
        show(lunch)
        chooseAfterNotYet("Mở lại MB")
        assertEquals(listOf(BankApp.MB to SampleCodes.TRANSFER_180K), bank.opened)
        assertNull(ShadowToast.getTextOfLatestToast())

        bank.canOpen = false
        chooseAfterNotYet("Mở lại MB")
        assertEquals("Không mở được MB", ShadowToast.getTextOfLatestToast())
    }

    @Test fun notYet_copiesTheAccountNumber_ifTheCodeHasOne() {
        show(lunch)
        chooseAfterNotYet("Sao chép số tài khoản")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val copied = context.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text
        assertEquals("0011012345678", copied.toString())
    }

    @Test fun shopCode_isOpenedWithoutACode_andHasNoAccountToCopy() {
        show(lunch.copy(awaitingQr = ""))
        composeRule.onNodeWithText("Chưa").performClick()
        composeRule.onNodeWithText("Sao chép số tài khoản").assertDoesNotExist()
        composeRule.onNodeWithText("MB không tự điền mã này.", substring = true).assertIsDisplayed()

        composeRule.onNodeWithText("Mở lại MB").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf<Pair<BankApp, String?>>(BankApp.MB to null), bank.opened)
    }

    @Test fun ac84_the24HoursStart_onceTheQuestionHasBeenOnScreenForAMoment() {
        composeRule.mainClock.autoAdvance = false
        show(lunch)
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithTag(LedgerTestTags.AWAITING).assertIsDisplayed()
        assertNull(saved("lunch")?.askedAt)

        composeRule.mainClock.advanceTimeBy(1_000)
        assertNotNull(saved("lunch")?.askedAt)
    }

    @Test fun ac84_entryNoLongerAskedAbout_saysSo_andCanStillBeConfirmed() {
        val older = lunch.copy(id = "older", note = "Tạp hoá Hà", createdAt = 1)
        show(lunch, older)
        composeRule.onNodeWithTag(LedgerTestTags.LIST).performScrollToNode(hasText("chưa rõ đã chuyển"))
        composeRule.onNodeWithText("chưa rõ đã chuyển").assertIsDisplayed()

        composeRule.onNodeWithTag(LedgerTestTags.row("older")).performTouchInput { longClick() }
        composeRule.onNode(hasText("Đã chuyển") and hasAnyAncestor(hasTestTag(LedgerTestTags.ACTIONS))).performClick()
        composeRule.waitForIdle()

        assertFalse(checkNotNull(saved("older")).isAwaitingPayment)
        assertTrue(checkNotNull(saved("lunch")).isAwaitingPayment)
    }
}
