package com.nxv.fundmate.core.model

/**
 * [fund] is what the group fund holds. [perMember] is each member's balance:
 * positive means the group holds money of theirs, negative means they owe.
 */
data class GroupBalance(val fund: Long, val perMember: Map<String, Long>)

/** Where a member's balance comes from. Nothing is below 0 except [settled]. */
data class MemberStatement(
    val contributed: Long = 0,
    /** Given back to them. */
    val returned: Long = 0,
    /** Paid out of pocket for the group. */
    val advanced: Long = 0,
    /** What they carry of the expenses. */
    val shares: Long = 0,
    /** Their part of money in the fund that was nobody's. */
    val income: Long = 0,
    /** Their part of what people who left had or owed. For who left, minus that balance: it was handed on. */
    val settled: Long = 0
) {
    val balance: Long get() = contributed - returned + advanced - shares + income + settled
}
