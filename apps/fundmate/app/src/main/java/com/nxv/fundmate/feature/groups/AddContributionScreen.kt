package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.DateButton
import com.nxv.fundmate.core.designsystem.rememberHapticConfirm
import com.nxv.fundmate.core.model.Member
import java.time.LocalDate

@Composable
fun AddContributionRoute(onBack: () -> Unit, viewModel: AddContributionViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = rememberHapticConfirm()
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            haptic()
            onBack()
        }
    }
    AddContributionScreen(
        uiState = uiState,
        onBack = onBack,
        onMemberChange = viewModel::onMemberChange,
        onAmountChange = viewModel::onAmountChange,
        onDateChange = viewModel::onDateChange,
        onNoteChange = viewModel::onNoteChange,
        onSave = viewModel::onSave
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddContributionScreen(
    uiState: AddContributionUiState,
    onBack: () -> Unit,
    onMemberChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormScaffold(title = stringResource(R.string.contribution_title), onBack = onBack, modifier = modifier) {
        Text(stringResource(R.string.contribution_member), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            uiState.members.forEach { member ->
                FilterChip(
                    selected = uiState.selectedMember?.id == member.id,
                    onClick = { onMemberChange(member.id) },
                    label = { Text(memberChipLabel(member)) }
                )
            }
        }
        if (uiState.writesPersonalEntry) {
            Text(stringResource(R.string.contribution_personal_hint), style = MaterialTheme.typography.bodySmall)
        }
        AmountField(
            digits = uiState.amountText,
            onDigitsChange = onAmountChange,
            label = stringResource(R.string.add_amount),
            errorText = if (uiState.showAmountError) stringResource(R.string.add_amount_error) else null,
            modifier = Modifier.fillMaxWidth()
        )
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

@Composable
internal fun memberChipLabel(member: Member): String =
    if (member.isMe && member.name != CreateGroupViewModel.DEFAULT_ME_NAME) {
        stringResource(R.string.group_me_suffix, member.name)
    } else {
        member.name
    }
