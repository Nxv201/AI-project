package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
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
        onPersonalChange = viewModel::onPersonalChange,
        onIncomeChange = viewModel::onIncomeChange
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
    onPersonalChange: (PersonalEntry) -> Unit = {},
    onIncomeChange: (Boolean) -> Unit = {}
) {
    val title = stringResource(if (uiState.isEditing) R.string.edit_title else R.string.contribution_title)
    FormScaffold(title = title, onBack = onBack, modifier = modifier) {
        if (!uiState.isEditing) KindPicker(uiState.isIncome, onIncomeChange)
        if (uiState.isIncome) {
            Text(
                stringResource(R.string.contribution_income_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val who = if (uiState.isIncome) R.string.member_share_among else R.string.contribution_member
        val question = stringResource(who)
        // What is saved as paid in is one person's.
        if (uiState.isEditing && !uiState.isIncome) {
            Text(question, style = MaterialTheme.typography.labelLarge)
        } else {
            PickerHeader(question, uiState.allSelected, onToggleAll)
        }
        MemberChips(uiState.members, uiState.selectedIds, onMemberToggle)
        PaidNotice(uiState, onSkipPaid)
        if (uiState.asksForWallet) {
            val wallet = stringResource(R.string.contribution_wallet)
            PersonalWalletPicker(wallet, uiState.wallets, uiState.personal, onPersonalChange)
        }
        if (uiState.removesPersonalEntry) {
            Text(
                stringResource(R.string.contribution_personal_removed),
                style = MaterialTheme.typography.bodySmall,
                color = FundMateTheme.colors.warningText
            )
        }
        AmountSection(uiState, onAmountChange)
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

/** Money members pay in, or money that is nobody's. */
@Composable
private fun KindPicker(isIncome: Boolean, onIncomeChange: (Boolean) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false to R.string.contribution_by_members, true to R.string.group_income).forEach { (income, label) ->
            FilterChip(
                selected = isIncome == income,
                onClick = { onIncomeChange(income) },
                label = { Text(stringResource(label)) }
            )
        }
    }
}

/** What each person pays and what that makes together, or how many people an income is shared among. */
@Composable
private fun AmountSection(uiState: AddContributionUiState, onAmountChange: (String) -> Unit) {
    val people = uiState.selectedMembers.size
    val isEach = !uiState.isIncome && people > 1
    AmountField(
        digits = uiState.amountText,
        onDigitsChange = onAmountChange,
        label = stringResource(if (isEach) R.string.contribution_amount_each else R.string.add_amount),
        errorText = if (uiState.showAmountError) stringResource(R.string.add_amount_error) else null,
        modifier = Modifier.fillMaxWidth()
    )
    if (people > 1 && uiState.amount > 0) {
        Text(
            if (uiState.isIncome) {
                pluralStringResource(R.plurals.contribution_income_split, people, people)
            } else {
                val total = VndFormatter.format(uiState.total)
                pluralStringResource(R.plurals.contribution_total, people, total, people)
            },
            style = MaterialTheme.typography.bodyMedium
        )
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
