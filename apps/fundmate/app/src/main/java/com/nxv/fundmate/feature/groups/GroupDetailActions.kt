package com.nxv.fundmate.feature.groups

import com.nxv.fundmate.core.model.GroupHistoryItem

/** What tapping something on the group screen does, besides the buttons that were always there. */
class GroupDetailActions(val onEdit: (GroupHistoryItem) -> Unit = {})
