package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.database.dao.TransactionDao
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class OfflineFirstLedgerRepository @Inject constructor(
    private val dao: TransactionDao,
    private val timeProvider: TimeProvider
) : LedgerRepository {

    override fun observeMonth(month: YearMonth): Flow<List<Transaction>> = dao
        .observeBetween(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())
        .map { entities -> entities.map { it.toModel() } }

    override suspend fun add(input: NewTransaction): String {
        require(input.amount > 0) { "Amount must be positive" }
        require(input.category.type == input.type) { "Category ${input.category} is not a ${input.type}" }
        val now = timeProvider.nowMillis()
        val id = UUID.randomUUID().toString()
        dao.upsert(
            TransactionEntity(
                id = id,
                type = input.type.name,
                amount = input.amount,
                category = input.category.name,
                note = input.note.trim(),
                epochDay = input.date.toEpochDay(),
                sourceContributionId = null,
                createdAt = now,
                updatedAt = now
            )
        )
        return id
    }

    override suspend fun delete(id: String) {
        val existing = dao.getById(id) ?: return
        check(existing.sourceContributionId == null) { "Linked entries are deleted from the group" }
        dao.deleteById(id)
    }

    override suspend fun restore(transaction: Transaction) {
        dao.upsert(transaction.toEntity(updatedAt = timeProvider.nowMillis()))
    }
}

private fun TransactionEntity.toModel() = Transaction(
    id = id,
    type = TransactionType.valueOf(type),
    amount = amount,
    category = Category.valueOf(category),
    note = note,
    date = LocalDate.ofEpochDay(epochDay),
    createdAt = createdAt,
    sourceContributionId = sourceContributionId
)

private fun Transaction.toEntity(updatedAt: Long) = TransactionEntity(
    id = id,
    type = type.name,
    amount = amount,
    category = category.name,
    note = note,
    epochDay = date.toEpochDay(),
    sourceContributionId = sourceContributionId,
    createdAt = createdAt,
    updatedAt = updatedAt
)
