package com.nxv.fundmate.feature.groups

import com.nxv.fundmate.core.model.GroupHistoryItem

/** What tapping something on the group screen does, besides the buttons that were always there. */
class GroupDetailActions(
    val onEdit: (GroupHistoryItem) -> Unit = {},
    /** Opens the form of the group itself; with addRow it starts with an empty line for somebody new. */
    val onEditGroup: (groupId: String, addRow: Boolean) -> Unit = { _, _ -> }
)
