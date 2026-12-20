package com.nxv.fundmate.feature.ledger

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.vector
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.CategoryIconGroup
import com.nxv.fundmate.core.model.TransactionType

private const val ICON_COLUMNS = 6
private val PickerMaxHeight = 300.dp
private val IconCellSize = 22.dp
private val CellSize = 36.dp
private val CellGap = 6.dp

/**
 * Name and icon of a category the user adds ([editing] null) or changes. [taken] holds the lower-case labels already
 * in use by the type's categories; the category's own name is allowed when editing. Editing also offers [onDelete].
 */
@Composable
internal fun CategoryEditorDialog(
    taken: Set<String>,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: (name: String, icon: CategoryIcon?) -> Unit,
    editing: Category? = null,
    onDelete: () -> Unit = {}
) {
    var name by rememberSaveable { mutableStateOf(editing?.customName.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(editing?.icon ?: CategoryIcon.LABEL) }
    val trimmed = name.trim()
    val duplicate = isTakenName(trimmed, taken, editing)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (editing == null) R.string.category_add_title else R.string.category_edit_title))
        },
        text = {
            CategoryEditorFields(
                name = name,
                onNameChange = { name = it.take(Category.MAX_NAME_LENGTH) },
                icon = icon,
                onIconChange = { icon = it },
                duplicate = duplicate,
                accent = accent
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmed, icon.storedOrNull()) },
                enabled = trimmed.isNotEmpty() && !duplicate
            ) {
                Text(stringResource(R.string.add_save))
            }
        },
        dismissButton = {
            Row {
                if (editing != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.testTag(LedgerTestTags.CATEGORY_DELETE)) {
                        Text(stringResource(R.string.ledger_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.add_cancel)) }
            }
        }
    )
}

/** True when [name] (trimmed) is already used by another category; [editing]'s own name stays allowed. */
internal fun isTakenName(name: String, taken: Set<String>, editing: Category?): Boolean {
    val key = name.lowercase()
    return key in taken && key != editing?.customName?.lowercase()
}

/** What is saved for the picked icon: nothing for the default label icon. */
internal fun CategoryIcon.storedOrNull(): CategoryIcon? = takeUnless { it == CategoryIcon.LABEL }

/** The name field (with the picked icon in front) and the icon picker of [CategoryEditorDialog]. */
@Composable
internal fun CategoryEditorFields(
    name: String,
    onNameChange: (String) -> Unit,
    icon: CategoryIcon,
    onIconChange: (CategoryIcon) -> Unit,
    duplicate: Boolean,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.category_name)) },
            leadingIcon = { Icon(icon.vector, contentDescription = null, tint = accent) },
            singleLine = true,
            isError = duplicate,
            supportingText = if (duplicate) {
                { Text(stringResource(R.string.category_duplicate)) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth().testTag(LedgerTestTags.CATEGORY_NAME)
        )
        Text(stringResource(R.string.category_icon), style = MaterialTheme.typography.labelLarge)
        CategoryIconPicker(selected = icon, accent = accent, onSelect = onIconChange)
    }
}

/**
 * The add dialog (while [adding]) and the edit dialog (for [editingId], a category the user added) of the type's
 * [categories]. Delete from the edit dialog hands over to [onRequestDelete].
 */
@Composable
internal fun CategoryDialogs(
    categories: List<Category>,
    accent: Color,
    adding: Boolean,
    editingId: String?,
    onClose: () -> Unit,
    onAdd: (String, CategoryIcon?) -> Unit,
    onUpdate: (Category, String, CategoryIcon?) -> Unit,
    onRequestDelete: (Category) -> Unit
) {
    val taken = categories.map { categoryLabel(it).lowercase() }.toSet()
    if (adding) {
        CategoryEditorDialog(
            taken = taken,
            accent = accent,
            onDismiss = onClose,
            onConfirm = { name, icon ->
                onAdd(name, icon)
                onClose()
            }
        )
    }
    categories.firstOrNull { it.id == editingId && it.customName != null }?.let { category ->
        CategoryEditorDialog(
            taken = taken,
            accent = accent,
            editing = category,
            onDismiss = onClose,
            onConfirm = { name, icon ->
                onUpdate(category, name, icon)
                onClose()
            },
            onDelete = {
                onClose()
                onRequestDelete(category)
            }
        )
    }
}

/** Every [CategoryIcon], grouped by theme, six to a row; scrolls inside the dialog. */
@Composable
private fun CategoryIconPicker(selected: CategoryIcon, accent: Color, onSelect: (CategoryIcon) -> Unit) {
    Column(
        modifier = Modifier
            .heightIn(max = PickerMaxHeight)
            .verticalScroll(rememberScrollState())
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(CellGap)
    ) {
        CategoryIconGroup.entries.forEach { group ->
            val icons = CategoryIcon.entries.filter { it.group == group }
            val groupLabel = stringResource(group.labelRes)
            Text(
                groupLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            icons.chunked(ICON_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                    row.forEach { icon ->
                        val number = icons.indexOf(icon) + 1
                        val description = stringResource(R.string.category_icon_option, groupLabel, number)
                        IconCell(icon, description, icon == selected, accent) { onSelect(icon) }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconCell(icon: CategoryIcon, description: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(CellSize)
            .clip(CircleShape)
            .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(LedgerTestTags.categoryIcon(icon)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon.vector,
            contentDescription = null,
            tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconCellSize)
        )
    }
}

@get:StringRes
private val CategoryIconGroup.labelRes: Int
    get() = when (this) {
        CategoryIconGroup.FOOD -> R.string.category_icons_food
        CategoryIconGroup.TRANSPORT -> R.string.category_icons_transport
        CategoryIconGroup.HOME -> R.string.category_icons_home
        CategoryIconGroup.HEALTH -> R.string.category_icons_health
        CategoryIconGroup.SHOPPING -> R.string.category_icons_shopping
        CategoryIconGroup.FUN -> R.string.category_icons_fun
        CategoryIconGroup.FAMILY -> R.string.category_icons_family
        CategoryIconGroup.WORK -> R.string.category_icons_work
        CategoryIconGroup.MONEY -> R.string.category_icons_money
    }

@Preview(showBackground = true)
@Composable
private fun CategoryEditorDialogPreview() = FundMateTheme(darkTheme = false, dynamicColor = false) {
    CategoryEditorDialog(
        taken = emptySet(),
        accent = FundMateTheme.colors.expense,
        onDismiss = {},
        onConfirm = { _, _ -> },
        editing = Category("custom-1", TransactionType.EXPENSE, "Cầu lông", CategoryIcon.BADMINTON)
    )
}
