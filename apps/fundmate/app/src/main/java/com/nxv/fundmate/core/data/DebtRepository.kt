package com.nxv.fundmate.core.data

import androidx.room.withTransaction
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.DebtDao
import com.nxv.fundmate.core.database.entity.DebtEntity
import com.nxv.fundmate.core.database.entity.DebtPaymentEntity
import com.nxv.fundmate.core.model.Debt
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.DebtPayment
import com.nxv.fundmate.core.model.NewDebt
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

interface DebtRepository {
    /** All debts with their payments, newest first. */
    fun observeDebts(): Flow<List<Debt>>

    /** [NewDebt.person] is trimmed and must not be blank; amount > 0. Returns the new id. */
    suspend fun addDebt(input: NewDebt): String

    /** Records a repayment; [amount] must be > 0 and at most what is still owed. */
    suspend fun addPayment(debtId: String, amount: Long, date: LocalDate)

    /** Deletes the debt and its payments. */
    suspend fun deleteDebt(id: String)
}

class OfflineFirstDebtRepository @Inject constructor(
    private val database: FundMateDatabase,
    private val dao: DebtDao,
    private val timeProvider: TimeProvider
) : DebtRepository {

    override fun observeDebts(): Flow<List<Debt>> = combine(dao.observeDebts(), dao.observePayments()) {
            debts,
            payments
        ->
        val byDebt = payments.groupBy { it.debtId }
        debts.map { it.toModel(byDebt[it.id].orEmpty()) }
    }

    override suspend fun addDebt(input: NewDebt): String {
        val person = input.person.trim()
        require(person.isNotEmpty() && person.length <= NewDebt.MAX_PERSON_LENGTH) { "Invalid person" }
        require(input.amount > 0) { "Amount must be positive" }
        val now = timeProvider.nowMillis()
        val id = UUID.randomUUID().toString()
        dao.insertDebt(
            DebtEntity(
                id,
                person,
                input.direction.name,
                input.amount,
                input.date.toEpochDay(),
                input.note.trim(),
                now,
                now
            )
        )
        return id
    }

    override suspend fun addPayment(debtId: String, amount: Long, date: LocalDate) {
        require(amount > 0) { "Amount must be positive" }
        database.withTransaction {
            val debt = requireNotNull(dao.getDebt(debtId)) { "No debt $debtId" }
            require(amount <= debt.amount - dao.paidFor(debtId)) { "More than what is owed" }
            dao.insertPayment(
                DebtPaymentEntity(
                    UUID.randomUUID().toString(),
                    debtId,
                    amount,
                    date.toEpochDay(),
                    timeProvider.nowMillis()
                )
            )
        }
    }

    override suspend fun deleteDebt(id: String) = dao.deleteDebt(id)
}

private fun DebtEntity.toModel(payments: List<DebtPaymentEntity>) = Debt(
    id = id,
    person = person,
    direction = DebtDirection.valueOf(direction),
    amount = amount,
    date = LocalDate.ofEpochDay(epochDay),
    note = note,
    createdAt = createdAt,
    payments = payments.map {
        DebtPayment(it.id, it.debtId, it.amount, LocalDate.ofEpochDay(it.epochDay), it.createdAt)
    }
)
