package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.groupedRowShape
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** The entries of a group as rows that together look like one card. Only the rows on screen are built. */
internal fun LazyListScope.groupHistory(
    history: List<GroupHistoryItem>,
    membersById: Map<String, Member>,
    onEdit: (GroupHistoryItem) -> Unit,
    onDeleteClick: (GroupHistoryItem) -> Unit
) = itemsIndexed(history, key = { _, item -> item.id }) { index, item ->
    HistoryRow(item, membersById, groupedRowShape(index, history.size), onEdit, onDeleteClick)
}

@Composable
private fun HistoryRow(
    item: GroupHistoryItem,
    membersById: Map<String, Member>,
    shape: Shape,
    onEdit: (GroupHistoryItem) -> Unit,
    onDeleteClick: (GroupHistoryItem) -> Unit
) {
    val (headline, detail, signed) = historyText(item, membersById)
    // Goes from one member to others: neither money in nor money out, and there is nothing to edit.
    val isShareOut = item is GroupHistoryItem.ExpenseItem && item.expense.kind == GroupExpenseKind.SHARE_OUT
    val (kind, dot) = when {
        isShareOut -> null to MaterialTheme.colorScheme.outline
        signed >= 0 -> stringResource(R.string.group_kind_income) to FundMateTheme.colors.income
        else -> stringResource(R.string.group_kind_expense) to FundMateTheme.colors.expense
    }
    val row = if (isShareOut) {
        // Read out as one row, as the ones that can be tapped are.
        Modifier.semantics(mergeDescendants = true) {}
    } else {
        Modifier.clickable(onClickLabel = stringResource(R.string.edit_title)) { onEdit(item) }
    }
    Surface(shape = shape, color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth()
                .then(row)
                .padding(horizontal = 16.dp, vertical = 6.dp),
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
                    listOfNotNull(kind, item.date.format(dayFormatter), detail)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MoneyText(
                signed,
                style = MaterialTheme.typography.labelLarge,
                showSign = !isShareOut,
                color = if (isShareOut) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified
            )
            IconButton(onClick = { onDeleteClick(item) }) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.group_delete) + " " + headline
                )
            }
        }
    }
}

/**
 * What a row says: its title, the details after the day, and the amount as the fund sees it. A balance handed on does
 * not change the fund, so that amount has no sign.
 */
@Composable
private fun historyText(item: GroupHistoryItem, membersById: Map<String, Member>): Triple<String, String, Long> =
    when (item) {
        is GroupHistoryItem.ContributionItem -> {
            val entry = item.contribution
            val label = if (entry.isPayout) R.string.group_payout_row else R.string.group_contribution_row
            Triple(stringResource(label, memberLabel(membersById[entry.memberId])), entry.note, entry.amount)
        }

        is GroupHistoryItem.ExpenseItem -> when (item.expense.kind) {
            GroupExpenseKind.EXPENSE -> expenseText(item.expense, membersById)

            GroupExpenseKind.INCOME -> {
                val people = sharedAmong(item.expense)
                val detail = listOf(item.expense.note, people).filter { it.isNotBlank() }.joinToString(" · ")
                Triple(stringResource(R.string.group_income), detail, -item.expense.amount)
            }

            GroupExpenseKind.SHARE_OUT -> {
                val title = if (item.expense.coversDebt) R.string.group_debt_covered else R.string.group_balance_left
                val whoLeft = memberLabel(membersById[item.expense.paidByMemberId])
                val people = sharedAmong(item.expense)
                val detail = people + " · " + stringResource(R.string.group_fund_unchanged)
                Triple(stringResource(title, whoLeft), detail, abs(item.expense.amount))
            }
        }
    }

@Composable
private fun expenseText(expense: GroupExpense, membersById: Map<String, Member>): Triple<String, String, Long> {
    val payer = expense.paidByMemberId?.let {
        stringResource(R.string.group_paid_by_member, memberLabel(membersById[it]))
    } ?: stringResource(R.string.group_paid_by_fund)
    val people = pluralStringResource(R.plurals.group_participants_count, expense.shares.size, expense.shares.size)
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
    return Triple(expense.title, listOfNotNull(payer, people, guests).joinToString(" · "), -expense.amount)
}

@Composable
private fun sharedAmong(expense: GroupExpense): String =
    pluralStringResource(R.plurals.group_shared_among, expense.shares.size, expense.shares.size)

@Composable
private fun memberLabel(member: Member?): String = if (member == null) "?" else memberName(member)

private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val HistoryBadge = 36.dp
private val HistoryDot = 12.dp
private const val TINT_ALPHA = 0.15f
