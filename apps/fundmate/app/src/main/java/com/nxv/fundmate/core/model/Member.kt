package com.nxv.fundmate.core.model

enum class MemberRole { TREASURER, MEMBER }

data class Member(
    val id: String,
    val groupId: String,
    val name: String,
    val role: MemberRole,
    val isMe: Boolean,
    /** Order in the group; also decides who takes the extra đồng when splitting. */
    val position: Int
)
