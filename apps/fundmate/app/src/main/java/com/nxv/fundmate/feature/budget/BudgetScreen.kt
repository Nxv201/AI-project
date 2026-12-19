package com.nxv.fundmate.feature.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.feature.ledger.categoryLabel

@Composable
fun BudgetRoute(onBack: () -> Unit, viewModel: BudgetViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BudgetScreen(
        uiState = uiState,
        onBack = onBack,
        onEdit = viewModel::onEdit,
        onAmountChange = viewModel::onAmountChange,
        onSave = viewModel::onSave,
        onRemove = viewModel::onRemove,
        onDismiss = viewModel::onDismiss
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    uiState: BudgetUiState,
    onBack: () -> Unit,
    onEdit: (BudgetRowState) -> Unit,
    onAmountChange: (String) -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                colors = fundMateTopBarColors(),
                title = { Text(stringResource(R.string.budget_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.add_back))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                Text(
                    stringResource(R.string.budget_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
            items(uiState.rows, key = { it.category.id }) { row ->
                val label = categoryLabel(row.category)
                ListItem(
                    headlineContent = { Text(label) },
                    leadingContent = { CategoryAvatar(row.category) },
                    trailingContent = {
                        Text(
                            row.amount?.let(VndFormatter::format) ?: stringResource(R.string.budget_none),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    modifier = Modifier
                        .animateItem()
                        .clickable(onClickLabel = stringResource(R.string.budget_set)) { onEdit(row) }
                        .testTag(BudgetTestTags.row(row.category.id))
                )
                HorizontalDivider()
            }
        }
    }

    val editing = uiState.editing
    if (editing != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.budget_dialog_title, categoryLabel(editing.category))) },
            text = {
                AmountField(
                    digits = uiState.amountText,
                    onDigitsChange = onAmountChange,
                    label = stringResource(R.string.budget_amount),
                    errorText = if (uiState.showAmountError) stringResource(R.string.add_amount_error) else null,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.add_save)) } },
            dismissButton = {
                if (editing.amount != null) {
                    TextButton(onClick = onRemove) { Text(stringResource(R.string.budget_remove)) }
                } else {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_cancel)) }
                }
            }
        )
    }
}

object BudgetTestTags {
    fun row(categoryId: String) = "budget_row_$categoryId"
}

@Preview(showBackground = true)
@Composable
private fun BudgetScreenPreview() {
    val rows = Category.defaults.take(3).mapIndexed { i, c -> BudgetRowState(c, if (i == 0) 3_000_000 else null) }
    FundMateTheme(dynamicColor = false) {
        BudgetScreen(BudgetUiState(rows), {}, {}, {}, {}, {}, {})
    }
}
