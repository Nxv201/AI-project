package com.nxv.fundmate.feature.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.BudgetBar
import com.nxv.fundmate.core.designsystem.BudgetChart
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.TABULAR_NUMBERS
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.model.BudgetDetail
import com.nxv.fundmate.core.model.BudgetLevel
import com.nxv.fundmate.core.model.BudgetPeriod
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.feature.ledger.categoryLabel
import java.time.LocalDate
import java.time.YearMonth

private val ScreenPadding = 20.dp
private val ContentMaxWidth = 640.dp
private val TileShape = RoundedCornerShape(16.dp)
private val LegendDash = 14.dp

@Composable
fun BudgetDetailRoute(
    onBack: () -> Unit,
    onEditTransaction: (String) -> Unit,
    viewModel: BudgetDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BudgetDetailScreen(uiState, onBack = onBack, onTransactionClick = { onEditTransaction(it.id) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetDetailScreen(
    uiState: BudgetDetailUiState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onTransactionClick: (Transaction) -> Unit = {}
) {
    val title = uiState.category?.let { categoryLabel(it) } ?: stringResource(R.string.budget_all)
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                colors = fundMateTopBarColors(),
                title = {
                    Column {
                        Text(title, fontWeight = FontWeight.Bold, maxLines = 1)
                        val month = periodTitle(uiState.span)
                        Text(
                            listOfNotNull(month, uiState.walletName).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.add_back))
                    }
                }
            )
        }
    ) { padding ->
        val detail = uiState.detail ?: return@Scaffold
        CompositionLocalProvider(LocalBudgetKind provides uiState.span.kind) {
            DetailContent(uiState, detail, onTransactionClick, Modifier.padding(padding))
        }
    }
}

@Composable
private fun DetailContent(
    uiState: BudgetDetailUiState,
    detail: BudgetDetail,
    onTransactionClick: (Transaction) -> Unit,
    modifier: Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val width = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth()
        item(key = "summary") { SummaryCard(detail, uiState.category, uiState.carried, width) }
        item(key = "stats") { StatGrid(detail, width) }
        item(key = "chart") { ChartCard(detail, width) }
        item(key = "items-title") {
            Text(
                stringResource(R.string.budget_detail_items, periodUnit(LocalBudgetKind.current)),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = width.padding(top = 4.dp)
            )
        }
        item(key = "items") { BudgetItemsCard(detail.items, uiState.categoryId, onTransactionClick, width) }
    }
}

/** "Còn lại" (or "Đã vượt") in large, spent of limit, and the bar with today's marker. */
@Composable
private fun SummaryCard(detail: BudgetDetail, category: Category?, carried: Long, modifier: Modifier) {
    val over = detail.level == BudgetLevel.OVER
    GroupedCard(modifier.testTag(BudgetDetailTestTags.SUMMARY)) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BudgetIcon(category)
            Column(Modifier.weight(1f)) {
                val limit = detail.limit
                Text(
                    stringResource(if (over) R.string.budget_detail_over else R.string.budget_detail_left),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (over) FundMateTheme.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    if (over) detail.spent - (limit ?: 0L) else detail.remaining.coerceAtLeast(0),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (over) FundMateTheme.colors.expense else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (limit != null) {
                        stringResource(
                            R.string.budget_detail_of,
                            VndFormatter.format(detail.spent),
                            VndFormatter.format(limit)
                        )
                    } else {
                        stringResource(R.string.budget_detail_no_limit, thisPeriod(LocalBudgetKind.current))
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TABULAR_NUMBERS),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (carried > 0) {
                    Text(
                        stringResource(
                            R.string.budget_carried,
                            VndFormatter.format(carried),
                            periodUnit(LocalBudgetKind.current)
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TABULAR_NUMBERS),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        if (detail.limit != null) {
            BudgetBar(
                progress = detail.progress,
                level = detail.level,
                todayFraction = detail.todayFraction,
                showTodayLabel = true,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            )
        }
    }
}

/** The category's icon, or the layers icon for "Tất cả khoản chi". */
@Composable
internal fun BudgetIcon(category: Category?, size: Dp = 48.dp) {
    if (category != null) {
        CategoryAvatar(category, size = size)
    } else {
        Box(
            Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Layers,
                null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size / 2)
            )
        }
    }
}

/** Should spend per day, spent per day, projected month end, days left: two by two. */
@Composable
private fun StatGrid(detail: BudgetDetail, modifier: Modifier) {
    val none = stringResource(R.string.budget_stat_none)
    val pace = detail.pace
    val projected = pace.projected.takeIf { detail.isCurrent }
    val projectedOver = projected != null && detail.limit != null && projected > detail.limit
    Column(modifier.testTag(BudgetDetailTestTags.STATS), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                value = pace.dailySafe?.takeIf { detail.isCurrent }?.let(VndFormatter::format) ?: none,
                label = stringResource(R.string.budget_stat_daily_safe)
            )
            StatTile(
                value = pace.dailySpent?.let(VndFormatter::format) ?: none,
                label = stringResource(R.string.budget_stat_daily_spent)
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                value = projected?.let(VndFormatter::format) ?: none,
                label = stringResource(R.string.budget_stat_projected, periodUnit(LocalBudgetKind.current)),
                valueColor = if (projectedOver) FundMateTheme.colors.expense else Color.Unspecified
            )
            StatTile(
                value = pluralStringResource(R.plurals.budget_days, detail.daysLeft, detail.daysLeft),
                label = stringResource(R.string.budget_stat_days, periodUnit(LocalBudgetKind.current))
            )
        }
    }
}

