package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountExpression
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.DateButton
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.RoundIconButton
import com.nxv.fundmate.core.designsystem.TABULAR_NUMBERS
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.rememberHapticConfirm
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate

@Composable
fun AddTransactionRoute(onBack: () -> Unit, onSaved: () -> Unit, viewModel: AddTransactionViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = rememberHapticConfirm()
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            haptic()
            onSaved()
        }
    }
    AddTransactionScreen(
        uiState = uiState,
        onBack = onBack,
        onTypeChange = viewModel::onTypeChange,
        onAmountChange = viewModel::onAmountChange,
        onCategoryChange = viewModel::onCategoryChange,
        onAddCategory = viewModel::onAddCategory,
        onDeleteCategory = viewModel::onDeleteCategory,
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
    onWalletChange: (String) -> Unit = {},
    onDeleteCategory: (Category) -> Unit = {}
) {
    var showAddCategory by rememberSaveable { mutableStateOf(false) }
    var deletingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var showNote by rememberSaveable { mutableStateOf(false) }
    // The sum typed on the keypad; null until the first key, so an entry being edited shows its saved amount.
    var expression by rememberSaveable { mutableStateOf<String?>(null) }
    val shownExpression = expression ?: uiState.amountText
    val onExpressionChange: (String) -> Unit = {
        expression = it
        onAmountChange(AmountExpression.resultDigits(it))
    }
    val accent = if (uiState.type == TransactionType.EXPENSE) {
        FundMateTheme.colors.expense
    } else {
        FundMateTheme.colors.income
    }
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AddTransactionTopBar(uiState.isEditing, onBack) },
        bottomBar = { KeypadAndSave(shownExpression, onExpressionChange, uiState.canSave, onSave) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TypeSwitch(uiState.type, accent, onTypeChange)
            AmountDisplay(shownExpression, uiState.showAmountError, accent)
            CategoryGrid(uiState, accent, onCategoryChange, onDeleteCategory = { deletingCategoryId = it.id })
            DetailChips(
                uiState = uiState,
                onDateChange = onDateChange,
                onWalletChange = onWalletChange,
                onNoteClick = { showNote = true },
                onAddCategory = { showAddCategory = true }
            )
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
    uiState.categories.firstOrNull { it.id == deletingCategoryId }?.let { category ->
        DeleteCategoryDialog(
            name = categoryLabel(category),
            movesTo = categoryLabel(Category.otherFor(category.type)),
            onDismiss = { deletingCategoryId = null },
            onConfirm = {
                onDeleteCategory(category)
                deletingCategoryId = null
            }
        )
    }
    if (showNote) {
        NoteDialog(uiState.note, onDismiss = { showNote = false }, onConfirm = {
            onNoteChange(it)
            showNote = false
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTransactionTopBar(isEditing: Boolean, onBack: () -> Unit) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                stringResource(if (isEditing) R.string.edit_title else R.string.add_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        navigationIcon = {
            RoundIconButton(onClick = onBack) {
                Icon(Icons.Filled.Close, stringResource(R.string.add_close))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}

/** Confirms deleting a user-added category and says where its entries go. */
@Composable
private fun DeleteCategoryDialog(name: String, movesTo: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_delete_title)) },
        text = { Text(stringResource(R.string.category_delete_message, name, movesTo)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.ledger_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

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

private val SampleDate: LocalDate = LocalDate.of(2026, 12, 17)

@Composable
private fun AddTransactionScreenSamples(darkTheme: Boolean) {
    val today = SampleDate
    FundMateTheme(darkTheme = darkTheme, dynamicColor = false) {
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

@Preview(showBackground = true)
@Composable
private fun AddTransactionScreenLightPreview() = AddTransactionScreenSamples(darkTheme = false)

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun AddTransactionScreenDarkPreview() = AddTransactionScreenSamples(darkTheme = true)
