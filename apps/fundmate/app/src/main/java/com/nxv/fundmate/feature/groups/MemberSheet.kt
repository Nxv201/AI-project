package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.ActionItem
import com.nxv.fundmate.core.designsystem.InitialAvatar
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberStatement
import java.time.format.DateTimeFormatter

/** Bottom sheet about one member: what their balance is made of, then what can be done. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MemberSheet(
    member: Member,
    state: GroupDetailUiState.Success,
    actions: GroupDetailActions,
    onDismiss: () -> Unit
) {
    val statement = remember(member.id, state.history) { GroupBalanceCalculator.statement(member.id, state.history) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 8.dp)) {
            Row(
                Modifier.padding(horizontal = SheetPadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InitialAvatar(member.name)
                Column(Modifier.weight(1f)) {
                    Text(memberName(member), style = MaterialTheme.typography.titleMedium)
                    member.leftOn?.let {
                        Text(
                            stringResource(R.string.member_left_on, it.format(dayFormatter)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                MoneyText(statement.balance, style = MaterialTheme.typography.titleMedium, showSign = true)
            }
            statement.lines().forEach { (label, amount) -> StatementLine(stringResource(label), amount) }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            MemberActions(member, statement.balance, actions, onDismiss)
        }
    }
}

/** What goes into the balance, signed; only what is not 0. */
private fun MemberStatement.lines(): List<Pair<Int, Long>> = listOf(
    R.string.member_contributed to contributed,
    R.string.member_advanced to advanced,
    R.string.member_shares to -shares,
    R.string.member_returned to -returned,
    R.string.member_income to income,
    R.string.member_settled to settled
).filter { (_, amount) -> amount != 0L }

@Composable
private fun StatementLine(label: String, amount: Long) {
    Row(Modifier.padding(horizontal = SheetPadding, vertical = 4.dp).semantics(mergeDescendants = true) {}) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        MoneyText(
            amount,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MemberActions(member: Member, balance: Long, actions: GroupDetailActions, onDismiss: () -> Unit) {
    val owed = maxOf(0L, -balance)
    val contribute = { actions.onContributeFor(member, owed) }
    val payOut = { actions.onPayOut(member) }.takeIf { balance > 0 }
    if (member.isActive) {
        ActionItem(Icons.Rounded.Add, stringResource(R.string.contribution_title), contribute, onDismiss)
        ActionItem(Icons.Rounded.Remove, stringResource(R.string.payout_title), payOut, onDismiss)
        ActionItem(
            Icons.Outlined.Edit,
            stringResource(R.string.member_rename),
            { actions.onRename(member) },
            onDismiss
        )
        val leave = { actions.onLeave(member) }.takeUnless { member.isMe }
        ActionItem(Icons.Outlined.PersonRemove, stringResource(R.string.member_leave), leave, onDismiss)
    } else {
        val collect = stringResource(R.string.member_collect, VndFormatter.format(owed))
        ActionItem(Icons.Rounded.Add, collect, contribute.takeIf { owed > 0 }, onDismiss)
        ActionItem(Icons.Rounded.Remove, stringResource(R.string.payout_title), payOut, onDismiss)
        ActionItem(
            Icons.Outlined.PersonAdd,
            stringResource(R.string.group_edit_bring_back),
            { actions.onBringBack(member) },
            onDismiss
        )
    }
}

private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val SheetPadding = 20.dp
