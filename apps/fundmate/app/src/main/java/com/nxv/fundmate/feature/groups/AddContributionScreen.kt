package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.DateButton
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.rememberHapticConfirm
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.PersonalEntry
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
        onMemberToggle = viewModel::onMemberToggle,
        onAmountChange = viewModel::onAmountChange,
        onDateChange = viewModel::onDateChange,
        onNoteChange = viewModel::onNoteChange,
        onSave = viewModel::onSave,
        onToggleAll = viewModel::onToggleAll,
        onSkipPaid = viewModel::onSkipPaid,
        onPersonalChange = viewModel::onPersonalChange
    )
}

@Composable
fun AddContributionScreen(
    uiState: AddContributionUiState,
    onBack: () -> Unit,
    onMemberToggle: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleAll: () -> Unit = {},
    onSkipPaid: () -> Unit = {},
    onPersonalChange: (PersonalEntry) -> Unit = {}
) {
    val payers = uiState.selectedMembers.size
    val title = stringResource(if (uiState.isEditing) R.string.edit_title else R.string.contribution_title)
    FormScaffold(title = title, onBack = onBack, modifier = modifier) {
        if (uiState.isEditing) {
            Text(stringResource(R.string.contribution_member), style = MaterialTheme.typography.labelLarge)
        } else {
            PickerHeader(stringResource(R.string.contribution_member), uiState.allSelected, onToggleAll)
        }
        MemberChips(uiState.members, uiState.selectedIds, onMemberToggle)
        PaidNotice(uiState, onSkipPaid)
        if (uiState.asksForWallet) {
            val question = stringResource(R.string.contribution_wallet)
            PersonalWalletPicker(question, uiState.wallets, uiState.personal, onPersonalChange)
        }
        if (uiState.removesPersonalEntry) {
            Text(
                stringResource(R.string.contribution_personal_removed),
                style = MaterialTheme.typography.bodySmall,
                color = FundMateTheme.colors.warningText
            )
        }
        AmountField(
            digits = uiState.amountText,
            onDigitsChange = onAmountChange,
            label = stringResource(if (payers > 1) R.string.contribution_amount_each else R.string.add_amount),
            errorText = if (uiState.showAmountError) stringResource(R.string.add_amount_error) else null,
            modifier = Modifier.fillMaxWidth()
        )
        if (payers > 1 && uiState.amount > 0) {
            Text(
                pluralStringResource(
                    R.plurals.contribution_total,
                    payers,
                    VndFormatter.format(uiState.total),
                    payers
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        }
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

/** Who already paid in that month. A warning with a way out once one of them is picked again; never blocks saving. */
@Composable
private fun PaidNotice(uiState: AddContributionUiState, onSkipPaid: () -> Unit) {
    val text = paidNoticeText(LocalResources.current, uiState) ?: return
    if (uiState.payingAgain.isEmpty()) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = FundMateTheme.colors.warningText
            )
            TextButton(onClick = onSkipPaid) { Text(stringResource(R.string.contribution_skip_paid)) }
        }
    }
}

/** Null when nobody paid in during the month of the date on the form. */
internal fun paidNoticeText(resources: Resources, uiState: AddContributionUiState): String? {
    if (uiState.paidMembers.isEmpty()) return null
    val date = uiState.date
    val month = if (date.year == uiState.maxDate.year) "${date.monthValue}" else "${date.monthValue}/${date.year}"
    val again = uiState.payingAgain
    return if (again.isEmpty()) {
        resources.getString(R.string.contribution_paid_in_month, month, shortNames(resources, uiState.paidMembers))
    } else {
        resources.getString(R.string.contribution_pays_again, shortNames(resources, again), month)
    }
}

/** "An, Bình", but "An, Bình và 18 người khác" once there are too many to read. */
private fun shortNames(resources: Resources, members: List<Member>): String {
    val names = members.map { it.name }
    if (names.size < MANY_NAMES) return names.joinToString()
    val others = names.size - NAMES_SHOWN
    val shown = names.take(NAMES_SHOWN).joinToString()
    return resources.getQuantityString(R.plurals.member_names_and_others, others, shown, others)
}

private const val MANY_NAMES = 5
private const val NAMES_SHOWN = 2
