package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import java.time.YearMonth

private val ChartHeight = 160.dp
private val BarGap = 4.dp
private val BarCorner = 4.dp
private val MinBarHeight = 2.dp
private const val BAR_WIDTH_RATIO = 0.3f
private const val DIMMED_ALPHA = 0.4f
private const val SAMPLE_MONTHS = 6
private val SampleMonth = YearMonth.of(2026, 12)

/**
 * Two bars (income, expense) per month. When [selectedMonth] is set, the other months are dimmed.
 * Screen readers get one sentence per month instead of the bars.
 */
@Composable
fun MonthBarChart(months: List<MonthBars>, selectedMonth: YearMonth?, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val fractions = barFractions(months)
    val description = months.joinToString("; ") {
        resources.getString(
            R.string.chart_month_cd,
            it.month.monthValue,
            it.month.year,
            VndFormatter.format(it.income),
            VndFormatter.format(it.expense)
        )
    }
    val colors = FundMateTheme.colors
    Row(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        months.forEachIndexed { i, bars ->
            val alpha = if (selectedMonth == null || selectedMonth == bars.month) 1f else DIMMED_ALPHA
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().height(ChartHeight)) {
                    val barWidth = size.width * BAR_WIDTH_RATIO
                    val gap = BarGap.toPx()
                    val left = (size.width - 2 * barWidth - gap) / 2
                    listOf(fractions[i].income to colors.income, fractions[i].expense to colors.expense)
                        .forEachIndexed { index, (fraction, color) ->
                            val barHeight = if (fraction >
                                0f
                            ) {
                                maxOf(size.height * fraction, MinBarHeight.toPx())
                            } else {
                                0f
                            }
                            drawRoundRect(
                                color = color.copy(alpha = alpha),
                                topLeft = Offset(left + index * (barWidth + gap), size.height - barHeight),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(BarCorner.toPx())
                            )
                        }
                }
                Text(
                    text = stringResource(R.string.chart_month_short, bars.month.monthValue),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

private val SampleBars = List(SAMPLE_MONTHS) { i ->
    MonthBars(
        SampleMonth.minusMonths((SAMPLE_MONTHS - 1 - i).toLong()),
        8_000_000L + i * 1_000_000L,
        5_000_000L + i * 700_000L
    )
}

@Composable
private fun MonthBarChartSamples() {
    Surface { MonthBarChart(SampleBars, SampleMonth, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true)
@Composable
private fun MonthBarChartLightPreview() = FundMateTheme(darkTheme = false) { MonthBarChartSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun MonthBarChartDarkPreview() = FundMateTheme(darkTheme = true) { MonthBarChartSamples() }
