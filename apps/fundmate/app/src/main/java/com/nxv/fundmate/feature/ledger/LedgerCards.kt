package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.BudgetBar
import com.nxv.fundmate.core.designsystem.CardCorner
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.DonutChart
import com.nxv.fundmate.core.designsystem.DonutSlice
import com.nxv.fundmate.core.designsystem.EmptyState
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.HeroBalanceCard
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.SectionHeader
import com.nxv.fundmate.core.designsystem.TABULAR_NUMBERS
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.categoryVisual
import com.nxv.fundmate.core.designsystem.percentages
import com.nxv.fundmate.core.model.BudgetLevel
import com.nxv.fundmate.core.model.BudgetOverview
import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.CategoryTotal
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Transfer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * "Ngân sách" card: title and "Xem tất cả", then "Có thể chi X · còn N ngày", the month's total bar with the
 * "Hôm nay" marker, and the limits closest to (or furthest over) their amount.
 */
@Composable
internal fun BudgetsCard(overview: BudgetOverview, onSeeAll: () -> Unit, modifier: Modifier = Modifier) {
    GroupedCard(modifier) {
        Column(
            Modifier.padding(horizontal = CardPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardTitle(stringResource(R.string.budget_card_title), Modifier.weight(1f))
                TextButton(onClick = onSeeAll) { Text(stringResource(R.string.section_see_all)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.budget_card_can_spend, VndFormatter.format(overview.canSpend)),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TABULAR_NUMBERS
                    ),
                    color = if (overview.level == BudgetLevel.OVER) {
                        FundMateTheme.colors.expense
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.weight(1f)
                )
                if (overview.todayFraction != null) {
                    Text(
                        pluralStringResource(R.plurals.budget_card_days, overview.daysLeft, overview.daysLeft),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            BudgetBar(overview.progress, overview.level, todayFraction = overview.todayFraction)
            overview.rows.take(CARD_ROWS).forEach { BudgetRow(it) }
        }
    }
}

private const val CARD_ROWS = 2

/** Bold title inside a card, e.g. "Ngân sách" or "Chi theo danh mục". */
@Composable
private fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        modifier = modifier.semantics { heading() }
    )
}

@Composable
private fun BudgetRow(status: BudgetStatus) {
    val over = status.level == BudgetLevel.OVER
    Row(
        modifier = Modifier.fillMaxWidth().testTag(LedgerTestTags.BUDGET),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(categoryLabel(status.budget.category), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(
            if (over) {
                stringResource(R.string.budget_over, VndFormatter.format(status.overBy))
            } else {
                stringResource(R.string.budget_remaining, VndFormatter.format(status.remaining))
            },
            style = MaterialTheme.typography.bodySmall.copy(
                fontFeatureSettings = TABULAR_NUMBERS,
                fontWeight = if (over) FontWeight.SemiBold else null
            ),
            color = if (over) FundMateTheme.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** "Chi theo danh mục": a small donut with the total in the middle, and a legend of name and share beside it. */
@Composable
internal fun CategoryTotalsCard(totals: List<CategoryTotal>, modifier: Modifier = Modifier) {
    val slices = totals.map {
        DonutSlice(it.category.id, categoryLabel(it.category), it.amount, categoryVisual(it.category).color)
    }
    val percents = remember(totals) { percentages(totals.map { it.amount }) }
    GroupedCard(modifier) {
        Row(
            Modifier.padding(CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CardPadding)
        ) {
            DonutChart(slices, stringResource(R.string.chart_total), diameter = SmallDonut)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CardTitle(stringResource(R.string.ledger_by_category))
                totals.forEachIndexed { index, total ->
                    LegendRow(total, percents[index])
                }
            }
        }
    }
}

@Composable
private fun LegendRow(total: CategoryTotal, percent: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().testTag(LedgerTestTags.CATEGORY_TOTAL),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(LegendDot).clip(CircleShape).background(categoryVisual(total.category).color))
        Text(
            categoryLabel(total.category),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            stringResource(R.string.chart_percent, percent),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TABULAR_NUMBERS),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private val CardPadding = 16.dp
private val SmallDonut = 112.dp
private val LegendDot = 10.dp
