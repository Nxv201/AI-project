package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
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
import kotlin.math.abs

/**
 * Bottom sheet about one member: what their balance is made of, then what can be done. Handing on the balance of
 * somebody who left first asks here, in place of all that, to whom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MemberSheet(
    member: Member,
    state: GroupDetailUiState.Success,
    actions: GroupDetailActions,
    onShareOut: (toIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val statement = remember(member.id, state.history) { GroupBalanceCalculator.statement(member.id, state.history) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var asksToWhom by rememberSaveable { mutableStateOf(false) }
    val canShareOut = !member.isActive && statement.balance != 0L
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        if (asksToWhom && canShareOut) {
            ShareOutStep(member, statement.balance, state.activeMembers, onShareOut, onDismiss)
        } else {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 8.dp)) {
                MemberHeader(member, statement.balance)
                statement.lines().forEach { (label, amount) -> StatementLine(stringResource(label), amount) }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                val shareOut = { asksToWhom = true }.takeIf { canShareOut }
                MemberActions(member, statement.balance, actions, shareOut, onDismiss)
            }
        }
    }
}

@Composable
private fun MemberHeader(member: Member, balance: Long) {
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
        MoneyText(balance, style = MaterialTheme.typography.titleMedium, showSign = true)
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

/** [onShareOut] is null when there is no balance to hand on. */
@Composable
private fun MemberActions(
    member: Member,
    balance: Long,
    actions: GroupDetailActions,
    onShareOut: (() -> Unit)?,
    onDismiss: () -> Unit
) {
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
        // Goes on in this sheet, so it must not close.
        ActionItem(Icons.Outlined.Groups, stringResource(shareOutLabel(balance)), onShareOut, onDismiss = {})
        ActionItem(
            Icons.Outlined.PersonAdd,
            stringResource(R.string.group_edit_bring_back),
            { actions.onBringBack(member) },
            onDismiss
        )
    }
}

/** Who takes over the [balance] of [member]: everyone at first. The button stays in view in a big group too. */
@Composable
private fun ShareOutStep(
    member: Member,
    balance: Long,
    others: List<Member>,
    onShareOut: (toIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var pickedIds by rememberSaveable { mutableStateOf(others.map { it.id }) }
    var isConfirmed by remember { mutableStateOf(false) }
    val picked = others.filter { it.id in pickedIds }
    Column(Modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
        MemberHeader(member, balance)
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = SheetPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (picked.isNotEmpty()) {
                val text = if (balance > 0) R.plurals.member_leave_balance_text else R.plurals.member_cover_debt_text
                val amount = VndFormatter.format(abs(balance))
                Text(
                    pluralStringResource(text, picked.size, amount, member.name, picked.size),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            val allPicked = picked.size == others.size
            PickerHeader(stringResource(R.string.member_share_among), allPicked) {
                pickedIds = if (allPicked) emptyList() else others.map { it.id }
            }
            MemberChips(others, pickedIds.toSet()) { id ->
                pickedIds = if (id in pickedIds) pickedIds - id else pickedIds + id
            }
        }
        Button(
            onClick = {
                // Both taps of a double tap can come before the sheet is gone.
                if (!isConfirmed) {
                    isConfirmed = true
                    onDismiss()
                    onShareOut(picked.map { it.id })
                }
            },
            enabled = picked.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = SheetPadding, vertical = 8.dp)
        ) { Text(stringResource(shareOutLabel(balance))) }
    }
}

/** What handing on [balance] is called: money left to the group, or a debt it covers. */
private fun shareOutLabel(balance: Long): Int =
    if (balance > 0) R.string.member_leave_balance else R.string.member_cover_debt

private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val SheetPadding = 20.dp
