package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.BalanceSplitBar
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.InitialAvatar
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.SectionHeader
import com.nxv.fundmate.core.designsystem.splitBar
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** Who has what in the fund. People who left are here while they are not even, the others behind a button. */
@Composable
internal fun GroupMembersCard(
    state: GroupDetailUiState.Success,
    onMemberClick: (Member) -> Unit,
    onAddMember: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSettled by rememberSaveable { mutableStateOf(false) }
    val members = state.membersWithBalance
    val settled = state.settledMembers
    val maxAbs = members.maxOfOrNull { abs(state.balanceOf(it)) } ?: 0L
    GroupedCard(modifier) {
        Column(Modifier.padding(vertical = CardPadding)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = CardPadding).padding(bottom = RowPadding),
                Arrangement.SpaceBetween,
                Alignment.Bottom
            ) {
                SectionHeader(stringResource(R.string.group_members_balance), Modifier.weight(1f))
                Text(
                    stringResource(R.string.group_split_legend),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            members.forEach { MemberBalanceRow(it, state, maxAbs, onMemberClick) }
            TextButton(onClick = onAddMember, modifier = Modifier.padding(horizontal = CardPadding)) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text(stringResource(R.string.create_group_add_member))
            }
            if (settled.isNotEmpty()) {
                TextButton(
                    onClick = { showSettled = !showSettled },
                    modifier = Modifier.padding(horizontal = CardPadding)
                ) {
                    Text(stringResource(R.string.group_former_members, settled.size))
                    Icon(if (showSettled) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                }
                if (showSettled) settled.forEach { MemberBalanceRow(it, state, maxAbs, onMemberClick) }
            }
        }
    }
}

@Composable
private fun MemberBalanceRow(
    member: Member,
    state: GroupDetailUiState.Success,
    maxAbs: Long,
    onClick: (Member) -> Unit
) {
    val balance = state.balanceOf(member)
    val label = memberName(member)
    val balanceLabel = when {
        balance > 0 -> R.string.group_balance_credit
        balance < 0 -> R.string.group_balance_owes
        else -> R.string.group_balance_even
    }
    Row(
        Modifier.fillMaxWidth()
            .clickable { onClick(member) }
            .heightIn(min = RowHeight)
            .padding(horizontal = CardPadding, vertical = RowPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InitialAvatar(member.name, size = AvatarSize)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    Modifier.width(NameWidth),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                BalanceSplitBar(
                    bar = splitBar(balance, maxAbs),
                    description = stringResource(R.string.group_split_cd, label, stringResource(balanceLabel)),
                    modifier = Modifier.weight(1f)
                )
                MoneyText(
                    balance,
                    Modifier.widthIn(min = AmountWidth),
                    style = MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.End),
                    showSign = true
                )
            }
            Text(
                memberNote(member, state),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(ArrowSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** "Thủ quỹ · Đóng gần nhất 16/12", with the year when it is not this one. */
@Composable
private fun memberNote(member: Member, state: GroupDetailUiState.Success): String {
    if (!member.isActive) return stringResource(R.string.group_member_left)
    val day = state.lastPaid[member.id]
    val paid = if (day == null) {
        stringResource(R.string.group_never_paid)
    } else {
        val formatter = if (day.year == state.today.year) dayFormatter else dayAndYearFormatter
        stringResource(R.string.group_last_paid, day.format(formatter))
    }
    val role = stringResource(R.string.group_role_treasurer).takeIf { member.role == MemberRole.TREASURER }
    return listOfNotNull(role, paid).joinToString(" · ")
}

private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val dayAndYearFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val CardPadding = 16.dp
private val RowPadding = 6.dp
private val RowHeight = 48.dp
private val AvatarSize = 32.dp
private val NameWidth = 76.dp
private val AmountWidth = 84.dp
private val ArrowSize = 20.dp
