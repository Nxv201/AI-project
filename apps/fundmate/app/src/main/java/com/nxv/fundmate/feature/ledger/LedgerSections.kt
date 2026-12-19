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
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.BudgetBar
import com.nxv.fundmate.core.designsystem.CardCorner
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.DonutChart
import com.nxv.fundmate.core.designsystem.DonutSlice
import com.nxv.fundmate.core.designsystem.EmptyState
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.HeroBalanceCard
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.SectionHeader
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.categoryVisual
import com.nxv.fundmate.core.model.BudgetLevel
import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.CategoryTotal
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Transfer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Vertical space between two cards on the ledger. */
internal val SectionGap = 12.dp
private val RowPadding = 16.dp
private val SmallGap = 4.dp
private const val MIN_CATEGORIES_FOR_DONUT = 2

/** One day's entries with the day's net amount (income minus expense). */
internal data class DayGroup(val date: LocalDate, val items: List<Transaction>) {
    val total: Long = items.sumOf { if (it.type == TransactionType.EXPENSE) -it.amount else it.amount }
}

/** Groups [items] by day, keeping the order they came in (newest day first, as the repository returns them). */
internal fun groupByDay(items: List<Transaction>): List<DayGroup> =
    items.groupBy { it.date }.map { (date, day) -> DayGroup(date, day) }

/** Rounds only the outer corners of the first and last row, so a run of rows reads as one card. */
internal fun groupedRowShape(index: Int, count: Int, corner: Dp = CardCorner): Shape = RoundedCornerShape(
    topStart = if (index == 0) corner else 0.dp,
    topEnd = if (index == 0) corner else 0.dp,
    bottomStart = if (index == count - 1) corner else 0.dp,
    bottomEnd = if (index == count - 1) corner else 0.dp
)

private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM")

/** "Thứ Năm, 17/12" on the left and the day's net amount on the right. */
@Composable
internal fun DayHeader(group: DayGroup, modifier: Modifier = Modifier) {
    val weekdays = stringArrayResource(R.array.weekdays)
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = SmallGap, vertical = SmallGap),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = weekdays[group.date.dayOfWeek.value - 1] + ", " + group.date.format(dayFormatter),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        MoneyText(group.total, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * One entry as a row of a card: avatar, category, "17/12 · wallet · note" and the signed amount. Swipe left or press
 * the bin to delete (entries from a group fund cannot be deleted here); tap to edit.
 */
@Composable
internal fun TransactionRow(
    transaction: Transaction,
    walletName: String?,
    shape: Shape,
    onDelete: (Transaction) -> Unit,
    onEdit: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val deletable = !transaction.isLinkedToGroup
    val swipeState = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipeState.currentValue) {
        if (swipeState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete(transaction)
            // The row leaves the list through the data; if Undo brings it back it must not stay swiped away.
            swipeState.reset()
        }
    }
    SwipeToDismissBox(
        state = swipeState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = deletable,
        modifier = modifier.testTag(LedgerTestTags.row(transaction.id)),
        backgroundContent = { SwipeDeleteBackground(shape) }
    ) {
        Surface(shape = shape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            TransactionRowContent(transaction, walletName, deletable, onDelete, onEdit)
        }
    }
}

@Composable
private fun SwipeDeleteBackground(shape: Shape) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.errorContainer, shape)
            .padding(horizontal = RowPadding),
        contentAlignment = Alignment.CenterEnd
    ) {
        Icon(
            Icons.Outlined.Delete,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Composable
private fun TransactionRowContent(
    transaction: Transaction,
    walletName: String?,
    deletable: Boolean,
    onDelete: (Transaction) -> Unit,
    onEdit: (Transaction) -> Unit
) {
    val signed = if (transaction.type == TransactionType.EXPENSE) -transaction.amount else transaction.amount
    val label = categoryLabel(transaction.category)
    val linked = if (transaction.isLinkedToGroup) " · " + stringResource(R.string.ledger_linked) else ""
    val clickModifier = if (transaction.isEditable) {
        Modifier.clickable(onClickLabel = stringResource(R.string.edit_title)) { onEdit(transaction) }
    } else {
        Modifier
    }
    Row(
        modifier = clickModifier.fillMaxWidth().padding(start = RowPadding, top = SmallGap, bottom = SmallGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowPadding)
    ) {
        CategoryAvatar(transaction.category)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = listOfNotNull(transaction.date.format(dayFormatter), walletName, transaction.note)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ") + linked,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MoneyText(signed, style = MaterialTheme.typography.bodyLarge)
        if (deletable) {
            IconButton(onClick = { onDelete(transaction) }) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.ledger_delete) + " " + label
                )
            }
        } else {
            Box(Modifier.padding(end = RowPadding))
        }
    }
}

/** The month's budgets as rows of one card: category, "spent / limit", a bar, and a warning when close or over. */
@Composable
internal fun BudgetsCard(budgets: List<BudgetStatus>) {
    GroupedCard {
        Column(Modifier.padding(vertical = SmallGap)) {
            budgets.forEach { BudgetRow(it) }
        }
    }
}

@Composable
private fun BudgetRow(status: BudgetStatus) {
    val warning = when (status.level) {
        BudgetLevel.OK -> null
        BudgetLevel.NEAR -> stringResource(R.string.budget_near)
        BudgetLevel.OVER -> stringResource(R.string.budget_over, VndFormatter.format(status.overBy))
    }
    val warningColor = if (status.level == BudgetLevel.OVER) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(RowPadding).testTag(LedgerTestTags.BUDGET),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryAvatar(status.budget.category)
            Text(categoryLabel(status.budget.category), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(
                    R.string.budget_spent_of,
                    VndFormatter.format(status.spent),
                    VndFormatter.format(status.budget.amount)
                ),
                style = MaterialTheme.typography.bodySmall
            )
        }
        BudgetBar(status)
        if (warning != null) Text(warning, color = warningColor, style = MaterialTheme.typography.labelMedium)
    }
}

/** "Chi theo danh mục": a donut (from two categories up) over one row per category. */
@Composable
internal fun CategoryTotalsCard(totals: List<CategoryTotal>) {
    val slices = totals.map {
        DonutSlice(it.category.id, categoryLabel(it.category), it.amount, categoryVisual(it.category).color)
    }
    GroupedCard {
        Column(Modifier.padding(vertical = SmallGap), horizontalAlignment = Alignment.CenterHorizontally) {
            if (totals.size >= MIN_CATEGORIES_FOR_DONUT) {
                DonutChart(slices, stringResource(R.string.chart_total), Modifier.padding(RowPadding))
            }
            totals.forEach { total ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(RowPadding).testTag(LedgerTestTags.CATEGORY_TOTAL),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryAvatar(total.category)
                    Text(categoryLabel(total.category), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    MoneyText(-total.amount, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
