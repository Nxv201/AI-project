package com.nxv.fundmate.feature.ledger

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class CategoryEditorDialogTest {
    @get:Rule val composeRule = createComposeRule()

    private var saved: Pair<String, CategoryIcon?>? = null
    private var deleted = false

    private fun setContent(editing: Category? = null, taken: Set<String> = emptySet()) {
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                CategoryEditorDialog(
                    taken = taken,
                    accent = FundMateTheme.colors.expense,
                    onDismiss = {},
                    onConfirm = { name, icon -> saved = name to icon },
                    editing = editing,
                    onDelete = { deleted = true }
                )
            }
        }
    }

    @Test fun ac45_add_namesAndPicksIcon() {
        setContent()
        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_NAME).performTextInput(" Cầu lông ")
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.BADMINTON)).performScrollTo().performClick()
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.BADMINTON)).assertIsSelected()

        composeRule.onNodeWithText("Lưu").performClick()

        assertEquals("Cầu lông" to CategoryIcon.BADMINTON, saved)
    }

    @Test fun add_withoutPickingAnIcon_savesNoIcon() {
        setContent()
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.LABEL)).assertIsSelected()
        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_NAME).performTextInput("Cà phê")
        composeRule.onNodeWithText("Lưu").performClick()
        assertEquals("Cà phê" to null, saved)
    }

    @Test fun duplicateName_cannotBeSaved() {
        setContent(taken = setOf("ăn uống"))
        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_NAME).performTextInput("Ăn uống")
        composeRule.onNodeWithText("Lưu").assertIsNotEnabled()
    }

    @Test fun ac46_edit_startsFromTheCategory_andSavesNewNameAndIcon() {
        val coffee = Category("c1", TransactionType.EXPENSE, "Cà phê", CategoryIcon.COFFEE)
        setContent(editing = coffee, taken = setOf("cà phê", "ăn uống"))
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.COFFEE)).assertIsSelected()
        composeRule.onNodeWithText("Lưu").assertIsEnabled()

        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_NAME).performTextClearance()
        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_NAME).performTextInput("Trà sữa")
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.TEA)).performScrollTo().performClick()
        composeRule.onNodeWithText("Lưu").performClick()

        assertEquals("Trà sữa" to CategoryIcon.TEA, saved)
    }

    @Test fun edit_offersDelete() {
        setContent(editing = Category("c1", TransactionType.EXPENSE, "Cà phê"))
        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_DELETE).performClick()
        assertTrue(deleted)
    }
}