@Composable
private fun RowScope.StatTile(value: String, label: String, valueColor: Color = Color.Unspecified) {
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(TileShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TABULAR_NUMBERS
            ),
            color = valueColor,
            maxLines = 1
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Cumulative spending against the even pace and the limit, with a legend. */
@Composable
private fun ChartCard(detail: BudgetDetail, modifier: Modifier) {
    val over = detail.level == BudgetLevel.OVER
    val lineColor = if (over) FundMateTheme.colors.expense else MaterialTheme.colorScheme.primary
    val guideColor = MaterialTheme.colorScheme.onSurfaceVariant
    GroupedCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.budget_chart_title, periodUnit(LocalBudgetKind.current)),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
            BudgetChart(
                cumulative = detail.cumulative,
                days = detail.period.days,
                limit = detail.limit,
                projected = detail.pace.projected.takeIf { detail.isCurrent },
                over = over,
                description = stringResource(
                    R.string.budget_chart_cd,
                    VndFormatter.format(detail.spent),
                    detail.limit?.let(VndFormatter::format) ?: stringResource(R.string.budget_stat_none)
                ),
                modifier = Modifier.padding(top = 4.dp).testTag(BudgetDetailTestTags.CHART)
            )
            Row {
                val axis = MaterialTheme.typography.labelSmall
                val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
                Text(detail.period.start.format(RangeFormatter), style = axis, color = axisColor)
                Text(
                    detail.period.end.format(RangeFormatter),
                    style = axis,
                    color = axisColor,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem(lineColor, dashed = false, stringResource(R.string.budget_chart_actual))
                if (detail.limit != null) {
                    LegendItem(guideColor, dashed = true, stringResource(R.string.budget_chart_even))
                }
                if (detail.isCurrent) {
                    LegendItem(lineColor, dashed = true, stringResource(R.string.budget_chart_projected))
                }
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, dashed: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val pieces = if (dashed) 2 else 1
            repeat(pieces) {
                Box(
                    Modifier
                        .width(if (dashed) LegendDash / 2 - 1.dp else LegendDash)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

object BudgetDetailTestTags {
    const val SUMMARY = "budget_detail_summary"
    const val STATS = "budget_detail_stats"
    const val CHART = "budget_detail_chart"
    const val ITEMS = "budget_detail_items"
}

@Preview(showBackground = true)
@Composable
private fun BudgetDetailPreview() {
    val month = YearMonth.of(2026, 12)
    val today = LocalDate.of(2026, 12, 20)
    val items = listOf(
        Transaction("a", TransactionType.EXPENSE, 450_000, Category.FOOD, "Lẩu", today.minusDays(1), 1),
        Transaction("b", TransactionType.EXPENSE, 1_200_000, Category.FOOD, "", today.minusDays(9), 2)
    )
    val detail = BudgetDetail.of(Category.FOOD.id, 3_000_000, items, BudgetPeriod.month(month), today)
    FundMateTheme(dynamicColor = false) {
        BudgetDetailScreen(BudgetDetailUiState(month, today, Category.FOOD.id, Category.FOOD, detail))
    }
}
