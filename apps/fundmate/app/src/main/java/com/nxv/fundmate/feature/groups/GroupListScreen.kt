package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.EmptyState
import com.nxv.fundmate.core.designsystem.FabCorner
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.InitialAvatar
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.TopLevelTitle
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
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
        topBar = {
            TopAppBar(title = { TopLevelTitle(stringResource(R.string.groups_title)) }, colors = fundMateTopBarColors())
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateClick, shape = RoundedCornerShape(FabCorner)) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.groups_create))
            }
        }
    ) { padding ->
        when (uiState) {
            GroupListUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }

            is GroupListUiState.Success -> if (uiState.groups.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.Groups,
                    title = stringResource(R.string.groups_empty_title),
                    message = stringResource(R.string.groups_empty_message),
                    modifier = Modifier.padding(padding).testTag(GroupTestTags.EMPTY)
                )
            } else {
                LazyColumn(
                    Modifier.padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.groups, key = { it.group.id }) { summary ->
                        GroupCard(summary, onGroupClick, Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCard(summary: GroupSummary, onGroupClick: (String) -> Unit, modifier: Modifier = Modifier) {
    GroupedCard(modifier.clickable { onGroupClick(summary.group.id) }) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InitialAvatar(summary.group.name, size = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(summary.group.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.groups_fund),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MoneyText(summary.fund, style = MaterialTheme.typography.titleMedium)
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
