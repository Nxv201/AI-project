package com.nxv.fundmate.feature.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.designsystem.rememberHapticConfirm
import com.nxv.fundmate.core.model.DebtDirection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDebtRoute(onBack: () -> Unit, viewModel: AddDebtViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = rememberHapticConfirm()
    LaunchedEffect(state.saved) {
        if (state.saved) {
            haptic()
            onBack()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = fundMateTopBarColors(),
                title = { Text(stringResource(R.string.debts_add)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.add_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val directions = listOf(
                DebtDirection.LENT to R.string.debts_lent,
                DebtDirection.BORROWED to R.string.debts_borrowed
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                directions.forEachIndexed { index, (direction, label) ->
                    SegmentedButton(
                        selected = state.direction == direction,
                        onClick = { viewModel.onDirectionChange(direction) },
                        shape = SegmentedButtonDefaults.itemShape(index, directions.size)
                    ) { Text(stringResource(label)) }
                }
            }
            OutlinedTextField(
                value = state.person,
                onValueChange = viewModel::onPersonChange,
                label = { Text(stringResource(R.string.debts_person)) },
                isError = state.personError,
                supportingText = if (state.personError) {
                    { Text(stringResource(R.string.debts_person_error)) }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AmountField(
                digits = state.amountText,
                onDigitsChange = viewModel::onAmountChange,
                label = stringResource(R.string.add_amount),
                errorText = if (state.amountError) stringResource(R.string.add_amount_error) else null,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNoteChange,
                label = { Text(stringResource(R.string.add_note)) },
                modifier = Modifier.fillMaxWidth()
            )
            DateButton(date = state.date, maxDate = state.maxDate, onDateChange = viewModel::onDateChange)
            Button(onClick = viewModel::onSave, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_save))
            }
        }
    }
}
