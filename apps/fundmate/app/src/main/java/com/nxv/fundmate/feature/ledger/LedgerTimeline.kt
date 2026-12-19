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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Delete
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

private val MinTouchTarget = 48.dp
private const val WALLETS_BUTTON_ALPHA = 0.2f

@Composable
internal fun LedgerHero(state: LedgerUiState.Success, balance: BalanceCardState, onWallets: () -> Unit) {
    HeroBalanceCard(
        label = stringResource(R.string.hero_total_balance),
        balance = state.walletsTotal,
        income = state.summary.income,
        expense = state.summary.expense,
        balanceHidden = balance.hidden,
        onToggleHidden = balance.onToggle,
        modifier = Modifier.padding(bottom = SectionGap).testTag(LedgerTestTags.WALLETS_TOTAL),
        action = { WalletsButton(onWallets) }
    )
}

/** "Ví >" on the hero card: opens the wallets screen. */
@Composable
private fun WalletsButton(onClick: () -> Unit) {
    val description = stringResource(R.string.wallets_open)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = LocalContentColor.current.copy(alpha = WALLETS_BUTTON_ALPHA),
        contentColor = LocalContentColor.current,
        modifier = Modifier.heightIn(min = MinTouchTarget).semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.wallets_title), style = MaterialTheme.typography.labelLarge)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

internal fun LazyListScope.transactionSection(
    state: LedgerUiState.Success,
    days: List<DayGroup>,
    onDelete: (Transaction) -> Unit,
    onEdit: (Transaction) -> Unit,
    onCopy: (Transaction, LocalDate) -> Unit = { _, _ -> }
) {
    if (state.items.isEmpty()) {
        item(key = "empty") {
            EmptyState(
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                title = stringResource(R.string.ledger_empty_title),
                message = stringResource(R.string.ledger_empty_message),
                modifier = Modifier.testTag(LedgerTestTags.EMPTY)
            )
        }
        return
    }
    days.forEach { day ->
        item(key = "day-${day.date}") { DayHeader(day, Modifier.animateItem()) }
        itemsIndexed(day.items, key = { _, entry -> entry.id }) { index, transaction ->
            TransactionRow(
                transaction = transaction,
                walletName = state.walletNames[transaction.walletId],
                shape = groupedRowShape(index, day.items.size),
                onDelete = onDelete,
                onEdit = onEdit,
                onCopy = onCopy,
                maxDate = state.today ?: LocalDate.now(),
                modifier = Modifier.animateItem()
                    .padding(bottom = if (index == day.items.lastIndex) SectionGap else 0.dp)
            )
        }
    }
}

internal fun LazyListScope.transferSection(transfers: List<TransferRow>, onDelete: (Transfer) -> Unit) {
    if (transfers.isEmpty()) return
    item(key = "transfers-title") { SectionHeader(stringResource(R.string.ledger_transfers)) }
    itemsIndexed(transfers, key = { _, entry -> "transfer-${entry.transfer.id}" }) { index, row ->
        TransferRowItem(
            row = row,
            onDelete = onDelete,
            shape = groupedRowShape(index, transfers.size),
            modifier = Modifier.animateItem()
                .padding(bottom = if (index == transfers.lastIndex) SectionGap else 0.dp)
        )
    }
}
