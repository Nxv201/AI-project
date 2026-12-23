package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType

/**
 * What a long press on an entry offers. Each is null when the entry does not allow it: group entries and adjustments
 * are read-only, and only a payment nobody has confirmed has [onPaid].
 */
internal data class TransactionRowActions(
    val onPaid: (() -> Unit)?,
    val onEdit: (() -> Unit)?,
    val onCopy: (() -> Unit)?,
    val onDelete: (() -> Unit)?
)

/** Opened by a long press on an entry: "Đã chuyển", "Sửa", "Sao chép sang ngày khác" and "Xoá". */
@Composable
internal fun TransactionActionsSheet(transaction: Transaction, actions: TransactionRowActions, onDismiss: () -> Unit) {
    TransactionSheet(transaction, onDismiss, Modifier.testTag(LedgerTestTags.ACTIONS)) {
        ActionItem(Icons.Outlined.Check, stringResource(R.string.pay_done), actions.onPaid, onDismiss)
        ActionItem(Icons.Outlined.Edit, stringResource(R.string.edit_title), actions.onEdit, onDismiss)
        ActionItem(Icons.Outlined.ContentCopy, stringResource(R.string.ledger_copy), actions.onCopy, onDismiss)
        ActionItem(
            Icons.Outlined.Delete,
            stringResource(R.string.ledger_delete),
            actions.onDelete,
            onDismiss,
            color = MaterialTheme.colorScheme.error
        )
    }
}

/** Bottom sheet about one entry: the entry on top, then its [items]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionSheet(
    transaction: Transaction,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    items: @Composable () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
            val signed = if (transaction.type == TransactionType.EXPENSE) -transaction.amount else transaction.amount
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryAvatar(transaction.category)
                Text(
                    categoryLabel(transaction.category),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                MoneyText(signed, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            items()
        }
    }
}

/** One thing to do in a [TransactionSheet], which it closes first. Not shown when [onClick] is null. */
@Composable
internal fun ActionItem(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)?,
    onDismiss: () -> Unit,
    color: Color = MaterialTheme.colorScheme.onSurface,
    detail: String? = null
) {
    if (onClick == null) return
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = if (detail != null) ({ Text(detail) }) else null,
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = color,
            leadingIconColor = color
        ),
        modifier = Modifier.clickable {
            onDismiss()
            onClick()
        }
    )
}
