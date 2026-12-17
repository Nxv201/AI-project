package com.nxv.fundmate.core.model

data class Group(val id: String, val name: String, val createdAt: Long)

/** A group with its fund balance, for the groups list. */
data class GroupSummary(val group: Group, val fund: Long)

data class NewGroup(val name: String, val members: List<NewMember>)

data class NewMember(val name: String, val role: MemberRole, val isMe: Boolean)
