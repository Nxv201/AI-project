package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupSummary

@Composable
fun GroupListRoute(
    onGroupClick: (String) -> Unit,
    onCreateClick: () -> Unit,
    viewModel: GroupListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    GroupListScreen(uiState, onGroupClick, onCreateClick)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupListScreen(
    uiState: GroupListUiState,
    onGroupClick: (String) -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.groups_title)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateClick) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.groups_create))
            }
        }
    ) { padding ->
        when (uiState) {
            GroupListUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }

            is GroupListUiState.Success -> if (uiState.groups.isEmpty()) {
                Text(
                    text = stringResource(R.string.groups_empty),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(padding).fillMaxWidth().padding(32.dp).testTag(GroupTestTags.EMPTY)
                )
            } else {
                LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(uiState.groups, key = { it.group.id }) { summary ->
                        ListItem(
                            headlineContent = { Text(summary.group.name) },
                            supportingContent = { Text(stringResource(R.string.groups_fund)) },
                            trailingContent = { MoneyText(summary.fund) },
                            modifier = Modifier.clickable { onGroupClick(summary.group.id) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

object GroupTestTags {
    const val EMPTY = "groups_empty"
    const val FUND = "group_fund"
}

@Preview(showBackground = true)
@Composable
private fun GroupListPreview() {
    FundMateTheme(dynamicColor = false) {
        GroupListScreen(
            uiState = GroupListUiState.Success(listOf(GroupSummary(Group("1", "CLB cầu lông", 0), 500_000))),
            onGroupClick = {},
            onCreateClick = {}
        )
    }
}
