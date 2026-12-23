package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.GroupHistoryItem

/** Asks before [item] is deleted. When it was saved together with others, they can all be deleted at once. */
@Composable
internal fun DeleteEntryDialog(
    item: GroupHistoryItem,
    state: GroupDetailUiState.Success,
    onDelete: (List<GroupHistoryItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val together = remember(item, state.history) { savedTogether(item, state.history) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.group_delete_title)) },
        text = { Text(deleteMessage(LocalResources.current, item, together)) },
        confirmButton = {
            if (together.size == 1) {
                TextButton(onClick = { onDelete(together) }) { Text(stringResource(R.string.group_delete)) }
            } else {
                TextButton(onClick = { onDelete(listOf(item)) }) { Text(stringResource(R.string.group_delete_one)) }
                TextButton(onClick = { onDelete(together) }) {
                    Text(pluralStringResource(R.plurals.group_delete_all, together.size, together.size))
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

/** Everything saved together with [item], itself included; only [item] when it was saved alone. */
internal fun savedTogether(item: GroupHistoryItem, history: List<GroupHistoryItem>): List<GroupHistoryItem> =
    when (item) {
        is GroupHistoryItem.ContributionItem ->
            history.filter { it is GroupHistoryItem.ContributionItem && it.createdAt == item.createdAt }

        is GroupHistoryItem.ExpenseItem -> listOf(item)
    }

/** What the question says: how many others were saved with [item], and what my personal ledger loses. */
internal fun deleteMessage(resources: Resources, item: GroupHistoryItem, together: List<GroupHistoryItem>): String {
    fun isInMyLedger(entry: GroupHistoryItem) =
        entry is GroupHistoryItem.ContributionItem && entry.contribution.personal != null

    val isPayout = item is GroupHistoryItem.ContributionItem && item.contribution.isPayout
    val others = together.size - 1
    val personal = when {
        isInMyLedger(item) && isPayout -> resources.getString(R.string.group_delete_payout_me)
        isInMyLedger(item) -> resources.getString(R.string.group_delete_contribution_me)
        together.any { isInMyLedger(it) } -> resources.getString(R.string.group_delete_together_me)
        else -> null
    }
    return if (others == 0) {
        personal ?: resources.getString(R.string.group_delete_text)
    } else {
        listOfNotNull(resources.getQuantityString(R.plurals.group_delete_together, others, others), personal)
            .joinToString(" ")
    }
}
