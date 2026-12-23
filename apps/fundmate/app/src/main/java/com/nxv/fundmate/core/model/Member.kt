package com.nxv.fundmate.core.model

import java.time.LocalDate

enum class MemberRole { TREASURER, MEMBER }

data class Member(
    val id: String,
    val groupId: String,
    val name: String,
    val role: MemberRole,
    val isMe: Boolean,
    /** Order in the group; also decides who takes the extra đồng when splitting. */
    val position: Int,
    /** The day they left the group; null while they take part. */
    val leftOn: LocalDate? = null
) {
    val isActive: Boolean get() = leftOn == null
}

/** A member with their balance. [hasEntries] is true once they paid in, paid for something or shared an expense. */
data class MemberBalance(val member: Member, val balance: Long, val hasEntries: Boolean)

/**
 * What to know before giving a member money back. [openAdvance] is what I paid for the group and have not got back; it
 * is 0 for anyone else.
 */
data class PayoutInfo(val balance: Long, val fund: Long, val openAdvance: Long)
