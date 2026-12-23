package com.nxv.fundmate.feature.ledger

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private fun hasCustomAction(label: String) = SemanticsMatcher("has custom action \"$label\"") { node ->
    node.config.getOrNull(SemanticsActions.CustomActions)?.any { it.label == label } == true
}

private fun SemanticsNodeInteraction.performCustomAction(label: String) {
    val action = fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
    action.action()
}

/**
 * The balance card and the category card now sit above the list, so on Robolectric's default 470dp-high screen the
 * entries are not composed until scrolled to. A tall screen keeps every assertion below as it was.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class LedgerScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 17)

    private fun setContent(items: List<Transaction>, onDelete: (Transaction) -> Unit = {}) {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LedgerScreen(
                    uiState = LedgerUiState.Success(YearMonth.from(today), MonthSummary.from(items), items),
                    onAddClick = {},
                    onDelete = onDelete
                )
            }
        }
    }

    @Test fun emptyMonth_showsEmptyMessage() {
        setContent(emptyList())
        composeRule.onNodeWithTag(LedgerTestTags.EMPTY).assertIsDisplayed()
        composeRule.onNodeWithText("Tháng 12/2026").assertIsDisplayed()
    }

    @Test fun ac1_expenseRowAndNegativeBalance() {
        val expense = Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today, 1)
        var deleted: Transaction? = null
        setContent(listOf(expense)) { deleted = it }

        // The category appears once in "Chi theo danh mục" and once on the row.
        assertEquals(2, composeRule.onAllNodes(hasText("Ăn uống")).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_TOTAL).assertIsDisplayed()
        // The month's expense on the balance card, the day's total and the row amount read −50.000đ.
        // (The category card now shows each category's share in %, as in the mockup, not its amount.)
        val minus50k = composeRule.onAllNodes(hasText("\u221250.000đ")).fetchSemanticsNodes()
        assertEquals(3, minus50k.size)

        // Scroll to the end so the row is above the "+" button on this small test screen.
        composeRule.onNodeWithTag(LedgerTestTags.LIST).performScrollToIndex(LAST_ITEM_INDEX)
        // The bin button gave way to swipe-to-delete; "Xoá Ăn uống" stays as the row's accessibility action.
        composeRule.onNode(hasCustomAction("Xoá Ăn uống")).performCustomAction("Xoá Ăn uống")
        assertEquals(expense, deleted)
    }

    @Test fun longPressOnRow_offersEditCopyAndDelete() {
        val expense = Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today, 1)
        var deleted: Transaction? = null
        setContent(listOf(expense)) { deleted = it }
        composeRule.onNodeWithTag(LedgerTestTags.LIST).performScrollToIndex(LAST_ITEM_INDEX)

        composeRule.onNodeWithTag(LedgerTestTags.row("a")).performTouchInput { longClick() }

        composeRule.onNodeWithTag(LedgerTestTags.ACTIONS).assertIsDisplayed()
        composeRule.onNodeWithText("Sửa khoản").assertIsDisplayed()
        composeRule.onNodeWithText("Sao chép sang ngày khác").assertIsDisplayed()
        composeRule.onNodeWithText("Xoá").performClick()
        composeRule.waitForIdle()
        assertEquals(expense, deleted)
    }

    @Test fun copyAction_opensDayPicker() {
        val expense = Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today, 1)
        setContent(listOf(expense))
        composeRule.onNodeWithTag(LedgerTestTags.LIST).performScrollToIndex(LAST_ITEM_INDEX)

        composeRule.onNode(hasCustomAction("Sao chép sang ngày khác")).performCustomAction("Sao chép sang ngày khác")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sao chép sang ngày").assertIsDisplayed()
    }

    @Test fun scanButton_opensThePicker_unlessAPictureIsBeingRead() {
        var opened = 0
        var isReading by mutableStateOf(false)
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LedgerScreen(
                    uiState = LedgerUiState.Success(YearMonth.from(today), MonthSummary.from(emptyList()), emptyList()),
                    onAddClick = {},
                    onDelete = {},
                    scan = LedgerScanState(isReading) { opened++ }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Chọn ảnh mã QR").performClick()
        assertEquals(1, opened)
        isReading = true
        composeRule.onNodeWithContentDescription("Chọn ảnh mã QR").performClick()
        assertEquals(1, opened)
    }

    @Test fun ac2_1_tappingRowOpensEdit() {
        val expense = Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today, 1)
        var edited: Transaction? = null
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LedgerScreen(
                    uiState = LedgerUiState.Success(
                        YearMonth.from(today),
                        MonthSummary.from(listOf(expense)),
                        listOf(expense)
                    ),
                    onAddClick = {},
                    onDelete = {},
                    onEdit = { edited = it }
                )
            }
        }

        composeRule.onNodeWithText("17/12 · Phở").performClick()
        assertEquals(expense, edited)
    }

    @Test fun eyeButton_hidesAndShowsTheBalance() {
        composeRule.setContent {
            var hidden by remember { mutableStateOf(false) }
            FundMateTheme(dynamicColor = false) {
                LedgerScreen(
                    uiState = LedgerUiState.Success(
                        YearMonth.from(today),
                        MonthSummary.from(emptyList()),
                        emptyList(),
                        walletsTotal = 1_250_000
                    ),
                    onAddClick = {},
                    onDelete = {},
                    balance = BalanceCardState(hidden) { hidden = !hidden }
                )
            }
        }

        composeRule.onNodeWithText("1.250.000đ").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Ẩn số dư").performClick()
        composeRule.onNodeWithText("1.250.000đ").assertDoesNotExist()
        // The balance and this month's income and expense all turn into dots.
        assertEquals(3, composeRule.onAllNodes(hasText("••••••", substring = true)).fetchSemanticsNodes().size)
        composeRule.onNodeWithContentDescription("Hiện số dư").performClick()
        composeRule.onNodeWithText("1.250.000đ").assertIsDisplayed()
    }

    @Test fun swipingARowLeft_deletesIt() {
        val expense = Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today, 1)
        var deleted: Transaction? = null
        setContent(listOf(expense)) { deleted = it }

        composeRule.onNodeWithTag(LedgerTestTags.LIST).performScrollToIndex(LAST_ITEM_INDEX)
        composeRule.onNodeWithTag(LedgerTestTags.row("a")).performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(expense, deleted)
    }

    @Test fun rowsAreGroupedUnderTheirDay() {
        val items = listOf(
            Transaction("a", TransactionType.EXPENSE, 50_000, Category.FOOD, "", today, 1),
            Transaction("b", TransactionType.INCOME, 80_000, Category.BONUS, "", today.minusDays(1), 1)
        )
        setContent(items)

        // 17/12/2026 is a Thursday, 16/12 a Wednesday.
        composeRule.onNodeWithText("Thứ Năm, 17/12").assertExists()
        composeRule.onNodeWithText("Thứ Tư, 16/12").assertExists()
    }

    private companion object {
        /** Balance card, the "by category" card, the day header, the entry. */
        const val LAST_ITEM_INDEX = 3
    }
}
