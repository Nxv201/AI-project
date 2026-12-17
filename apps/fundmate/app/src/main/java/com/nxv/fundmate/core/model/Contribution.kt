package com.nxv.fundmate.core.model

import java.time.LocalDate

/** Money a member puts into the group fund. */
data class Contribution(
    val id: String,
    val groupId: String,
    val memberId: String,
    val amount: Long,
    val date: LocalDate,
    val note: String,
    val createdAt: Long
)

data class NewContribution(
    val groupId: String,
    val memberId: String,
    val amount: Long,
    val date: LocalDate,
    val note: String
)
