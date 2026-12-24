package com.nxv.fundmate.core.model

data class Group(val id: String, val name: String, val createdAt: Long)

/** A group with its fund balance, for the groups list. */
data class GroupSummary(val group: Group, val fund: Long)

data class NewGroup(val name: String, val members: List<NewMember>)

data class NewMember(val name: String, val role: MemberRole, val isMe: Boolean)

/** A group as it should be after an edit. [members] is everyone who takes part from now on, "me" included. */
data class GroupEdit(val groupId: String, val name: String, val members: List<EditedMember>)

/** [id] is null for somebody new. */
data class EditedMember(val id: String?, val name: String, val role: MemberRole)
