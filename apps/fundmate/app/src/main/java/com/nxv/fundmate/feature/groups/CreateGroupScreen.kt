package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme

@Composable
fun CreateGroupRoute(
    onBack: () -> Unit,
    onCreated: (String) -> Unit,
    viewModel: CreateGroupViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.savedGroupId) {
        uiState.savedGroupId?.let(onCreated)
    }
    CreateGroupScreen(
        uiState = uiState,
        onBack = onBack,
        onNameChange = viewModel::onNameChange,
        onMemberNameChange = viewModel::onMemberNameChange,
        onAddMember = viewModel::onAddMember,
        onRemoveMember = viewModel::onRemoveMember,
        onTreasurerChange = viewModel::onTreasurerChange,
        onSave = viewModel::onSave
    )
}

@Composable
fun CreateGroupScreen(
    uiState: CreateGroupUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onMemberNameChange: (Int, String) -> Unit,
    onAddMember: () -> Unit,
    onRemoveMember: (Int) -> Unit,
    onTreasurerChange: (Int) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    FormScaffold(title = stringResource(R.string.groups_create), onBack = onBack, modifier = modifier) {
        OutlinedTextField(
            value = uiState.name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.create_group_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(R.string.create_group_members), style = MaterialTheme.typography.labelLarge)
        uiState.memberNames.forEachIndexed { index, memberName ->
            val duplicate = index in uiState.duplicateIndexes
            Row(verticalAlignment = Alignment.CenterVertically) {
                val treasurerLabel = stringResource(R.string.create_group_treasurer, memberName)
                RadioButton(
                    selected = uiState.treasurerIndex == index,
                    onClick = { onTreasurerChange(index) },
                    modifier = Modifier.semantics { contentDescription = treasurerLabel }
                )
                OutlinedTextField(
                    value = memberName,
                    onValueChange = { onMemberNameChange(index, it) },
                    label = { Text(stringResource(R.string.create_group_member_name, index + 1)) },
                    singleLine = true,
                    isError = duplicate,
                    supportingText = if (duplicate) {
                        { Text(stringResource(R.string.create_group_duplicate)) }
                    } else {
                        null
                    },
                    modifier = Modifier.weight(1f)
                )
                if (index > 0) {
                    IconButton(onClick = { onRemoveMember(index) }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.create_group_remove_member, memberName)
                        )
                    }
                }
            }
        }
        TextButton(onClick = onAddMember) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(stringResource(R.string.create_group_add_member))
        }
        Button(onClick = onSave, enabled = uiState.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_save))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateGroupPreview() {
    FundMateTheme(dynamicColor = false) {
        CreateGroupScreen(
            uiState = CreateGroupUiState(name = "CLB cầu lông", memberNames = listOf("Tôi", "An", "an")),
            onBack = {},
            onNameChange = {},
            onMemberNameChange = { _, _ -> },
            onAddMember = {},
            onRemoveMember = {},
            onTreasurerChange = {},
            onSave = {}
        )
    }
}
