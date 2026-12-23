package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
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
import com.nxv.fundmate.core.designsystem.PastDatePickerDialog
import com.nxv.fundmate.core.designsystem.SectionHeader
import com.nxv.fundmate.core.designsystem.TABULAR_NUMBERS
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.categoryVisual
import com.nxv.fundmate.core.designsystem.percentages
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
        MoneyText(
            group.total,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * One entry as a row of a card: avatar, category, "17/12 · wallet · note" and the signed amount. Tap to edit; long
 * press for "Sửa / Sao chép sang ngày khác / Xoá"; swipe left to delete. Entries from a group fund are read-only here.
 * A payment nobody has confirmed says so, and its long press also has "Đã chuyển".
 */
@Composable
internal fun TransactionRow(
    transaction: Transaction,
    walletName: String?,
    shape: Shape,
    rows: LedgerRowActions,
    maxDate: LocalDate,
    modifier: Modifier = Modifier
) {
    val deletable = !transaction.isLinkedToGroup
    val swipeState = rememberSwipeToDismissBoxState()
    var showActions by rememberSaveable { mutableStateOf(false) }
    var pickingCopyDate by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(swipeState.currentValue) {
        if (swipeState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            rows.onDelete(transaction)
            // The row leaves the list through the data; if Undo brings it back it must not stay swiped away.
            swipeState.reset()
        }
    }
    val actions = TransactionRowActions(
        onPaid = if (transaction.isAwaitingPayment) ({ rows.onPaid(transaction) }) else null,
        onEdit = if (transaction.isEditable) ({ rows.onEdit(transaction) }) else null,
        onCopy = if (transaction.isEditable) ({ pickingCopyDate = true }) else null,
        onDelete = if (deletable) ({ rows.onDelete(transaction) }) else null
    )
    val isUnclear = transaction.isAwaitingPayment && transaction.id != rows.askedId
    SwipeToDismissBox(
        state = swipeState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = deletable,
        modifier = modifier.testTag(LedgerTestTags.row(transaction.id)),
        backgroundContent = { SwipeDeleteBackground(shape) }
    ) {
        Surface(shape = shape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            TransactionRowContent(transaction, walletName, isUnclear, actions, onShowActions = { showActions = true })
        }
    }
    if (showActions) {
        TransactionActionsSheet(transaction, actions, onDismiss = { showActions = false })
    }
    if (pickingCopyDate) {
        PastDatePickerDialog(
            initial = transaction.date,
            maxDate = maxDate,
            onDismiss = { pickingCopyDate = false },
            onConfirm = {
                pickingCopyDate = false
                rows.onCopy(transaction, it)
            },
            title = stringResource(R.string.ledger_copy_title)
        )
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
    isUnclear: Boolean,
    actions: TransactionRowActions,
    onShowActions: () -> Unit
) {
    val signed = if (transaction.type == TransactionType.EXPENSE) -transaction.amount else transaction.amount
    val label = categoryLabel(transaction.category)
    val linked = if (transaction.isLinkedToGroup) " · " + stringResource(R.string.ledger_linked) else ""
    val hasActions = actions.onEdit != null || actions.onDelete != null
    val clickModifier = if (hasActions) {
        Modifier.combinedClickable(
            onClickLabel = stringResource(if (actions.onEdit != null) R.string.edit_title else R.string.ledger_more),
            onLongClickLabel = stringResource(R.string.ledger_more),
            onLongClick = onShowActions,
            onClick = actions.onEdit ?: onShowActions
        )
    } else {
        Modifier
    }
    val deleteLabel = stringResource(R.string.ledger_delete) + " " + label
    val copyLabel = stringResource(R.string.ledger_copy)
    val a11yActions = listOfNotNull(
        actions.onCopy?.let { copy ->
            CustomAccessibilityAction(copyLabel) {
                copy()
                true
            }
        },
        actions.onDelete?.let { delete ->
            CustomAccessibilityAction(deleteLabel) {
                delete()
                true
            }
        }
    )
    Row(
        modifier = clickModifier
            .semantics { if (a11yActions.isNotEmpty()) customActions = a11yActions }
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .padding(horizontal = RowPadding, vertical = RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryAvatar(transaction.category)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(
                text = listOfNotNull(transaction.date.format(dayFormatter), walletName, transaction.note)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ") + linked,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isUnclear) {
                Text(
                    stringResource(R.string.pay_unclear),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = FundMateTheme.colors.warningText
                )
            }
        }
        MoneyText(signed, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
    }
}

private val RowMinHeight = 60.dp
private val RowVerticalPadding = 10.dp
