package com.nxv.fundmate.feature.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.feature.ledger.categoryLabel

private const val GRID_COLUMNS = 4
private const val TAKEN_ALPHA = 0.45f
private val TileAvatar = 48.dp

/** What the create / edit sheet can ask for. */
data class BudgetEditorActions(
    val onSelect: (BudgetChoice) -> Unit = {},
    val onAmountChange: (String) -> Unit = {},
    val onUseSuggestion: () -> Unit = {},
    val onFromNextMonthChange: (Boolean) -> Unit = {},
    val onRolloverChange: (Boolean) -> Unit = {},
    val onSave: () -> Unit = {},
    val onRemove: (String) -> Unit = {},
    val onDismiss: () -> Unit = {}
)

/**
 * "Tạo ngân sách" / "Sửa ngân sách": the category grid ("Tất cả khoản chi" first; ones that already have a limit
 * this month are faded and say "Đã đặt"), the amount on the calculator keypad, a suggestion from the last three
 * periods, and whether the limit starts in the period on screen or the next one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BudgetEditorSheet(editor: BudgetEditorState, span: BudgetSpan, actions: BudgetEditorActions) {
    ModalBottomSheet(
        onDismissRequest = actions.onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        val unit = periodUnit(span.kind)
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .testTag(BudgetTestTags.EDITOR),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                val title = if (editor.editingId == null) R.string.budget_create else R.string.budget_edit_title
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    periodTitle(span),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SectionLabel(stringResource(R.string.budget_category))
            CategoryGrid(editor, actions.onSelect)
            if (editor.showCategoryError) {
                Text(
                    stringResource(R.string.budget_pick_category),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            AmountField(
                digits = editor.amountText,
                onDigitsChange = actions.onAmountChange,
                label = stringResource(R.string.budget_amount, unit),
                errorText = if (editor.showAmountError) stringResource(R.string.add_amount_error) else null,
                modifier = Modifier.fillMaxWidth()
            )
            editor.suggestion?.let { suggestion ->
                AssistChip(
                    onClick = actions.onUseSuggestion,
                    label = { Text(stringResource(R.string.budget_suggestion, unit, VndFormatter.format(suggestion))) }
                )
            }
            if (editor.canPickNextMonth) ApplyFrom(span.kind, editor.fromNextMonth, actions.onFromNextMonthChange)
            RolloverSwitch(unit, editor.rollover, actions.onRolloverChange)
            Text(
                stringResource(R.string.budget_repeat_note, unit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            EditorButtons(editor.editingId, actions)
        }
    }
}

@Composable
private fun RolloverSwitch(unit: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .testTag(BudgetTestTags.ROLLOVER),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.budget_rollover, unit), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.budget_rollover_note, unit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ApplyFrom(kind: BudgetPeriodKind, fromNextMonth: Boolean, onChange: (Boolean) -> Unit) {
    SectionLabel(stringResource(R.string.budget_apply_from))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !fromNextMonth,
            onClick = { onChange(false) },
            label = { Text(thisPeriod(kind)) }
        )
        FilterChip(
            selected = fromNextMonth,
            onClick = { onChange(true) },
            label = { Text(nextPeriod(kind)) }
        )
    }
}

/** "Xoá" (when editing) on the left, "Huỷ" and "Lưu" on the right. */
@Composable
private fun EditorButtons(editingId: String?, actions: BudgetEditorActions) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (editingId != null) {
            TextButton(onClick = { actions.onRemove(editingId) }) {
                Text(stringResource(R.string.budget_action_delete), color = FundMateTheme.colors.expense)
            }
        }
        Spacer(Modifier.weight(1f))
        OutlinedButton(onClick = actions.onDismiss) { Text(stringResource(R.string.add_cancel)) }
        Button(onClick = actions.onSave, modifier = Modifier.testTag(BudgetTestTags.SAVE)) {
            Text(stringResource(R.string.add_save))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CategoryGrid(editor: BudgetEditorState, onSelect: (BudgetChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        editor.choices.chunked(GRID_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { choice ->
                    ChoiceTile(choice, choice.id == editor.selectedId, { onSelect(choice) }, Modifier.weight(1f))
                }
                repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ChoiceTile(choice: BudgetChoice, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = choice.category?.let { categoryLabel(it) } ?: stringResource(R.string.budget_all)
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, enabled = !choice.taken, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(BudgetTestTags.choice(choice.id)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val ring = if (selected) Modifier.border(2.dp, primary, CircleShape).padding(4.dp) else Modifier.padding(4.dp)
        Box(ring.alpha(if (choice.taken) TAKEN_ALPHA else 1f)) {
            if (choice.category != null) {
                CategoryAvatar(choice.category, size = TileAvatar)
            } else {
                Box(
                    Modifier.size(TileAvatar).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else null),
            color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
        if (choice.taken) {
            Text(
                stringResource(R.string.budget_taken),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
