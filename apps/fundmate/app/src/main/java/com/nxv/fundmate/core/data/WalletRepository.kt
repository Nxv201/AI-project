package com.nxv.fundmate.core.data

import androidx.room.withTransaction
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.WalletDao
import com.nxv.fundmate.core.database.dao.defaultWalletId
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.database.entity.TransferEntity
import com.nxv.fundmate.core.database.entity.WalletEntity
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CreditCardTerms
import com.nxv.fundmate.core.model.NewTransfer
import com.nxv.fundmate.core.model.NewWallet
import com.nxv.fundmate.core.model.Transfer
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import com.nxv.fundmate.core.model.WalletRuleException
import com.nxv.fundmate.core.model.WalletRuleException.Reason
import com.nxv.fundmate.core.model.WalletType
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

interface WalletRepository {
    /** Every wallet, archived ones included, in display order, with what each holds now. */
    fun observeBalances(): Flow<List<WalletBalance>>

    /** Adds a wallet at the end of the list and returns its id. Throws [WalletRuleException] on a taken name. */
    suspend fun add(input: NewWallet): String

    /** Changes name, type, initial balance and "exclude from total". Throws [WalletRuleException] on a taken name. */
    suspend fun update(id: String, input: NewWallet)

    /** Archives or brings back a wallet. The last wallet that is not archived cannot be archived. */
    suspend fun setArchived(id: String, archived: Boolean)

    /** Deletes a wallet without entries. Throws [WalletRuleException] if it has entries or is the last one. */
    suspend fun delete(id: String)

    /** The wallet a new entry starts in: the last one used by hand, if not archived, else the first. */
    suspend fun defaultWalletId(): String

    /** The month's transfers, newest first. */
    fun observeTransfers(month: YearMonth): Flow<List<Transfer>>

    /** Moves money between two different wallets that are not archived. Returns the transfer's id. */
    suspend fun addTransfer(input: NewTransfer): String

    suspend fun deleteTransfer(id: String)

    /** Puts back a transfer removed by [deleteTransfer] (undo). */
    suspend fun restoreTransfer(transfer: Transfer)

    /**
     * Makes the wallet hold [actualBalance] by adding a "Điều chỉnh số dư" entry for the difference,
     * dated today. Nothing is added when there is no difference. The wallet must not be archived.
     */
    suspend fun adjustBalance(walletId: String, actualBalance: Long)

    /** The user has seen and dismissed the "check your cash balance" hint. */
    suspend fun markBalanceChecked(walletId: String)
}

