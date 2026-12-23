package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.Member

/** Label over a list of members, with a button that picks everyone, or nobody once everyone is picked. */
@Composable
internal fun PickerHeader(title: String, allSelected: Boolean, onToggleAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        TextButton(onClick = onToggleAll) {
            Text(stringResource(if (allSelected) R.string.member_pick_none else R.string.member_pick_all))
        }
    }
}

/** One chip per member; any number of them can be picked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemberChips(members: List<Member>, selectedIds: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        members.forEach { member ->
            FilterChip(
                selected = member.id in selectedIds,
                onClick = { onToggle(member.id) },
                label = { Text(memberChipLabel(member)) }
            )
        }
    }
}

@Composable
internal fun memberChipLabel(member: Member): String =
    if (member.isMe && member.name != CreateGroupViewModel.DEFAULT_ME_NAME) {
        stringResource(R.string.group_me_suffix, member.name)
    } else {
        member.name
    }
