package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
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

/** What a long press on an entry offers. Each is null when the entry does not allow it (group or adjustment). */
internal data class TransactionRowActions(
    val onEdit: (() -> Unit)?,
    val onCopy: (() -> Unit)?,
    val onDelete: (() -> Unit)?
)

/**
 * Bottom sheet opened by a long press on an entry: the entry on top, then "Sửa", "Sao chép sang ngày khác" and
 * "Xoá". Picking one closes the sheet first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionActionsSheet(transaction: Transaction, actions: TransactionRowActions, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 8.dp).testTag(LedgerTestTags.ACTIONS)) {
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
}

@Composable
private fun ActionItem(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)?,
    onDismiss: () -> Unit,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    if (onClick == null) return
    ListItem(
        headlineContent = { Text(label) },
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
