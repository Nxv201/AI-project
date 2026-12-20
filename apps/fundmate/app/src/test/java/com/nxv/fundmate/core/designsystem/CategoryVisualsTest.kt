package com.nxv.fundmate.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.DefaultCategory
import com.nxv.fundmate.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryVisualsTest {
    private val expectedColors = mapOf(
        DefaultCategory.FOOD to CategoryOrange,
        DefaultCategory.TRANSPORT to CategoryBlue,
        DefaultCategory.SHOPPING to CategoryPink,
        DefaultCategory.BILLS to CategoryPurple,
        DefaultCategory.ENTERTAINMENT to CategoryYellow,
        DefaultCategory.HEALTH to CategoryRed,
        DefaultCategory.GROUP_FUND to CategoryTeal,
        DefaultCategory.SALARY to CategoryGreen,
        DefaultCategory.BONUS to CategoryIndigo,
        DefaultCategory.OTHER_EXPENSE to CategorySlate,
        DefaultCategory.OTHER_INCOME to CategorySlate,
        DefaultCategory.ADJUSTMENT_IN to CategorySlate,
        DefaultCategory.ADJUSTMENT_OUT to CategorySlate
    )

    @Test fun everyDefaultCategory_hasItsColourAndNotTheCustomIcon() {
        assertEquals(DefaultCategory.entries.toSet(), expectedColors.keys)
        DefaultCategory.entries.forEach { default ->
            val visual = categoryVisual(Category.of(default))
            assertEquals(default.name, expectedColors.getValue(default), visual.color)
            assertNotEquals(default.name, Icons.AutoMirrored.Rounded.Label, visual.icon)
        }
    }

    @Test fun customCategory_sameIdGivesSameVisual() {
        val a = Category("id-123", TransactionType.EXPENSE, "Thú cưng")
        val b = Category("id-123", TransactionType.EXPENSE, "Tên khác")
        assertEquals(categoryVisual(a), categoryVisual(a))
        assertEquals(categoryVisual(a), categoryVisual(b))
    }

    @Test fun customCategory_usesLabelIconAndPaletteColour() {
        val visual = categoryVisual(Category("id-123", TransactionType.EXPENSE, "Thú cưng"))
        assertEquals(Icons.AutoMirrored.Rounded.Label, visual.icon)
        assertTrue(visual.color in CategoryPalette)
    }

    @Test fun customCategory_negativeHashCodeStillGivesPaletteColour() {
        // "polygenelubricants".hashCode() == Int.MIN_VALUE
        val id = "polygenelubricants"
        assertEquals(Int.MIN_VALUE, id.hashCode())
        assertTrue(categoryVisual(Category(id, TransactionType.EXPENSE, "x")).color in CategoryPalette)
    }

    @Test fun customCategory_namedLikeBuiltInIdIsStillCustom() {
        val visual = categoryVisual(Category("FOOD", TransactionType.EXPENSE, "Ăn vặt"))
        assertEquals(Icons.AutoMirrored.Rounded.Label, visual.icon)
    }

    @Test fun ac45_customCategory_usesThePickedIcon_andKeepsItsColour() {
        val plain = categoryVisual(Category("id-123", TransactionType.EXPENSE, "Cầu lông"))
        val picked = categoryVisual(Category("id-123", TransactionType.EXPENSE, "Cầu lông", CategoryIcon.BADMINTON))
        assertEquals(CategoryIcon.BADMINTON.vector, picked.icon)
        assertEquals(plain.color, picked.color)
    }

    @Test fun pickableIcons_areAtLeast100_allDifferent_andNoneIsABuiltInIcon() {
        val vectors = CategoryIcon.entries.map { it.vector }
        assertTrue(vectors.size >= 100)
        assertEquals(vectors.size, vectors.toSet().size)
        val builtIn = DefaultCategory.entries.map { categoryVisual(Category.of(it)).icon }.toSet()
        assertTrue(vectors.none { it in builtIn })
        assertEquals(Icons.AutoMirrored.Rounded.Label, CategoryIcon.LABEL.vector)
    }

    @Test fun iconKeys_readBackByName() {
        CategoryIcon.entries.forEach { assertEquals(it, CategoryIcon.fromKey(it.name)) }
        assertEquals(null, CategoryIcon.fromKey(null))
        assertEquals(null, CategoryIcon.fromKey("UNKNOWN"))
    }
}
