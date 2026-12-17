package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.DebtRepository
import com.nxv.fundmate.core.model.Debt
import com.nxv.fundmate.core.model.DebtPayment
import com.nxv.fundmate.core.model.NewDebt
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeDebtRepository : DebtRepository {
    private val debts = MutableStateFlow<List<Debt>>(emptyList())
    private var nextId = 1

    override fun observeDebts(): Flow<List<Debt>> = debts

    override suspend fun addDebt(input: NewDebt): String {
        require(input.person.isNotBlank() && input.amount > 0)
        val id = "d${nextId++}"
        debts.update {
            listOf(
                Debt(id, input.person.trim(), input.direction, input.amount, input.date, input.note, nextId.toLong())
            ) +
                it
        }
        return id
    }

    override suspend fun addPayment(debtId: String, amount: Long, date: LocalDate) {
        val debt = debts.value.first { it.id == debtId }
        require(amount in 1..debt.remaining)
        val payment = DebtPayment("p${nextId++}", debtId, amount, date, nextId.toLong())
        debts.update { list -> list.map { if (it.id == debtId) it.copy(payments = it.payments + payment) else it } }
    }

    override suspend fun deleteDebt(id: String) = debts.update { list -> list.filterNot { it.id == id } }
}
