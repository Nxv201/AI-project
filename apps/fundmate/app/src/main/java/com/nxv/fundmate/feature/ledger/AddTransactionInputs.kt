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

/** Chi / Thu as one pill: the chosen side is filled with [accent] (red for expense, green for income). */
@Composable
internal fun TypeSwitch(selected: TransactionType, accent: Color, onTypeChange: (TransactionType) -> Unit) {
    val types = listOf(
        TransactionType.EXPENSE to ("\u2193 " to R.string.add_type_expense),
        TransactionType.INCOME to ("\u2191 " to R.string.add_type_income)
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp)
            .selectableGroup()
    ) {
        types.forEach { (type, label) ->
            val isSelected = selected == type
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(TypeSwitchHeight)
                    .clip(CircleShape)
                    .background(if (isSelected) accent else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onTypeChange(type) }),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label.first + stringResource(label.second),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** "Số tiền" over the big amount typed on the keypad below, e.g. "50.000 đ" in the type's colour. */
@Composable
internal fun AmountDisplay(uiState: AddTransactionUiState, accent: Color) {
    val digits = uiState.amountText.ifEmpty { "0" }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.add_amount_label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = buildAnnotatedString {
                append(VndFormatter.groupThousands(digits))
                withStyle(SpanStyle(fontSize = UNIT_SIZE_EM.em, color = accent.copy(alpha = UNIT_ALPHA))) {
                    append(" đ")
                }
            },
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = AmountSize,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TABULAR_NUMBERS
            ),
            color = accent,
            maxLines = 1,
            modifier = Modifier.testTag(AddTransactionTestTags.AMOUNT)
        )
        if (uiState.showAmountError) {
            Text(
                stringResource(R.string.add_amount_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/** The type's categories, four to a row ("Thêm danh mục" is a chip below, so the grid stays two rows). */
@Composable
internal fun CategoryGrid(uiState: AddTransactionUiState, accent: Color, onCategoryChange: (Category) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
        uiState.categories.chunked(GRID_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { category ->
                    CategoryCell(
                        selected = uiState.category == category,
                        accent = accent,
                        onClick = { onCategoryChange(category) },
                        icon = { CategoryAvatar(category) },
                        label = categoryLabel(category)
                    )
                }
                repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One tile of the category grid: avatar over name on white; the chosen one gets an [accent] outline. */
@Composable
private fun RowScope.CategoryCell(
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: String
) {
    val shape = RoundedCornerShape(CellCorner)
    val border = if (selected) accent else Color.Transparent
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = CellMinHeight)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(SelectedBorder, border, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(CellIconBox), contentAlignment = Alignment.Center) { icon() }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Date, wallet, note and "Thêm danh mục" as white pills under the categories. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailChips(
    uiState: AddTransactionUiState,
    onDateChange: (LocalDate) -> Unit,
    onWalletChange: (String) -> Unit,
    onNoteClick: () -> Unit,
    onAddCategory: () -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DateButton(date = uiState.date, maxDate = uiState.maxDate, onDateChange = onDateChange, asChip = true)
        WalletChip(uiState, onWalletChange)
        val note = uiState.note.trim()
        PillChip(
            text = note.ifEmpty { stringResource(R.string.add_note_chip) },
            onClick = onNoteClick,
            muted = note.isEmpty(),
            modifier = Modifier.widthIn(max = NoteChipMaxWidth)
        )
        PillChip(text = "+ " + stringResource(R.string.category_add), onClick = onAddCategory, muted = true)
    }
}

/** "Ví: Tiền mặt"; tapping opens the list of wallets. Hidden until the wallets have loaded. */
@Composable
private fun WalletChip(uiState: AddTransactionUiState, onWalletChange: (String) -> Unit) {
    if (uiState.wallets.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val current = uiState.wallets.firstOrNull { it.id == uiState.walletId }
    Box {
        PillChip(
            text = stringResource(R.string.add_wallet_chip, current?.name.orEmpty()),
            onClick = { open = true }
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            uiState.wallets.forEach { wallet ->
                DropdownMenuItem(
                    text = { Text(wallet.name) },
                    onClick = {
                        onWalletChange(wallet.id)
                        open = false
                    },
                    modifier = Modifier.testTag(LedgerTestTags.wallet(wallet.id))
                )
            }
        }
    }
}

@Composable
private fun PillChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, muted: Boolean = false) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.heightIn(min = ChipHeight)
    ) {
        Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Bottom of the add screen: the keypad and "Lưu", kept above the system navigation bar. */
@Composable
internal fun KeypadAndSave(digits: String, onDigitsChange: (String) -> Unit, canSave: Boolean, onSave: () -> Unit) {
    Column(
        Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(KeyGap)
    ) {
        AmountKeypad(digits, onDigitsChange)
        Button(
            onClick = onSave,
            enabled = canSave,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().height(KeyHeight)
        ) {
            Text(stringResource(R.string.add_save), style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** Calculator-style keys for the amount: 1–9, "000", 0 and delete (hold delete to clear). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AmountKeypad(digits: String, onDigitsChange: (String) -> Unit) {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "000", "0", DELETE_KEY)
    val deleteLabel = stringResource(R.string.keypad_delete)
    Column(verticalArrangement = Arrangement.spacedBy(KeyGap)) {
        keys.chunked(KEYPAD_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                row.forEach { key ->
                    val isDelete = key == DELETE_KEY
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(KeyHeight)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surface)
                            .combinedClickable(
                                onClickLabel = if (isDelete) deleteLabel else null,
                                onLongClick = if (isDelete) ({ onDigitsChange("") }) else null,
                                onClick = {
                                    onDigitsChange(
                                        if (isDelete) digits.dropLast(1) else FormLimits.amountDigits(digits + key)
                                    )
                                }
                            )
                            .testTag(AddTransactionTestTags.key(key)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDelete) {
                            Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = deleteLabel)
                        } else {
                            Text(
                                key,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Edits the note in a dialog, so the keypad stays the only way to type the amount. */
@Composable
internal fun NoteDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_note)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(FormLimits.MAX_NOTE_LENGTH) },
                label = { Text(stringResource(R.string.add_note)) },
                modifier = Modifier.testTag(AddTransactionTestTags.NOTE)
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(stringResource(R.string.add_done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

object AddTransactionTestTags {
    const val AMOUNT = "add_amount"
    const val NOTE = "add_note"

    fun key(key: String) = "key_$key"
}

private const val DELETE_KEY = "del"
private const val GRID_COLUMNS = 4
private const val KEYPAD_COLUMNS = 3
private const val UNIT_SIZE_EM = 0.55f
private const val UNIT_ALPHA = 0.7f
private val AmountSize = 40.sp
private val TypeSwitchHeight = 40.dp
private val KeyHeight = 52.dp
private val KeyGap = 8.dp
private val ChipHeight = 36.dp
private val NoteChipMaxWidth = 200.dp
private val CellMinHeight = 84.dp
private val CellCorner = 18.dp
private val CellIconBox = 40.dp
private val SelectedBorder = 2.dp
