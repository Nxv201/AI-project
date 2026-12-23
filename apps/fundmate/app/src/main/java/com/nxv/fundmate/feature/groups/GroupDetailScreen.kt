package com.nxv.fundmate.feature.groups

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.BalanceSplitBar
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.HeroCardCorner
import com.nxv.fundmate.core.designsystem.InitialAvatar
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.RoundIconButton
import com.nxv.fundmate.core.designsystem.SectionHeader
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.designsystem.groupFundGradient
import com.nxv.fundmate.core.designsystem.splitBar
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
import kotlin.math.abs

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
    actions: GroupDetailActions = GroupDetailActions()
) {
    // Only the id is saved; the item is looked up again so a stale object is never deleted.
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }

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
                        RoundIconButton(onClick = { actions.onEditGroup(uiState.group.id, false) }) {
                            Icon(Icons.Outlined.Edit, stringResource(R.string.group_edit))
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
}

@Composable
private fun GroupDetailContent(
    state: GroupDetailUiState.Success,
    onContribute: () -> Unit,
    onAddExpense: () -> Unit,
    onDeleteClick: (GroupHistoryItem) -> Unit,
    actions: GroupDetailActions,
    modifier: Modifier = Modifier
) {
    val membersById = state.membersById
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(CardGap)
    ) {
        item { FundCard(state, onContribute, onAddExpense) }
        item { MembersCard(state, onAddMember = { actions.onEditGroup(state.group.id, true) }) }
        item {
            Text(
                stringResource(R.string.group_recent),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() }
            )
        }
        if (state.history.isEmpty()) {
            item {
                Text(stringResource(R.string.group_history_empty), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            item {
                GroupedCard {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        state.history.forEach { item ->
                            key(item.id) { HistoryRow(item, membersById, actions.onEdit, onDeleteClick) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FundCard(state: GroupDetailUiState.Success, onContribute: () -> Unit, onAddExpense: () -> Unit) {
    val members = state.activeMembers
    val onHero = FundMateTheme.colors.onHero
    val gradient = Brush.linearGradient(groupFundGradient())
    CompositionLocalProvider(LocalContentColor provides onHero) {
        Column(
            Modifier.fillMaxWidth()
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

/** Who has what in the fund. People who left are here while they are not even, the others behind a button. */
@Composable
private fun MembersCard(state: GroupDetailUiState.Success, onAddMember: () -> Unit) {
    var showSettled by rememberSaveable { mutableStateOf(false) }
    val members = state.membersWithBalance
    val settled = state.settledMembers
    val maxAbs = members.maxOfOrNull { abs(state.balanceOf(it)) } ?: 0L
    GroupedCard {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(CardGap)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                SectionHeader(stringResource(R.string.group_members_balance), Modifier.weight(1f))
                Text(
                    stringResource(R.string.group_split_legend),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            members.forEach { MemberBalanceRow(it, state.balanceOf(it), maxAbs) }
            TextButton(onClick = onAddMember) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text(stringResource(R.string.create_group_add_member))
            }
            if (settled.isNotEmpty()) {
                TextButton(onClick = { showSettled = !showSettled }) {
                    Text(stringResource(R.string.group_former_members, settled.size))
                    Icon(if (showSettled) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                }
                if (showSettled) settled.forEach { MemberBalanceRow(it, 0L, maxAbs) }
            }
        }
    }
}

@Composable
private fun MemberBalanceRow(member: Member, balance: Long, maxAbs: Long) {
    val label = memberLabel(member)
    val state = stringResource(
        when {
            balance > 0 -> R.string.group_balance_credit
            balance < 0 -> R.string.group_balance_owes
            else -> R.string.group_balance_even
        }
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InitialAvatar(member.name, size = RowAvatarSize)
        Column(Modifier.width(NameWidth)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val note = when {
                !member.isActive -> R.string.group_member_left
                member.role == MemberRole.TREASURER -> R.string.group_role_treasurer
                else -> null
            }
            if (note != null) {
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        BalanceSplitBar(
            bar = splitBar(balance, maxAbs),
            description = stringResource(R.string.group_split_cd, label, state),
            modifier = Modifier.weight(1f)
        )
        MoneyText(
            balance,
            Modifier.width(AmountWidth),
            style = MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.End),
            showSign = true
        )
    }
}

@Composable
private fun memberLabel(member: Member?): String = if (member == null) "?" else memberName(member)

@Composable
private fun HistoryRow(
    item: GroupHistoryItem,
    membersById: Map<String, Member>,
    onEdit: (GroupHistoryItem) -> Unit,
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
    val kind = stringResource(if (signed >= 0) R.string.group_kind_income else R.string.group_kind_expense)
    val colors = FundMateTheme.colors
    val dot = if (signed >= 0) colors.income else colors.expense
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.edit_title)) { onEdit(item) }
            .padding(horizontal = CardPadding, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(HistoryBadge).clip(CircleShape).background(dot.copy(alpha = TINT_ALPHA)),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(HistoryDot).clip(CircleShape).background(dot))
        }
        Column(Modifier.weight(1f)) {
            Text(headline, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                listOf(kind, item.date.format(dayFormatter), detail).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MoneyText(signed, style = MaterialTheme.typography.labelLarge, showSign = true)
        IconButton(onClick = { onDeleteClick(item) }) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.group_delete) + " " + headline
            )
        }
    }
}

private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val ScreenPadding = 16.dp
private val CardGap = 12.dp
private val CardPadding = 16.dp
private val HeroPadding = 20.dp
private val StackAvatarSize = 28.dp
private val StackOverlap = (-8).dp
private const val MAX_STACKED = 5
private val ActionHeight = 44.dp
private val ActionCorner = 14.dp
private val ActionScrim = Color.White.copy(alpha = 0.18f)
private val RowAvatarSize = 32.dp
private val NameWidth = 76.dp
private val AmountWidth = 84.dp
private val HistoryBadge = 36.dp
private val HistoryDot = 12.dp
private const val TINT_ALPHA = 0.15f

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
