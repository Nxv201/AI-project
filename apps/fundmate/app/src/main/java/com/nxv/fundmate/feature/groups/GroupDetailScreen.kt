package com.nxv.fundmate.feature.groups

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.HeroCardCorner
import com.nxv.fundmate.core.designsystem.InitialAvatar
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.RoundIconButton
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.designsystem.groupFundGradient
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate

@Composable
fun GroupDetailRoute(
    onBack: () -> Unit,
    onContribute: (String) -> Unit,
    onAddExpense: (String) -> Unit,
    actions: GroupDetailActions,
    viewModel: GroupDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val deleted = uiState == GroupDetailUiState.Deleted
    LaunchedEffect(deleted) {
        if (deleted) onBack()
    }
    GroupDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onContribute = { onContribute(viewModel.groupId) },
        onAddExpense = { onAddExpense(viewModel.groupId) },
        onDelete = viewModel::onDelete,
        onDeleteGroup = viewModel::onDeleteGroup,
        onShareOut = viewModel::onShareOut,
        onShare = { state ->
            val report = FundReportFormatter.format(resources, state, viewModel.reportDate())
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, state.group.name)
                .putExtra(Intent.EXTRA_TEXT, report)
            context.startActivity(Intent.createChooser(send, resources.getString(R.string.report_share)))
        },
        actions = actions
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    uiState: GroupDetailUiState,
    onBack: () -> Unit,
    onContribute: () -> Unit,
    onAddExpense: () -> Unit,
    onDelete: (List<GroupHistoryItem>) -> Unit,
    modifier: Modifier = Modifier,
    onShare: (GroupDetailUiState.Success) -> Unit = {},
    actions: GroupDetailActions = GroupDetailActions(),
    onDeleteGroup: () -> Unit = {},
    onShareOut: (memberId: String, toIds: List<String>) -> Unit = { _, _ -> }
) {
    // Only the id is saved; the item is looked up again so a stale object is never deleted.
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var openMemberId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                colors = fundMateTopBarColors(),
                title = {
                    Text(
                        (uiState as? GroupDetailUiState.Success)?.group?.name.orEmpty(),
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    RoundIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.add_back))
                    }
                },
                actions = {
                    if (uiState is GroupDetailUiState.Success) {
                        RoundIconButton(onClick = { onShare(uiState) }) {
                            Icon(Icons.Filled.Share, stringResource(R.string.report_share))
                        }
                        GroupDetailMenu(
                            groupName = uiState.group.name,
                            onEdit = { actions.onEditGroup(uiState.group.id, false) },
                            onDelete = onDeleteGroup
                        )
                    }
                }
            )
        }
    ) { padding ->
        when (uiState) {
            GroupDetailUiState.Loading, GroupDetailUiState.Deleted ->
                Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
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
                onMemberClick = { openMemberId = it.id },
                actions = actions,
                modifier = Modifier.padding(padding)
            )
        }
    }

    val success = uiState as? GroupDetailUiState.Success
    val pending = success?.history?.find { it.id == pendingDeleteId }
    if (success != null && pending != null) {
        DeleteEntryDialog(
            item = pending,
            state = success,
            onDelete = { items ->
                onDelete(items)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
    val openMember = success?.members?.find { it.id == openMemberId }
    if (success != null && openMember != null) {
        MemberSheet(
            member = openMember,
            state = success,
            actions = actions,
            onShareOut = { toIds -> onShareOut(openMember.id, toIds) },
            onDismiss = { openMemberId = null }
        )
    }
}

@Composable
private fun GroupDetailContent(
    state: GroupDetailUiState.Success,
    onContribute: () -> Unit,
    onAddExpense: () -> Unit,
    onDeleteClick: (GroupHistoryItem) -> Unit,
    onMemberClick: (Member) -> Unit,
    actions: GroupDetailActions,
    modifier: Modifier = Modifier
) {
    // Remembered, so the rows of the history are not built again when only something else changed.
    val membersById = remember(state.members) { state.membersById }
    val gapBelow = Modifier.padding(bottom = CardGap)
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp)
    ) {
        item { FundCard(state, onContribute, onAddExpense, gapBelow) }
        item {
            GroupMembersCard(
                state = state,
                onMemberClick = onMemberClick,
                onAddMember = { actions.onEditGroup(state.group.id, true) },
                modifier = gapBelow
            )
        }
        item {
            Text(
                stringResource(R.string.group_recent),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = gapBelow.padding(horizontal = 4.dp).semantics { heading() }
            )
        }
        if (state.history.isEmpty()) {
            item {
                Text(stringResource(R.string.group_history_empty), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            groupHistory(state.history, membersById, actions.onEdit, onDeleteClick)
        }
    }
}

@Composable
private fun FundCard(
    state: GroupDetailUiState.Success,
    onContribute: () -> Unit,
    onAddExpense: () -> Unit,
    modifier: Modifier
) {
    val members = state.activeMembers
    val onHero = FundMateTheme.colors.onHero
    val gradient = Brush.linearGradient(groupFundGradient())
    CompositionLocalProvider(LocalContentColor provides onHero) {
        Column(
            modifier.fillMaxWidth()
                .clip(RoundedCornerShape(HeroCardCorner))
                .background(gradient)
                .padding(HeroPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.group_hero_label), style = MaterialTheme.typography.labelLarge)
            MoneyText(
                state.balance.fund,
                style = MaterialTheme.typography.displaySmall,
                color = onHero,
                modifier = Modifier.testTag(GroupTestTags.FUND)
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(StackOverlap)) {
                    members.take(MAX_STACKED).forEach { member ->
                        InitialAvatar(member.name, size = StackAvatarSize, borderColor = onHero)
                    }
                }
                Text(
                    pluralStringResource(R.plurals.group_hero_members, members.size, members.size),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroAction(R.string.group_hero_contribute, Icons.Rounded.Add, onContribute, Modifier.weight(1f))
                HeroAction(R.string.group_hero_expense, Icons.Rounded.Remove, onAddExpense, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroAction(label: Int, icon: ImageVector, onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = ActionHeight),
        shape = RoundedCornerShape(ActionCorner),
        colors = ButtonDefaults.buttonColors(containerColor = ActionScrim, contentColor = FundMateTheme.colors.onHero)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(label), Modifier.padding(start = 6.dp), fontWeight = FontWeight.SemiBold)
    }
}

private val ScreenPadding = 16.dp
private val CardGap = 12.dp
private val HeroPadding = 20.dp
private val StackAvatarSize = 28.dp
private val StackOverlap = (-8).dp
private const val MAX_STACKED = 5
private val ActionHeight = 44.dp
private val ActionCorner = 14.dp
private val ActionScrim = Color.White.copy(alpha = 0.18f)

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
                history = GroupHistoryItem.merge(contributions, expenses),
                today = day
            ),
            onBack = {},
            onContribute = {},
            onAddExpense = {},
            onDelete = {}
        )
    }
}
