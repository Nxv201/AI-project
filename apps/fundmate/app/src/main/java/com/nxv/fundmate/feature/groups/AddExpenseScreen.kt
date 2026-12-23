package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.DateButton
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.rememberHapticConfirm
import java.time.LocalDate

@Composable
fun AddExpenseRoute(onBack: () -> Unit, viewModel: AddExpenseViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = rememberHapticConfirm()
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            haptic()
            onBack()
        }
    }
    AddExpenseScreen(
        uiState = uiState,
        onBack = onBack,
        onTitleChange = viewModel::onTitleChange,
        onAmountChange = viewModel::onAmountChange,
        onPayerChange = viewModel::onPayerChange,
        onParticipantToggle = viewModel::onParticipantToggle,
        onDateChange = viewModel::onDateChange,
        onNoteChange = viewModel::onNoteChange,
        onSave = viewModel::onSave,
        onAddGuest = viewModel::onAddGuest,
        onGuestNameChange = viewModel::onGuestNameChange,
        onRemoveGuest = viewModel::onRemoveGuest,
        onToggleAll = viewModel::onToggleAll
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddExpenseScreen(
    uiState: AddExpenseUiState,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onPayerChange: (String?) -> Unit,
    onParticipantToggle: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onAddGuest: () -> Unit = {},
    onGuestNameChange: (Int, String) -> Unit = { _, _ -> },
    onRemoveGuest: (Int) -> Unit = {},
    onToggleAll: () -> Unit = {}
) {
    val formTitle = stringResource(if (uiState.isEditing) R.string.expense_edit_title else R.string.expense_title)
    FormScaffold(title = formTitle, onBack = onBack, modifier = modifier) {
        OutlinedTextField(
            value = uiState.title,
            onValueChange = onTitleChange,
            label = { Text(stringResource(R.string.expense_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        AmountField(
            digits = uiState.amountText,
            onDigitsChange = onAmountChange,
            label = stringResource(R.string.add_amount),
            errorText = if (uiState.showAmountError) stringResource(R.string.add_amount_error) else null,
            modifier = Modifier.fillMaxWidth()
        )

        Text(stringResource(R.string.expense_payer), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = uiState.payerId == null,
                onClick = { onPayerChange(null) },
                label = { Text(stringResource(R.string.expense_fund)) }
            )
            uiState.members.forEach { member ->
                FilterChip(
                    selected = uiState.payerId == member.id,
                    onClick = { onPayerChange(member.id) },
                    label = { Text(memberChipLabel(member)) }
                )
            }
        }

        ParticipantSection(uiState, onParticipantToggle, onToggleAll)

        GuestSection(uiState, onAddGuest, onGuestNameChange, onRemoveGuest)

        OutlinedTextField(
            value = uiState.note,
            onValueChange = onNoteChange,
            label = { Text(stringResource(R.string.add_note)) },
            modifier = Modifier.fillMaxWidth()
        )
        DateButton(date = uiState.date, maxDate = uiState.maxDate, onDateChange = onDateChange)
        Button(onClick = onSave, enabled = uiState.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_save))
        }
    }
}

/** Every member with a check box; the ones taking part also show what they carry. */
@Composable
private fun ParticipantSection(
    uiState: AddExpenseUiState,
    onParticipantToggle: (String) -> Unit,
    onToggleAll: () -> Unit
) {
    val participantIds = uiState.participants.map { it.id }.toSet()
    val shareById = uiState.preview.associate { it.memberId to it.amount }
    PickerHeader(stringResource(R.string.expense_participants), uiState.allSelected, onToggleAll)
    uiState.members.forEach { member ->
        val checked = member.id in participantIds
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onParticipantToggle(member.id) })
        ) {
            Checkbox(checked = checked, onCheckedChange = null)
            val share = shareById[member.id]
            Text(
                if (share != null) {
                    stringResource(R.string.expense_share, memberChipLabel(member), VndFormatter.format(share))
                } else {
                    memberChipLabel(member)
                }
            )
        }
    }
}

@Composable
private fun GuestSection(
    uiState: AddExpenseUiState,
    onAddGuest: () -> Unit,
    onGuestNameChange: (Int, String) -> Unit,
    onRemoveGuest: (Int) -> Unit
) {
    Text(stringResource(R.string.expense_guests), style = MaterialTheme.typography.labelLarge)
    val guestShares = uiState.guestPreview
    uiState.guestNames.forEachIndexed { index, name ->
        val error = index in uiState.guestErrors
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = name,
                onValueChange = { onGuestNameChange(index, it) },
                label = { Text(stringResource(R.string.expense_guest_name, index + 1)) },
                singleLine = true,
                isError = error,
                supportingText = when {
                    error -> {
                        { Text(stringResource(R.string.expense_guest_error)) }
                    }

                    index < guestShares.size -> {
                        {
                            Text(
                                stringResource(
                                    R.string.expense_guest_share,
                                    VndFormatter.format(guestShares[index].amount)
                                )
                            )
                        }
                    }

                    else -> null
                },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onRemoveGuest(index) }) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.expense_remove_guest, name))
            }
        }
    }
    TextButton(onClick = onAddGuest, enabled = uiState.canAddGuest) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Text(stringResource(R.string.expense_add_guest))
    }
}
