package com.nxv.fundmate.feature.groups

import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.Wallet
import kotlinx.coroutines.flow.first

/** My wallets on a group form, read once: none can change while the form is on screen. */
internal class MyWallets(private val wallets: List<Wallet> = emptyList(), private val defaultId: String? = null) {
    /** The wallets in use, and the one the entry being edited is already in. */
    fun pickable(savedIn: String?): List<Wallet> = wallets.filter { !it.archived || it.id == savedIn }

    /** What [picked] means, as [KEY_WALLET] holds it: the default wallet until something is picked. */
    fun choice(picked: String?): PersonalEntry = when (val id = picked ?: defaultId) {
        null -> PersonalEntry.Default
        NO_ENTRY -> PersonalEntry.None
        else -> PersonalEntry.InWallet(id)
    }

    companion object {
        /** In the draft of a form: the id of the wallet picked, or [NO_ENTRY]; null until one is picked. */
        const val KEY_WALLET = "wallet"
        const val NO_ENTRY = ""

        /** Balances add up every entry there is, so only once the form is about my money. */
        suspend fun read(repository: WalletRepository) =
            MyWallets(repository.observeBalances().first().map { it.wallet }, repository.defaultWalletId())

        /** What [KEY_WALLET] holds for [choice]. */
        fun draft(choice: PersonalEntry): String = (choice as? PersonalEntry.InWallet)?.walletId ?: NO_ENTRY
    }
}
