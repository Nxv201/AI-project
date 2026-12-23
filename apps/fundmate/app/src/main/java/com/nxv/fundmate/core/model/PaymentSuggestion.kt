package com.nxv.fundmate.core.model

/** What a form opened from a QR code can start with. Null leaves a field as it is on any new entry. */
data class PaymentSuggestion(
    val categoryId: String? = null,
    val walletId: String? = null,
    val note: String? = null,
    /** True when the same payee was paid before. */
    val isKnownPayee: Boolean = false
)