class OfflineFirstWalletRepository @Inject constructor(
    private val database: FundMateDatabase,
    private val dao: WalletDao,
    private val timeProvider: TimeProvider
) : WalletRepository {

    override fun observeBalances(): Flow<List<WalletBalance>> = combine(dao.observeAll(), dao.observeSums()) {
            wallets,
            sums
        ->
        val totals = sums.associate { it.walletId to it.total }
        wallets.map { WalletBalance(it.toModel(), it.initialBalance + (totals[it.id] ?: 0L)) }
    }

    override suspend fun add(input: NewWallet): String = database.withTransaction {
        val name = validName(input.name, exceptId = null)
        val now = timeProvider.nowMillis()
        val id = UUID.randomUUID().toString()
        dao.insert(
            WalletEntity(
                id = id,
                name = name,
                type = input.type.name,
                initialBalance = input.initialBalance,
                excludeFromTotal = input.excludeFromTotal,
                archived = false,
                sortOrder = dao.maxSortOrder() + 1,
                createdAt = now,
                updatedAt = now
            ).withCard(validCard(input))
        )
        id
    }

    override suspend fun update(id: String, input: NewWallet) = database.withTransaction {
        val existing = requireNotNull(dao.getById(id)) { "No wallet $id" }
        dao.update(
            existing.copy(
                name = validName(input.name, exceptId = id),
                type = input.type.name,
                initialBalance = input.initialBalance,
                excludeFromTotal = input.excludeFromTotal,
                updatedAt = timeProvider.nowMillis()
            ).withCard(validCard(input))
        )
    }

    override suspend fun setArchived(id: String, archived: Boolean) = database.withTransaction {
        val existing = requireNotNull(dao.getById(id)) { "No wallet $id" }
        if (existing.archived == archived) return@withTransaction
        if (archived && dao.countActive() <= 1) throw WalletRuleException(Reason.LAST_WALLET)
        dao.update(existing.copy(archived = archived, updatedAt = timeProvider.nowMillis()))
    }

    override suspend fun delete(id: String) = database.withTransaction {
        val existing = dao.getById(id) ?: return@withTransaction
        if (dao.countEntries(id) > 0) throw WalletRuleException(Reason.HAS_ENTRIES)
        if (!existing.archived && dao.countActive() <= 1) throw WalletRuleException(Reason.LAST_WALLET)
        database.budgetDao().deleteForWallet(id)
        dao.delete(id)
    }

    override suspend fun defaultWalletId(): String = dao.defaultWalletId()

    override suspend fun adjustBalance(walletId: String, actualBalance: Long) = database.withTransaction {
        val wallet = requireNotNull(dao.getById(walletId)) { "No wallet $walletId" }
        require(!wallet.archived) { "Wallet $walletId is archived" }
        val current = wallet.initialBalance + dao.sumOf(walletId)
        val difference = actualBalance - current
        val now = timeProvider.nowMillis()
        if (difference != 0L) {
            val category = if (difference > 0) Category.ADJUSTMENT_IN else Category.ADJUSTMENT_OUT
            database.transactionDao().upsert(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    type = category.type.name,
                    amount = abs(difference),
                    category = category.id,
                    note = "",
                    epochDay = timeProvider.today().toEpochDay(),
                    sourceContributionId = null,
                    walletId = walletId,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        dao.update(wallet.copy(updatedAt = now))
    }

    override suspend fun markBalanceChecked(walletId: String) = database.withTransaction {
        val wallet = dao.getById(walletId) ?: return@withTransaction
        dao.update(wallet.copy(updatedAt = timeProvider.nowMillis()))
    }

    override fun observeTransfers(month: YearMonth): Flow<List<Transfer>> =
        database.transferDao().observeTransfersBetween(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())
            .map { list -> list.map { it.toModel() } }

    override suspend fun addTransfer(input: NewTransfer): String = database.withTransaction {
        require(input.amount > 0) { "Amount must be positive" }
        require(input.fromWalletId != input.toWalletId) { "Transfer needs two different wallets" }
        listOf(input.fromWalletId, input.toWalletId).forEach { id ->
            val wallet = requireNotNull(dao.getById(id)) { "Unknown wallet $id" }
            require(!wallet.archived) { "Wallet $id is archived" }
        }
        val now = timeProvider.nowMillis()
        val id = UUID.randomUUID().toString()
        database.transferDao().insertTransfer(
            TransferEntity(
                id = id,
                fromWalletId = input.fromWalletId,
                toWalletId = input.toWalletId,
                amount = input.amount,
                epochDay = input.date.toEpochDay(),
                note = input.note.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
        id
    }

    override suspend fun deleteTransfer(id: String) = database.transferDao().deleteTransfer(id)

    override suspend fun restoreTransfer(transfer: Transfer) = database.transferDao().insertTransfer(
        TransferEntity(
            id = transfer.id,
            fromWalletId = transfer.fromWalletId,
            toWalletId = transfer.toWalletId,
            amount = transfer.amount,
            epochDay = transfer.date.toEpochDay(),
            note = transfer.note,
            createdAt = transfer.createdAt,
            updatedAt = timeProvider.nowMillis()
        )
    )

    /** The card terms to store: required and valid for a credit card, dropped for every other type. */
    private fun validCard(input: NewWallet): CreditCardTerms? {
        if (input.type != WalletType.CREDIT_CARD) return null
        val card = requireNotNull(input.creditCard) { "A credit card needs a limit, statement day and due day" }
        require(card.isValid) { "Invalid credit card terms" }
        return card
    }

    private suspend fun validName(name: String, exceptId: String?): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= Wallet.MAX_NAME_LENGTH) { "Invalid name" }
        val taken = dao.getAll().any { it.id != exceptId && it.name.equals(trimmed, ignoreCase = true) }
        if (taken) throw WalletRuleException(Reason.NAME_TAKEN)
        return trimmed
    }
}

private fun WalletEntity.toModel() = Wallet(
    id = id,
    name = name,
    type = WalletType.valueOf(type),
    initialBalance = initialBalance,
    excludeFromTotal = excludeFromTotal,
    archived = archived,
    sortOrder = sortOrder,
    createdAt = createdAt,
    needsBalanceCheck = id == Wallet.DEFAULT_ID && updatedAt == 0L,
    creditCard = if (creditLimit != null && statementDay != null && dueDay != null) {
        CreditCardTerms(creditLimit, statementDay, dueDay)
    } else {
        null
    }
)

private fun WalletEntity.withCard(card: CreditCardTerms?) =
    copy(creditLimit = card?.creditLimit, statementDay = card?.statementDay, dueDay = card?.dueDay)

private fun TransferEntity.toModel() = Transfer(
    id = id,
    fromWalletId = fromWalletId,
    toWalletId = toWalletId,
    amount = amount,
    date = LocalDate.ofEpochDay(epochDay),
    note = note,
    createdAt = createdAt
)
