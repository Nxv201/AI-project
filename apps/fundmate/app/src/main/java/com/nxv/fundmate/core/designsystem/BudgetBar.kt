package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetLevel
import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.Category

private val BarHeight = 8.dp
private val MarkerHeight = 16.dp
private val MarkerWidth = 2.dp
private val LabelShape = RoundedCornerShape(6.dp)
private const val SAMPLE_LIMIT = 1_000_000L
private const val SAMPLE_TODAY = 0.645f
private val SampleSpent = listOf(300_000L, 850_000L, 1_400_000L)

/** Spending against a limit: green within it, red once over. */
@Composable
fun BudgetBar(status: BudgetStatus, modifier: Modifier = Modifier, todayFraction: Float? = null) =
    BudgetBar(status.progress, status.level, modifier, todayFraction)

/**
 * Bar filled to [progress] (0..1): green within the limit, red when [level] is over. [todayFraction] draws the
 * "Hôm nay" marker: how much of the month has gone by, so a fill past it means spending faster than an even pace.
 * [showTodayLabel] adds the "Hôm nay" tag under the marker.
 */
@Composable
fun BudgetBar(
    progress: Float,
    level: BudgetLevel,
    modifier: Modifier = Modifier,
    todayFraction: Float? = null,
    showTodayLabel: Boolean = false
) {
    val color = budgetBarColor(level, FundMateTheme.colors, MaterialTheme.colorScheme.primary)
    val fill = progress.coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(MarkerHeight), contentAlignment = Alignment.CenterStart) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BarHeight)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fill, 0f..1f) }
            ) {
                Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(color))
            }
            if (todayFraction != null) {
                Box(
                    Modifier
                        .offset(x = maxWidth * todayFraction.coerceIn(0f, 1f) - MarkerWidth / 2)
                        .width(MarkerWidth)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.onSurface)
                )
            }
        }
        if (todayFraction != null && showTodayLabel) TodayLabel(todayFraction.coerceIn(0f, 1f))
    }
}

/** "Hôm nay" tag centred under the marker, kept inside the bar's width. */
@Composable
private fun TodayLabel(fraction: Float) {
    Box(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(
            stringResource(R.string.budget_today),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clearAndSetSemantics {}
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0))
                    val center = (constraints.maxWidth * fraction).toInt()
                    val x = (center - placeable.width / 2).coerceIn(0, constraints.maxWidth - placeable.width)
                    layout(constraints.maxWidth, placeable.height) { placeable.place(x, 0) }
                }
                .clip(LabelShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun BudgetBarSamples() {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SampleSpent.forEachIndexed { i, spent ->
                BudgetBar(
                    BudgetStatus(Budget(Category.FOOD, SAMPLE_LIMIT), spent).let { it.progress },
                    BudgetStatus(Budget(Category.FOOD, SAMPLE_LIMIT), spent).level,
                    todayFraction = SAMPLE_TODAY,
                    showTodayLabel = i == 0
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BudgetBarLightPreview() = FundMateTheme(darkTheme = false) { BudgetBarSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun BudgetBarDarkPreview() = FundMateTheme(darkTheme = true) { BudgetBarSamples() }
