package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.NewTransfer
import com.nxv.fundmate.core.model.NewWallet
import com.nxv.fundmate.core.model.Transfer
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import com.nxv.fundmate.core.model.WalletRuleException
import com.nxv.fundmate.core.model.WalletType
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Starts with the "Tiền mặt" wallet. Balances are the initial balance plus whatever [setMoved] says. */
class FakeWalletRepository : WalletRepository {
    private val wallets = MutableStateFlow(listOf(Wallet(Wallet.DEFAULT_ID, Wallet.DEFAULT_NAME, WalletType.CASH, 0)))
    private val moved = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val transfers = MutableStateFlow<List<Transfer>>(emptyList())
    val addedTransfers = mutableListOf<NewTransfer>()
    private var nextId = 1
    var defaultId: String = Wallet.DEFAULT_ID

    /** Makes the next rule-checked call fail with [reason]. */
    var failWith: WalletRuleException.Reason? = null

    fun set(vararg items: Wallet) = wallets.update { items.toList() }

    fun setMoved(walletId: String, amount: Long) = moved.update { it + (walletId to amount) }

    fun get(id: String): Wallet? = wallets.value.find { it.id == id }

    override fun observeBalances(): Flow<List<WalletBalance>> = combine(wallets, moved, transfers) {
            list,
            sums,
            moves
        ->
        list.map { wallet ->
            val transferred = moves.sumOf {
                when (wallet.id) {
                    it.toWalletId -> it.amount
                    it.fromWalletId -> -it.amount
                    else -> 0L
                }
            }
            WalletBalance(wallet, wallet.initialBalance + (sums[wallet.id] ?: 0L) + transferred)
        }
    }

    fun setTransfers(vararg items: Transfer) = transfers.update { items.toList() }

    override fun observeTransfers(month: YearMonth): Flow<List<Transfer>> =
        transfers.map { list -> list.filter { YearMonth.from(it.date) == month }.sortedByDescending { it.date } }

    override suspend fun addTransfer(input: NewTransfer): String {
        require(input.fromWalletId != input.toWalletId && input.amount > 0)
        addedTransfers += input
        val id = "t${nextId++}"
        transfers.update {
            it + Transfer(id, input.fromWalletId, input.toWalletId, input.amount, input.date, input.note, 0)
        }
        return id
    }

    override suspend fun deleteTransfer(id: String) = transfers.update { list -> list.filterNot { it.id == id } }

    override suspend fun restoreTransfer(transfer: Transfer) = transfers.update { it + transfer }

    /** (walletId, actual balance) per call to [adjustBalance]. */
    val adjustments = mutableListOf<Pair<String, Long>>()

    override suspend fun adjustBalance(walletId: String, actualBalance: Long) {
        adjustments += walletId to actualBalance
        val wallet = requireNotNull(get(walletId))
        setMoved(walletId, actualBalance - wallet.initialBalance)
        edit(walletId) { it.copy(needsBalanceCheck = false) }
    }

    override suspend fun markBalanceChecked(walletId: String) = edit(walletId) { it.copy(needsBalanceCheck = false) }

    override suspend fun add(input: NewWallet): String {
        fail()
        val id = "w${nextId++}"
        wallets.update {
            it +
                Wallet(
                    id,
                    input.name.trim(),
                    input.type,
                    input.initialBalance,
                    input.excludeFromTotal,
                    sortOrder = it.size,
                    creditCard = input.creditCard.takeIf { input.type == WalletType.CREDIT_CARD }
                )
        }
        return id
    }

    override suspend fun update(id: String, input: NewWallet) {
        fail()
        edit(id) {
            it.copy(
                name = input.name.trim(),
                type = input.type,
                initialBalance = input.initialBalance,
                excludeFromTotal = input.excludeFromTotal,
                creditCard = input.creditCard.takeIf { input.type == WalletType.CREDIT_CARD }
            )
        }
    }

    override suspend fun setArchived(id: String, archived: Boolean) {
        fail()
        edit(id) { it.copy(archived = archived) }
    }

    override suspend fun delete(id: String) {
        fail()
        wallets.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun defaultWalletId(): String = defaultId

    private fun fail() {
        failWith?.let { throw WalletRuleException(it) }
    }

    private fun edit(id: String, transform: (Wallet) -> Wallet) =
        wallets.update { list -> list.map { if (it.id == id) transform(it) else it } }
}
