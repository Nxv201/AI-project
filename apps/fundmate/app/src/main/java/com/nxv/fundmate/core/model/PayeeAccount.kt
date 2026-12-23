package com.nxv.fundmate.core.model

/** Where a bank transfer goes: the bank's 6-digit BIN and the account number there (digits, sometimes letters). */
data class PayeeAccount(val bin: String, val number: String)
