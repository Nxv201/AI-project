package com.nxv.fundmate.feature.groups

import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member

/** What tapping something on the group screen does, besides the buttons that were always there. */
class GroupDetailActions(
    val onEdit: (GroupHistoryItem) -> Unit = {},
    /** Opens the form of the group itself; with addRow it starts with an empty line for somebody new. */
    val onEditGroup: (groupId: String, addRow: Boolean) -> Unit = { _, _ -> },
    /** Opens the form for money paid in, with the member picked and what they owe as the amount; 0 leaves it empty. */
    val onContributeFor: (member: Member, owed: Long) -> Unit = { _, _ -> },
    /** Opens the form for money given back, with their balance as the amount. */
    val onPayOut: (Member) -> Unit = {},
    /** These three open the form of the group too: nothing changes before it is saved. */
    val onRename: (Member) -> Unit = {},
    val onLeave: (Member) -> Unit = {},
    val onBringBack: (Member) -> Unit = {}
)
