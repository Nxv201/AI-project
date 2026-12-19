package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.Transfer
import com.nxv.fundmate.core.model.Wallet
import java.time.format.DateTimeFormatter

private val transferDayFormatter = DateTimeFormatter.ofPattern("dd/MM")

/** "Tiền mặt → Vietcombank  300.000đ": no sign, a transfer is neither income nor expense. */
@Composable
internal fun TransferRowItem(
    row: TransferRow,
    onDelete: (Transfer) -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val title = stringResource(R.string.ledger_transfer_row, row.fromName, row.toName)
    Surface(shape = shape, color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = 16.dp,
                top = 4.dp,
                bottom = 4.dp
            ).testTag(LedgerTestTags.TRANSFER),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(Icons.Outlined.SwapHoriz, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    listOf(row.transfer.date.format(transferDayFormatter), row.transfer.note)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(VndFormatter.format(row.transfer.amount), style = MaterialTheme.typography.bodyLarge)
            IconButton(onClick = { onDelete(row.transfer) }) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.ledger_delete) + " " + title
                )
            }
        }
    }
}

/** "Tất cả ví" plus one chip per wallet; picking one narrows the list and the month totals to it. */
@Composable
internal fun WalletFilterRow(wallets: List<Wallet>, selectedId: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag(LedgerTestTags.WALLET_FILTER)
    ) {
        item {
            FilterChip(
                selected = selectedId == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.ledger_all_wallets)) }
            )
        }
        items(wallets, key = { it.id }) { wallet ->
            FilterChip(
                selected = selectedId == wallet.id,
                onClick = { onSelect(wallet.id) },
                label = { Text(wallet.name) }
            )
        }
    }
}

/** Asks once whether the "Tiền mặt" balance matches the cash in hand. */
@Composable
internal fun BalanceHintCard(onAdjust: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag(LedgerTestTags.BALANCE_HINT)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.ledger_balance_hint), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onAdjust) { Text(stringResource(R.string.wallets_adjust)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.ledger_balance_hint_later)) }
            }
        }
    }
}
