package com.nxv.fundmate.core.designsystem

import androidx.compose.ui.graphics.Color
import com.nxv.fundmate.core.model.BudgetLevel
import java.time.YearMonth
import kotlin.math.roundToInt

private const val PERCENT_TOTAL = 100
private const val FULL_CIRCLE = 360f
private const val DEFAULT_MAX_SLICES = 5
private const val OTHER_KEY = "other"

/** One slice of a donut chart: [amount] is a positive number of đồng. */
data class DonutSlice(val key: String, val label: String, val amount: Long, val color: Color)

/** Income and expense of one month, for the bar chart. */
data class MonthBars(val month: YearMonth, val income: Long, val expense: Long)

/** Bar heights as a share (0..1) of the tallest bar in the chart. */
data class BarFraction(val income: Float, val expense: Float)

/**
 * Drops empty slices, sorts the rest largest first and, when there are more than [maxSlices], folds the smallest ones
 * into one "other" slice so the chart never shows more than [maxSlices] slices.
 */
fun mergeSmallSlices(
    slices: List<DonutSlice>,
    otherLabel: String,
    otherColor: Color,
    maxSlices: Int = DEFAULT_MAX_SLICES
): List<DonutSlice> {
    val sorted = slices.filter { it.amount > 0 }.sortedByDescending { it.amount }
    if (sorted.size <= maxSlices) return sorted
    val rest = sorted.drop(maxSlices - 1)
    val other = DonutSlice(OTHER_KEY, otherLabel, rest.sumOf { it.amount }, otherColor)
    return sorted.take(maxSlices - 1) + other
}

/** Whole-number percentages of [amounts] that always add up to 100 (largest remainder); all 0 when the total is 0. */
fun percentages(amounts: List<Long>): List<Int> {
    val positive = amounts.map { it.coerceAtLeast(0) }
    val total = positive.sum()
    if (total <= 0) return positive.map { 0 }
    val floors = positive.map { it * PERCENT_TOTAL / total }
    val remainders = positive.map { it * PERCENT_TOTAL % total }
    val missing = PERCENT_TOTAL - floors.sum().toInt()
    val bonus = remainders.indices.sortedByDescending { remainders[it] }.take(missing).toSet()
    return floors.mapIndexed { index, floor -> (floor + if (index in bonus) 1 else 0).toInt() }
}

/** Degrees each amount takes of the full circle; they add up to 360, or all 0 when the total is 0. */
fun sweepAngles(amounts: List<Long>): List<Float> {
    val positive = amounts.map { it.coerceAtLeast(0) }
    val total = positive.sum()
    return positive.map { if (total <= 0) 0f else (it.toDouble() / total * FULL_CIRCLE).toFloat() }
}

/** Index of the slice that contains [angleDeg] (measured from the first slice's start), or null when there is none. */
fun sliceIndexAt(angleDeg: Float, sweeps: List<Float>): Int? {
    val angle = ((angleDeg % FULL_CIRCLE) + FULL_CIRCLE) % FULL_CIRCLE
    var end = 0f
    sweeps.forEachIndexed { index, sweep ->
        end += sweep
        if (angle < end) return index
    }
    // Float rounding can leave the last sliver uncovered; it belongs to the last non-empty slice.
    return sweeps.indexOfLast { it > 0f }.takeIf { it >= 0 }
}

/** Heights of each month's bars relative to the tallest bar of all months; 0 when every amount is 0. */
fun barFractions(months: List<MonthBars>): List<BarFraction> {
    val max = months.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0L
    if (max <= 0) return months.map { BarFraction(0f, 0f) }
    return months.map {
        BarFraction(it.income.coerceAtLeast(0).toFloat() / max, it.expense.coerceAtLeast(0).toFloat() / max)
    }
}

/** 0..100 for a ring's centre label; out-of-range and NaN values are clamped. */
fun ringPercent(fraction: Float): Int =
    if (fraction.isNaN()) 0 else (fraction.coerceIn(0f, 1f) * PERCENT_TOTAL).roundToInt()

/** Budget bar colour: [okColor] under 80 %, warning from 80 %, expense colour once over the limit. */
fun budgetBarColor(level: BudgetLevel, colors: FundMateColors, okColor: Color): Color = when (level) {
    BudgetLevel.OK -> okColor
    BudgetLevel.NEAR -> colors.warning
    BudgetLevel.OVER -> colors.expense
}

/** Lengths of a two-sided bar, each 0..1 of its half: [shortfall] grows to the left, [surplus] to the right. */
data class SplitBar(val shortfall: Float, val surplus: Float)

/** Bar for [balance] drawn against the largest absolute balance [maxAbs]; both sides are 0 when [maxAbs] is 0. */
fun splitBar(balance: Long, maxAbs: Long): SplitBar {
    if (maxAbs <= 0) return SplitBar(0f, 0f)
    val share = (kotlin.math.abs(balance).toFloat() / maxAbs).coerceIn(0f, 1f)
    return when {
        balance > 0 -> SplitBar(0f, share)
        balance < 0 -> SplitBar(share, 0f)
        else -> SplitBar(0f, 0f)
    }
}
