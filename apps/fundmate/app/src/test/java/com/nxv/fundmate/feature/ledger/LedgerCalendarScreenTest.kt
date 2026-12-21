package com.nxv.fundmate.feature.ledger

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class LedgerCalendarScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 21)
    private val yesterday = today.minusDays(1)
    private val items = listOf(
        Transaction("t1", TransactionType.EXPENSE, 55_000, Category.FOOD, "Bún chả", today, 3),
        Transaction("y1", TransactionType.INCOME, 7_190_000, Category.SALARY, "Lương", yesterday, 2),
        Transaction("y2", TransactionType.EXPENSE, 355_000, Category.FOOD, "Lẩu", yesterday, 1)
    )

    private var addedOn: LocalDate? = null
    private var addedToday = false

    private fun setContent(startMode: LedgerViewMode = LedgerViewMode.CALENDAR) {
        composeRule.setContent {
            var mode by remember { mutableStateOf(startMode) }
            FundMateTheme(dynamicColor = false) {
                LedgerScreen(
                    uiState = LedgerUiState.Success(
                        YearMonth.from(today),
                        MonthSummary.from(items),
                        items,
                        today = today
                    ),
                    onAddClick = { addedToday = true },
                    onDelete = {},
                    calendar = LedgerCalendarState(mode, { mode = it }, { addedOn = it })
                )
            }
        }
    }

    @Test fun switchGoesFromListToCalendarAndBack() {
        setContent(LedgerViewMode.LIST)
        composeRule.onNodeWithTag(LedgerTestTags.LIST).assertIsDisplayed()
        composeRule.onNodeWithTag(LedgerTestTags.VIEW_CALENDAR).performClick()
        composeRule.onNodeWithTag(LedgerTestTags.CALENDAR).assertIsDisplayed()
        composeRule.onNodeWithTag(LedgerTestTags.VIEW_CALENDAR).assertIsSelected()
        composeRule.onNodeWithTag(LedgerTestTags.VIEW_LIST).performClick()
        composeRule.onNodeWithTag(LedgerTestTags.LIST).assertIsDisplayed()
    }

    @Test fun ac48_todayIsSelectedWithItsEntries() {
        setContent()
        composeRule.onNodeWithTag(LedgerTestTags.calendarDay(today)).assertIsSelected()
        composeRule.onNodeWithTag(LedgerTestTags.CALENDAR)
            .performScrollToNode(hasText("Bún chả", substring = true))
        composeRule.onNodeWithText("Bún chả", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Lẩu", substring = true).assertDoesNotExist()
    }

    @Test fun ac49_dayCellShowsShortIncomeAndExpense() {
        setContent()
        composeRule.onNodeWithTag(LedgerTestTags.calendarDay(yesterday))
            .assertTextContains("+7,19tr")
            .assertTextContains("\u2212355k")
    }

    @Test fun ac50_tappingADayShowsThatDay() {
        setContent()
        composeRule.onNodeWithTag(LedgerTestTags.calendarDay(yesterday)).performClick()
        composeRule.onNodeWithTag(LedgerTestTags.calendarDay(yesterday)).assertIsSelected()
        composeRule.onNodeWithTag(LedgerTestTags.CALENDAR).performScrollToNode(hasText("Lẩu", substring = true))
        composeRule.onNodeWithText("Bún chả", substring = true).assertDoesNotExist()

        composeRule.onNodeWithTag(LedgerTestTags.calendarDay(today.plusDays(2))).performClick()
        composeRule.onNodeWithTag(LedgerTestTags.CALENDAR)
            .performScrollToNode(hasText("Chưa có khoản nào trong ngày này"))
        composeRule.onNodeWithTag(LedgerTestTags.CALENDAR_EMPTY_DAY).assertIsDisplayed()
    }

    @Test fun ac51_addStartsOnTheSelectedDay() {
        setContent()
        composeRule.onNodeWithTag(LedgerTestTags.calendarDay(yesterday)).performClick()
        composeRule.onNodeWithContentDescription("Thêm khoản").performClick()
        assertEquals(yesterday, addedOn)
        assertEquals(false, addedToday)
    }
}
