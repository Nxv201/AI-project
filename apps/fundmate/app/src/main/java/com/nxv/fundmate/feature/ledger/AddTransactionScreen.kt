package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.nxv.fundmate.core.designsystem.DateButton
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate

@Composable
fun AddTransactionRoute(onBack: () -> Unit, onSaved: () -> Unit, viewModel: AddTransactionViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) onSaved()
    }
    AddTransactionScreen(
        uiState = uiState,
        onBack = onBack,
        onTypeChange = viewModel::onTypeChange,
        onAmountChange = viewModel::onAmountChange,
        onCategoryChange = viewModel::onCategoryChange,
        onAddCategory = viewModel::onAddCategory,
        onNoteChange = viewModel::onNoteChange,
        onDateChange = viewModel::onDateChange,
        onSave = viewModel::onSave,
        onWalletChange = viewModel::onWalletChange
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    uiState: AddTransactionUiState,
    onBack: () -> Unit,
    onTypeChange: (TransactionType) -> Unit,
    onAmountChange: (String) -> Unit,
    onCategoryChange: (Category) -> Unit,
    onNoteChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onAddCategory: (String) -> Unit = {},
    onWalletChange: (String) -> Unit = {}
) {
    var showAddCategory by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (uiState.isEditing) R.string.edit_title else R.string.add_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.add_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val types = listOf(
                TransactionType.EXPENSE to R.string.ledger_expense,
                TransactionType.INCOME to R.string.ledger_income
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                types.forEachIndexed { index, (type, label) ->
                    SegmentedButton(
                        selected = uiState.type == type,
                        onClick = { onTypeChange(type) },
                        shape = SegmentedButtonDefaults.itemShape(index, types.size)
                    ) { Text(stringResource(label)) }
                }
            }

            AmountField(
                digits = uiState.amountText,
                onDigitsChange = onAmountChange,
                label = stringResource(R.string.add_amount),
                errorText = if (uiState.showAmountError) stringResource(R.string.add_amount_error) else null,
                modifier = Modifier.fillMaxWidth()
            )

            WalletPicker(uiState, onWalletChange)

            CategoryPicker(uiState, onCategoryChange, onAddClick = { showAddCategory = true })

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

    if (showAddCategory) {
        val taken = uiState.categories.map { categoryLabel(it).lowercase() }.toSet()
        AddCategoryDialog(
            taken = taken,
            onDismiss = { showAddCategory = false },
            onConfirm = { name ->
                onAddCategory(name)
                showAddCategory = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletPicker(uiState: AddTransactionUiState, onWalletChange: (String) -> Unit) {
    if (uiState.wallets.isEmpty()) return
    Text(stringResource(R.string.add_wallet), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        uiState.wallets.forEach { wallet ->
            FilterChip(
                selected = uiState.walletId == wallet.id,
                onClick = { onWalletChange(wallet.id) },
                label = { Text(wallet.name) },
                modifier = Modifier.testTag(LedgerTestTags.wallet(wallet.id))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryPicker(
    uiState: AddTransactionUiState,
    onCategoryChange: (Category) -> Unit,
    onAddClick: () -> Unit
) {
    Text(stringResource(R.string.add_category), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        uiState.categories.forEach { category ->
            FilterChip(
                selected = uiState.category == category,
                onClick = { onCategoryChange(category) },
                label = { Text(categoryLabel(category)) },
                leadingIcon = { CategoryAvatar(category, size = ChipAvatarSize) }
            )
        }
        AssistChip(
            onClick = onAddClick,
            label = { Text(stringResource(R.string.category_add)) },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) }
        )
    }
}

private val ChipAvatarSize = 24.dp

/** Asks for a new category name; [taken] holds the lower-case labels already in use. */
@Composable
private fun AddCategoryDialog(taken: Set<String>, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val trimmed = name.trim()
    val duplicate = trimmed.lowercase() in taken
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_add_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(Category.MAX_NAME_LENGTH) },
                label = { Text(stringResource(R.string.category_name)) },
                singleLine = true,
                isError = duplicate,
                supportingText = if (duplicate) {
                    { Text(stringResource(R.string.category_duplicate)) }
                } else {
                    null
                },
                modifier = Modifier.testTag(LedgerTestTags.CATEGORY_NAME)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(trimmed) }, enabled = trimmed.isNotEmpty() && !duplicate) {
                Text(stringResource(R.string.add_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

@Preview(showBackground = true)
@Composable
private fun AddTransactionScreenPreview() {
    val today = LocalDate.of(2026, 12, 17)
    FundMateTheme(dynamicColor = false) {
        AddTransactionScreen(
            uiState = AddTransactionUiState(amountText = "50000", note = "Phở", date = today, maxDate = today),
            onBack = {},
            onTypeChange = {},
            onAmountChange = {},
            onCategoryChange = {},
            onNoteChange = {},
            onDateChange = {},
            onSave = {}
        )
    }
}
