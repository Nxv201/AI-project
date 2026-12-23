package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.RoundIconButton

/** What can be done with the group itself. Deleting it asks first. */
@Composable
internal fun GroupDetailMenu(groupName: String, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    var asksToDelete by rememberSaveable { mutableStateOf(false) }
    Box {
        RoundIconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.ledger_more))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            listOf(R.string.group_edit to onEdit, R.string.group_remove to { asksToDelete = true })
                .forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        onClick = {
                            menuOpen = false
                            action()
                        }
                    )
                }
        }
    }
    if (asksToDelete) {
        AlertDialog(
            onDismissRequest = { asksToDelete = false },
            title = { Text(stringResource(R.string.group_remove_title, groupName)) },
            text = { Text(stringResource(R.string.group_remove_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asksToDelete = false
                        onDelete()
                    }
                ) { Text(stringResource(R.string.group_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { asksToDelete = false }) { Text(stringResource(R.string.add_cancel)) }
            }
        )
    }
}
