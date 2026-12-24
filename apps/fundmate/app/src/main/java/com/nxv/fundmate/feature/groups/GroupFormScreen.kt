package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberBalance
import com.nxv.fundmate.core.model.MemberRole
import kotlin.math.abs

/** Creates a group, or edits one when the route has a group id. [onSaved] gets the id of the group either way. */
@Composable
fun GroupFormRoute(onBack: () -> Unit, onSaved: (String) -> Unit, viewModel: GroupFormViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.savedGroupId) {
        uiState.savedGroupId?.let(onSaved)
    }
    GroupFormScreen(
        uiState = uiState,
        onBack = onBack,
        onNameChange = viewModel::onNameChange,
        onMemberNameChange = viewModel::onMemberNameChange,
        onAddMember = viewModel::onAddMember,
        onRemoveMember = viewModel::onRemoveMember,
        onTreasurerChange = viewModel::onTreasurerChange,
        onSave = viewModel::onSave,
        onBringBack = viewModel::onBringBack,
        onFocusMoved = viewModel::onFocusMoved
    )
}

@Composable
fun GroupFormScreen(
    uiState: GroupFormUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onMemberNameChange: (Int, String) -> Unit,
    onAddMember: () -> Unit,
    onRemoveMember: (Int) -> Unit,
    onTreasurerChange: (Int) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onBringBack: (String) -> Unit = {},
    onFocusMoved: () -> Unit = {}
) {
    val title = stringResource(if (uiState.isEditing) R.string.group_edit else R.string.groups_create)
    FormScaffold(title = title, onBack = onBack, modifier = modifier) {
        if (uiState.isLoading) return@FormScaffold
        OutlinedTextField(
            value = uiState.name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.create_group_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(R.string.create_group_members), style = MaterialTheme.typography.labelLarge)
        val duplicates = uiState.duplicateIndexes
        val formerNames = uiState.formerNameIndexes
        uiState.rows.forEachIndexed { index, row ->
            key(row.id.ifEmpty { index }) {
                MemberRowField(
                    row = row,
                    index = index,
                    isTreasurer = uiState.treasurerIndex == index,
                    error = when (index) {
                        in duplicates -> stringResource(R.string.create_group_duplicate)
                        in formerNames -> stringResource(R.string.group_edit_former_name)
                        else -> null
                    },
                    onNameChange = { onMemberNameChange(index, it) },
                    onRemove = { onRemoveMember(index) },
                    onTreasurer = { onTreasurerChange(index) },
                    onFocusMoved = onFocusMoved.takeIf { uiState.focusRow == index }
                )
            }
        }
        TextButton(onClick = onAddMember) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(stringResource(R.string.create_group_add_member))
        }
        if (uiState.isEditing) {
            Text(stringResource(R.string.group_edit_new_members), style = MaterialTheme.typography.bodySmall)
        }
        if (uiState.treasurerFellToMe) {
            Text(
                stringResource(
                    R.string.group_edit_treasurer_me,
                    uiState.memberNames.first().ifBlank { GroupFormViewModel.DEFAULT_ME_NAME }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = FundMateTheme.colors.warningText
            )
        }
        AwaySection(uiState.away, onBringBack)
        Button(onClick = onSave, enabled = uiState.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_save))
        }
    }
}

/** One member: the treasurer mark, the name, and a button that takes them off the list, which "me" does not have. */
@Composable
private fun MemberRowField(
    row: MemberRow,
    index: Int,
    isTreasurer: Boolean,
    error: String?,
    onNameChange: (String) -> Unit,
    onRemove: () -> Unit,
    onTreasurer: () -> Unit,
    /** Set when the cursor should move here. */
    onFocusMoved: (() -> Unit)?
) {
    val focusRequester = remember { FocusRequester() }
    // Only where the cursor is and what the keyboard is composing; the name itself is the row's.
    var field by remember { mutableStateOf(TextFieldValue(row.name)) }
    if (onFocusMoved != null) {
        LaunchedEffect(Unit) {
            // Not before the row has its place, or the form would not scroll to it.
            withFrameNanos {}
            field = TextFieldValue(row.name, TextRange(row.name.length))
            focusRequester.requestFocus()
            onFocusMoved()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val treasurerLabel = stringResource(R.string.create_group_treasurer, row.name)
        RadioButton(
            selected = isTreasurer,
            onClick = onTreasurer,
            modifier = Modifier.semantics { contentDescription = treasurerLabel }
        )
        OutlinedTextField(
            value = field.copy(text = row.name),
            onValueChange = {
                field = it
                if (it.text != row.name) onNameChange(it.text)
            },
            label = { Text(stringResource(R.string.create_group_member_name, index + 1)) },
            singleLine = true,
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            modifier = Modifier.weight(1f).focusRequester(focusRequester)
        )
        if (index > 0) {
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.create_group_remove_member, row.name)
                )
            }
        }
    }
}

/** Who will not take part once this is saved, each with a way back. */
@Composable
private fun AwaySection(away: List<MemberBalance>, onBringBack: (String) -> Unit) {
    if (away.isEmpty()) return
    val resources = LocalResources.current
    Column {
        Text(stringResource(R.string.group_edit_away), style = MaterialTheme.typography.labelLarge)
        away.forEach { person ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    awayText(resources, person),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = { onBringBack(person.member.id) }) {
                    Text(stringResource(R.string.group_edit_bring_back))
                }
            }
        }
        Text(stringResource(R.string.group_edit_away_hint), style = MaterialTheme.typography.bodySmall)
    }
}

/** "Chi · sẽ nghỉ khi lưu, đang dư 200.000đ" */
internal fun awayText(resources: Resources, person: MemberBalance): String {
    val status = when {
        !person.member.isActive -> R.string.group_edit_left
        person.isDeletedOnceAway -> R.string.group_edit_deletes
        else -> R.string.group_edit_leaves
    }
    val balance = if (person.balance == 0L) null else balanceText(resources, person.balance)
    return person.member.name + " · " + listOfNotNull(resources.getString(status), balance).joinToString()
}

/** "đang dư 200.000đ" */
internal fun balanceText(resources: Resources, balance: Long): String {
    val label = if (balance < 0) R.string.group_balance_owes else R.string.group_balance_credit
    return resources.getString(label) + " " + VndFormatter.format(abs(balance))
}

@Preview(showBackground = true)
@Composable
private fun EditGroupPreview() {
    val chi = Member("m3", "g", "Chi", MemberRole.MEMBER, isMe = false, position = 3)
    FundMateTheme(dynamicColor = false) {
        GroupFormScreen(
            uiState = GroupFormUiState(
                name = "CLB cầu lông",
                rows = listOf("Tôi", "An", "an").map { MemberRow(it) },
                treasurerFellToMe = true,
                saved = listOf(MemberBalance(chi, 80_000, hasEntries = true)),
                isEditing = true
            ),
            onBack = {},
            onNameChange = {},
            onMemberNameChange = { _, _ -> },
            onAddMember = {},
            onRemoveMember = {},
            onTreasurerChange = {},
            onSave = {}
        )
    }
}
