package com.nxv.fundmate.core.model

/**
 * [fund] is what the group fund holds. [perMember] is each member's balance:
 * positive means the group holds money of theirs, negative means they owe.
 */
data class GroupBalance(val fund: Long, val perMember: Map<String, Long>)
