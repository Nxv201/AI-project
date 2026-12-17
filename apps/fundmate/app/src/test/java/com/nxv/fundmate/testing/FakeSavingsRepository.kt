package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.SavingsRepository
import com.nxv.fundmate.core.model.SavingsGoal
import com.nxv.fundmate.core.model.SavingsMove
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSavingsRepository : SavingsRepository {
    private val goals = MutableStateFlow<List<SavingsGoal>>(emptyList())
    private var nextId = 1

    override fun observeGoals(): Flow<List<SavingsGoal>> = goals

    override suspend fun addGoal(name: String, target: Long): String {
        require(name.isNotBlank() && target > 0)
        val id = "g${nextId++}"
        goals.update { it + SavingsGoal(id, name.trim(), target, nextId.toLong()) }
        return id
    }

    override suspend fun deposit(goalId: String, amount: Long) = move(goalId, amount)

    override suspend fun withdraw(goalId: String, amount: Long) = move(goalId, -amount)

    override suspend fun deleteGoal(id: String) = goals.update { list -> list.filterNot { it.id == id } }

    private fun move(goalId: String, amount: Long) {
        val goal = goals.value.first { it.id == goalId }
        require(goal.saved + amount >= 0)
        val move = SavingsMove("m${nextId++}", goalId, amount, 0, nextId.toLong())
        goals.update { list -> list.map { if (it.id == goalId) it.copy(moves = it.moves + move) else it } }
    }
}
