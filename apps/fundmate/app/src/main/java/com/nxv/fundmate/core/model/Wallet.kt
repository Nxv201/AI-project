package com.nxv.fundmate.core.model

/** What kind of place the money is in. Only picks the icon; every type works the same way. */
enum class WalletType { CASH, BANK, E_WALLET, OTHER }

/**
 * A money source, like "Tiền mặt" or "Vietcombank". Every personal entry belongs to one wallet.
 * [initialBalance] (VND, may be negative) is what the wallet held before its first entry.
 * An [archived] wallet keeps its history but is hidden when picking a wallet for a new entry.
 */
data class Wallet(
    val id: String,
    val name: String,
    val type: WalletType,
    val initialBalance: Long,
    val excludeFromTotal: Boolean = false,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = 0,
    /** True for "Tiền mặt" until its balance was checked once (edited, adjusted, or the hint dismissed). */
    val needsBalanceCheck: Boolean = false
) {
    companion object {
        /** The wallet every entry from before wallets existed was moved into. */
        const val DEFAULT_ID = "cash-default"
        const val DEFAULT_NAME = "Tiền mặt"
        const val MAX_NAME_LENGTH = 30
    }
}

/** A wallet and what it holds now: initial balance + income − expense. */
data class WalletBalance(val wallet: Wallet, val balance: Long) {
    companion object {
        /** "Tổng các ví": wallets that are neither archived nor excluded from the total. */
        fun total(balances: List<WalletBalance>): Long = balances
            .filter { !it.wallet.archived && !it.wallet.excludeFromTotal }
            .sumOf { it.balance }
    }
}

/** Input for adding or editing a wallet. [name] is trimmed and must be 1..[Wallet.MAX_NAME_LENGTH] characters. */
data class NewWallet(
    val name: String,
    val type: WalletType,
    val initialBalance: Long,
    val excludeFromTotal: Boolean = false
)

/** A wallet rule that stopped a change. Nothing was saved. */
class WalletRuleException(val reason: Reason) : Exception(reason.name) {
    enum class Reason {
        /** Another wallet already has this name (ignoring case). */
        NAME_TAKEN,

        /** The last wallet that is not archived cannot be archived or deleted. */
        LAST_WALLET,

        /** A wallet with entries can only be archived. */
        HAS_ENTRIES
    }
}
