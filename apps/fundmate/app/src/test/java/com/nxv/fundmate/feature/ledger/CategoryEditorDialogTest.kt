package com.nxv.fundmate.feature.ledger

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The fields of the add / edit category dialog. They are tested outside the dialog window, which Robolectric never
 * lets go idle; the save rules are plain functions tested below.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class CategoryEditorDialogTest {
    @get:Rule val composeRule = createComposeRule()

    private var name = ""
    private var icon = CategoryIcon.LABEL

    private fun setContent(startIcon: CategoryIcon = CategoryIcon.LABEL, duplicate: Boolean = false) {
        composeRule.setContent {
            var current by remember { mutableStateOf(startIcon) }
            var text by remember { mutableStateOf("") }
            FundMateTheme(dynamicColor = false) {
                CategoryEditorFields(
                    name = text,
                    onNameChange = {
                        text = it
                        name = it
                    },
                    icon = current,
                    onIconChange = {
                        current = it
                        icon = it
                    },
                    duplicate = duplicate,
                    accent = FundMateTheme.colors.expense
                )
            }
        }
    }

    @Test fun ac45_typesNameAndPicksIcon() {
        setContent()
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.LABEL)).assertIsSelected()

        composeRule.onNodeWithTag(LedgerTestTags.CATEGORY_NAME).performTextInput("Cầu lông")
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.BADMINTON)).performScrollTo().performClick()

        assertEquals("Cầu lông", name)
        assertEquals(CategoryIcon.BADMINTON, icon)
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.BADMINTON)).assertIsSelected()
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.LABEL)).assertIsNotSelected()
    }

    @Test fun ac46_editStartsFromTheCategoryIcon() {
        setContent(startIcon = CategoryIcon.COFFEE)
        composeRule.onNodeWithTag(LedgerTestTags.categoryIcon(CategoryIcon.COFFEE)).assertIsSelected()
    }

    @Test fun duplicateName_showsTheError() {
        setContent(duplicate = true)
        composeRule.onNodeWithText("Đã có danh mục này").assertExists()
    }

    @Test fun takenNames_ignoreCase_butTheEditedCategoryKeepsItsOwn() {
        val taken = setOf("cà phê", "ăn uống")
        val coffee = Category("c1", TransactionType.EXPENSE, "Cà phê")
        assertTrue(isTakenName("Ăn Uống", taken, editing = null))
        assertTrue(isTakenName("cà phê", taken, editing = null))
        assertFalse(isTakenName("CÀ PHÊ", taken, editing = coffee))
        assertTrue(isTakenName("ăn uống", taken, editing = coffee))
        assertFalse(isTakenName("Trà sữa", taken, editing = coffee))
    }

    @Test fun defaultLabelIcon_isStoredAsNone() {
        assertNull(CategoryIcon.LABEL.storedOrNull())
        assertEquals(CategoryIcon.TEA, CategoryIcon.TEA.storedOrNull())
    }
}
