package com.nxv.fundmate.core.model

import java.time.LocalDate

/**
 * Money moved from one wallet to another, like withdrawing cash from the bank. It changes both
 * balances but is neither income nor expense, so month totals and budgets ignore it.
 */
data class Transfer(
    val id: String,
    val fromWalletId: String,
    val toWalletId: String,
    val amount: Long,
    val date: LocalDate,
    val note: String,
    val createdAt: Long
)

/** Input for a new transfer: two different wallets that are not archived, [amount] > 0. */
data class NewTransfer(
    val fromWalletId: String,
    val toWalletId: String,
    val amount: Long,
    val date: LocalDate,
    val note: String = ""
)
