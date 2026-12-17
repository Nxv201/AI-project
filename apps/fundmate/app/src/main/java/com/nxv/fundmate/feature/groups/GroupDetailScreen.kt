package com.nxv.fundmate.feature.groups

import android.content.Intent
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun GroupDetailRoute(
    onBack: () -> Unit,
    onContribute: (String) -> Unit,
    onAddExpense: (String) -> Unit,
    viewModel: GroupDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    GroupDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onContribute = { onContribute(viewModel.groupId) },
        onAddExpense = { onAddExpense(viewModel.groupId) },
        onDelete = viewModel::onDelete,
        onShare = { state ->
            val report = FundReportFormatter.format(resources, state, viewModel.reportDate())
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, state.group.name)
                .putExtra(Intent.EXTRA_TEXT, report)
            context.startActivity(Intent.createChooser(send, resources.getString(R.string.report_share)))
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    uiState: GroupDetailUiState,
    onBack: () -> Unit,
    onContribute: () -> Unit,
    onAddExpense: () -> Unit,
    onDelete: (GroupHistoryItem) -> Unit,
    modifier: Modifier = Modifier,
    onShare: (GroupDetailUiState.Success) -> Unit = {}
) {
    // Only the id is saved; the item is looked up again so a stale object is never deleted.
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text((uiState as? GroupDetailUiState.Success)?.group?.name.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.add_back))
                    }
                },
                actions = {
                    if (uiState is GroupDetailUiState.Success) {
                        IconButton(onClick = { onShare(uiState) }) {
                            Icon(Icons.Filled.Share, stringResource(R.string.report_share))
                        }
                    }
                }
            )
        }
    ) { padding ->
        when (uiState) {
            GroupDetailUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }

            GroupDetailUiState.NotFound -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Text(stringResource(R.string.groups_not_found))
            }

            is GroupDetailUiState.Success -> GroupDetailContent(
                state = uiState,
                onContribute = onContribute,
                onAddExpense = onAddExpense,
                onDeleteClick = { pendingDeleteId = it.id },
                modifier = Modifier.padding(padding)
            )
        }
    }

    val pending = (uiState as? GroupDetailUiState.Success)?.history?.find { it.id == pendingDeleteId }
    if (pending != null) {
        val meContribution = pending is GroupHistoryItem.ContributionItem &&
            (uiState as GroupDetailUiState.Success).membersById[pending.contribution.memberId]?.isMe == true
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.group_delete_title)) },
            text = {
                Text(
                    stringResource(
                        if (meContribution) R.string.group_delete_contribution_me else R.string.group_delete_text
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(pending)
                    pendingDeleteId = null
                }) { Text(stringResource(R.string.group_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.add_cancel)) }
            }
        )
    }
}

@Composable
private fun GroupDetailContent(
    state: GroupDetailUiState.Success,
    onContribute: () -> Unit,
    onAddExpense: () -> Unit,
    onDeleteClick: (GroupHistoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val membersById = state.membersById
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Card(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.groups_fund), style = MaterialTheme.typography.labelLarge)
                    MoneyText(
                        state.balance.fund,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.testTag(GroupTestTags.FUND)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = onContribute) { Text(stringResource(R.string.group_contribute)) }
                        OutlinedButton(onClick = onAddExpense) { Text(stringResource(R.string.group_add_expense)) }
                    }
                }
            }
        }
        item { SectionTitle(stringResource(R.string.group_members_balance)) }
        items(state.members, key = { "member-${it.id}" }) { member ->
            val balance = state.balance.perMember[member.id] ?: 0L
            ListItem(
                headlineContent = { Text(memberLabel(member)) },
                supportingContent = if (member.role == MemberRole.TREASURER) {
                    { Text(stringResource(R.string.group_role_treasurer)) }
                } else {
                    null
                },
                trailingContent = {
                    Column(horizontalAlignment = Alignment.End) {
                        MoneyText(balance)
                        if (balance != 0L) {
                            Text(
                                stringResource(
                                    if (balance >
                                        0
                                    ) {
                                        R.string.group_balance_credit
                                    } else {
                                        R.string.group_balance_owes
                                    }
                                ),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            )
        }
        item { SectionTitle(stringResource(R.string.group_history)) }
        if (state.history.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.group_history_empty),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        items(state.history, key = { it.id }) { item ->
            HistoryRow(item, membersById, onDeleteClick)
            HorizontalDivider()
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun memberLabel(member: Member?): String = if (member == null) "?" else memberChipLabel(member)

private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM")

@Composable
private fun HistoryRow(
    item: GroupHistoryItem,
    membersById: Map<String, Member>,
    onDeleteClick: (GroupHistoryItem) -> Unit
) {
    val (headline, detail, signed) = when (item) {
        is GroupHistoryItem.ContributionItem -> Triple(
            stringResource(R.string.group_contribution_row, memberLabel(membersById[item.contribution.memberId])),
            item.contribution.note,
            item.contribution.amount
        )

        is GroupHistoryItem.ExpenseItem -> {
            val expense = item.expense
            val payer = expense.paidByMemberId?.let {
                stringResource(R.string.group_paid_by_member, memberLabel(membersById[it]))
            } ?: stringResource(R.string.group_paid_by_fund)
            val people =
                pluralStringResource(R.plurals.group_participants_count, expense.shares.size, expense.shares.size)
            val guests = if (expense.guests.isEmpty()) {
                null
            } else {
                pluralStringResource(
                    R.plurals.group_guests_paid,
                    expense.guests.size,
                    expense.guests.size,
                    VndFormatter.format(expense.guestTotal)
                )
            }
            Triple(expense.title, listOfNotNull(payer, people, guests).joinToString(" · "), -expense.amount)
        }
    }
    ListItem(
        headlineContent = { Text(headline) },
        supportingContent = {
            Text(listOf(item.date.format(dayFormatter), detail).filter { it.isNotBlank() }.joinToString(" · "))
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoneyText(signed)
                IconButton(onClick = { onDeleteClick(item) }) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription =
                            stringResource(R.string.group_delete) + " " + headline
                    )
                }
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun GroupDetailPreview() {
    val day = LocalDate.of(2026, 12, 17)
    val members = listOf("Tôi", "An", "Bình", "Chi").mapIndexed { i, name ->
        Member("m$i", "g", name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, i == 0, i)
    }
    val contributions = members.map { Contribution("c-${it.id}", "g", it.id, 200_000, day, "", 1) }
    val expenses = listOf(
        GroupExpense(
            "e", "g", "Thuê sân", 300_000, null, day, "", 2,
            SplitCalculator.split(
                300_000,
                listOf("m0", "m1", "m2")
            )
        )
    )
    FundMateTheme(dynamicColor = false) {
        GroupDetailScreen(
            uiState = GroupDetailUiState.Success(
                group = Group("g", "CLB cầu lông", 0),
                members = members,
                balance = GroupBalanceCalculator.calculate(members, contributions, expenses),
                history = GroupHistoryItem.merge(contributions, expenses)
            ),
            onBack = {},
            onContribute = {},
            onAddExpense = {},
            onDelete = {}
        )
    }
}
