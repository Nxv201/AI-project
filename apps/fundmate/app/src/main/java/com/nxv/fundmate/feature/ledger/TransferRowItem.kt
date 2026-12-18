package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.Transfer
import java.time.format.DateTimeFormatter

private val transferDayFormatter = DateTimeFormatter.ofPattern("dd/MM")

/** "Tiền mặt → Vietcombank  300.000đ": no sign, a transfer is neither income nor expense. */
@Composable
internal fun TransferRowItem(row: TransferRow, onDelete: (Transfer) -> Unit) {
    val title = stringResource(R.string.ledger_transfer_row, row.fromName, row.toName)
    ListItem(
        leadingContent = { Icon(Icons.Outlined.SwapHoriz, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                listOf(row.transfer.date.format(transferDayFormatter), row.transfer.note)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(VndFormatter.format(row.transfer.amount))
                IconButton(onClick = { onDelete(row.transfer) }) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription =
                            stringResource(R.string.ledger_delete) + " " + title
                    )
                }
            }
        },
        modifier = Modifier.testTag(LedgerTestTags.TRANSFER)
    )
}
