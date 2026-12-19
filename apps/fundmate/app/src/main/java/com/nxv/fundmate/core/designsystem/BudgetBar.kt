package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.Category

private val BarHeight = 8.dp
private const val SAMPLE_LIMIT = 1_000_000L
private val SampleSpent = listOf(300_000L, 850_000L, 1_400_000L)

/** Spending against a limit: green, amber from 80 % ([BudgetStatus.NEAR_PERCENT]), red once over. */
@Composable
fun BudgetBar(status: BudgetStatus, modifier: Modifier = Modifier) {
    val color = budgetBarColor(status.level, FundMateTheme.colors, MaterialTheme.colorScheme.primary)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(BarHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(status.progress, 0f..1f) }
    ) {
        Box(Modifier.fillMaxWidth(status.progress).fillMaxHeight().clip(CircleShape).background(color))
    }
}

@Composable
private fun BudgetBarSamples() {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SampleSpent.forEach {
                BudgetBar(BudgetStatus(Budget(Category.FOOD, SAMPLE_LIMIT), it))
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
