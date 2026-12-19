package com.nxv.fundmate.core.designsystem

import androidx.compose.ui.graphics.Color
import com.nxv.fundmate.core.model.BudgetLevel
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChartMathTest {
    private val other = Color.Gray

    private fun slice(key: String, amount: Long) = DonutSlice(key, key, amount, Color.Red)

    @Test fun mergeSmallSlices_fiveOrFewer_sortedAndUnchanged() {
        val result = mergeSmallSlices(listOf(slice("a", 10), slice("b", 30), slice("c", 20)), "Khác", other)
        assertEquals(listOf("b", "c", "a"), result.map { it.key })
    }

    @Test fun mergeSmallSlices_moreThanFive_foldsSmallestIntoOther() {
        val slices = listOf(10L, 70L, 60L, 50L, 40L, 30L, 20L).mapIndexed { i, v -> slice("s$i", v) }
        val result = mergeSmallSlices(slices, "Khác", other)
        assertEquals(5, result.size)
        assertEquals(listOf(70L, 60L, 50L, 40L), result.take(4).map { it.amount })
        assertEquals(30L + 20L + 10L, result.last().amount)
        assertEquals("Khác", result.last().label)
        assertEquals(other, result.last().color)
        assertEquals(slices.sumOf { it.amount }, result.sumOf { it.amount })
    }

    @Test fun mergeSmallSlices_dropsEmptyAndHandlesNone() {
        assertEquals(listOf("a"), mergeSmallSlices(listOf(slice("a", 5), slice("z", 0)), "Khác", other).map { it.key })
        assertEquals(emptyList<DonutSlice>(), mergeSmallSlices(emptyList(), "Khác", other))
    }

    @Test fun percentages_alwaysAddUpTo100() {
        assertEquals(listOf(34, 33, 33), percentages(listOf(1, 1, 1)))
        assertEquals(100, percentages(listOf(1_200_000, 600_000, 450_000, 300_000, 200_000, 100_000)).sum())
        assertEquals(listOf(100), percentages(listOf(42)))
    }

    @Test fun percentages_zeroOrEmptyTotalGivesZeros() {
        assertEquals(listOf(0, 0), percentages(listOf(0, 0)))
        assertEquals(emptyList<Int>(), percentages(emptyList()))
    }

    @Test fun sweepAngles_addUpToFullCircle() {
        val sweeps = sweepAngles(listOf(1, 2, 3, 4))
        assertEquals(360f, sweeps.sum(), 0.01f)
        assertEquals(36f, sweeps[0], 0.01f)
        assertEquals(listOf(0f, 0f), sweepAngles(listOf(0, 0)))
    }

    @Test fun sliceIndexAt_findsSliceAndWrapsAngles() {
        val sweeps = listOf(90f, 90f, 180f)
        assertEquals(0, sliceIndexAt(0f, sweeps))
        assertEquals(0, sliceIndexAt(89.9f, sweeps))
        assertEquals(1, sliceIndexAt(90f, sweeps))
        assertEquals(2, sliceIndexAt(180f, sweeps))
        assertEquals(2, sliceIndexAt(-10f, sweeps))
        assertEquals(0, sliceIndexAt(360f, sweeps))
        assertEquals(1, sliceIndexAt(450f, sweeps))
    }

    @Test fun sliceIndexAt_noSlices_returnsNull() {
        assertNull(sliceIndexAt(10f, emptyList()))
        assertNull(sliceIndexAt(10f, listOf(0f, 0f)))
    }

    @Test fun barFractions_tallestBarIsOne() {
        val dec = YearMonth.of(2026, 12)
        val result = barFractions(listOf(MonthBars(dec.minusMonths(1), 100, 50), MonthBars(dec, 40, 200)))
        assertEquals(BarFraction(0.5f, 0.25f), result[0])
        assertEquals(BarFraction(0.2f, 1f), result[1])
    }

    @Test fun barFractions_allZeroOrEmpty() {
        assertEquals(listOf(BarFraction(0f, 0f)), barFractions(listOf(MonthBars(YearMonth.of(2026, 12), 0, 0))))
        assertEquals(emptyList<BarFraction>(), barFractions(emptyList()))
    }

    @Test fun ringPercent_isClamped() {
        assertEquals(0, ringPercent(-0.5f))
        assertEquals(60, ringPercent(0.6f))
        assertEquals(100, ringPercent(3f))
        assertEquals(0, ringPercent(Float.NaN))
    }

    @Test fun budgetBarColor_followsLevel() {
        val ok = Color.Blue
        assertEquals(ok, budgetBarColor(BudgetLevel.OK, LightFundMateColors, ok))
        assertEquals(LightFundMateColors.warning, budgetBarColor(BudgetLevel.NEAR, LightFundMateColors, ok))
        assertEquals(LightFundMateColors.expense, budgetBarColor(BudgetLevel.OVER, LightFundMateColors, ok))
    }
}
