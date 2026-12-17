package com.nxv.fundmate.feature.savings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.SavingsGoal

@Composable
fun SavingsRoute(viewModel: SavingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SavingsScreen(uiState, viewModel)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavingsScreen(uiState: SavingsUiState, viewModel: SavingsViewModel) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.savings_title)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::onCreateClick) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.savings_add))
            }
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
        } else {
            GoalList(uiState.goals, viewModel::onSelect, Modifier.padding(padding))
        }
    }
    if (uiState.creating) CreateGoalDialog(uiState, viewModel)
    uiState.selected?.let { GoalDialog(it, uiState, viewModel) }
}

@Composable
private fun GoalList(goals: List<SavingsGoal>, onSelect: (SavingsGoal) -> Unit, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
        if (goals.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.savings_empty),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().padding(32.dp)
                )
            }
        }
        items(goals, key = { it.id }) { goal ->
            GoalRow(goal, onSelect)
            HorizontalDivider()
        }
    }
}

@Composable
private fun GoalRow(goal: SavingsGoal, onSelect: (SavingsGoal) -> Unit) {
    ListItem(
        headlineContent = { Text(goal.name) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(progress = { goal.progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    if (goal.isReached) {
                        stringResource(R.string.savings_reached)
                    } else {
                        stringResource(R.string.savings_left, VndFormatter.format(goal.left), goal.percent)
                    },
                    style = MaterialTheme.typography.labelMedium
                )
            }
        },
        trailingContent = {
            Text(
                stringResource(R.string.savings_of, VndFormatter.format(goal.saved), VndFormatter.format(goal.target)),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        modifier = Modifier
            .clickable(onClickLabel = stringResource(R.string.savings_open)) { onSelect(goal) }
            .testTag(SavingsTestTags.goal(goal.id))
    )
}

@Composable
private fun CreateGoalDialog(state: SavingsUiState, viewModel: SavingsViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::onDismiss,
        title = { Text(stringResource(R.string.savings_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.newName,
                    onValueChange = viewModel::onNameChange,
                    label = { Text(stringResource(R.string.savings_name)) },
                    isError = state.nameError,
                    supportingText = if (state.nameError) {
                        { Text(stringResource(R.string.savings_name_error)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AmountField(
                    digits = state.newTargetText,
                    onDigitsChange = viewModel::onTargetChange,
                    label = stringResource(R.string.savings_target),
                    errorText = if (state.targetError) stringResource(R.string.add_amount_error) else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = viewModel::onCreate) { Text(stringResource(R.string.add_save)) } },
        dismissButton = { TextButton(onClick = viewModel::onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

@Composable
private fun GoalDialog(goal: SavingsGoal, state: SavingsUiState, viewModel: SavingsViewModel) {
    if (state.confirmDelete) {
        AlertDialog(
            onDismissRequest = viewModel::onDismiss,
            title = { Text(stringResource(R.string.savings_delete_title)) },
            text = { Text(stringResource(R.string.savings_delete_text)) },
            confirmButton = {
                TextButton(onClick = viewModel::onDeleteConfirm) { Text(stringResource(R.string.group_delete)) }
            },
            dismissButton = { TextButton(onClick = viewModel::onDismiss) { Text(stringResource(R.string.add_cancel)) } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = viewModel::onDismiss,
        title = { Text(goal.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        R.string.savings_of,
                        VndFormatter.format(goal.saved),
                        VndFormatter.format(goal.target)
                    )
                )
                AmountField(
                    digits = state.amountText,
                    onDigitsChange = viewModel::onAmountChange,
                    label = stringResource(R.string.savings_amount),
                    errorText = if (state.showAmountError) stringResource(R.string.savings_amount_error) else null,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = viewModel::onWithdraw) { Text(stringResource(R.string.savings_withdraw)) }
                    TextButton(onClick = viewModel::onDeleteRequest) { Text(stringResource(R.string.savings_delete)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::onDeposit) { Text(stringResource(R.string.savings_deposit)) }
        },
        dismissButton = { TextButton(onClick = viewModel::onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

object SavingsTestTags {
    fun goal(id: String) = "savings_goal_$id"
}
