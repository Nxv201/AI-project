package com.nxv.fundmate.core.data

import androidx.room.withTransaction
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.SavingsDao
import com.nxv.fundmate.core.database.entity.SavingsGoalEntity
import com.nxv.fundmate.core.database.entity.SavingsMoveEntity
import com.nxv.fundmate.core.model.SavingsGoal
import com.nxv.fundmate.core.model.SavingsMove
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

interface SavingsRepository {
    /** Goals with their money moves, oldest goal first. */
    fun observeGoals(): Flow<List<SavingsGoal>>

    /** [name] is trimmed and must not be blank; [target] > 0. Returns the new id. */
    suspend fun addGoal(name: String, target: Long): String

    /** Puts [amount] (> 0) into the goal. */
    suspend fun deposit(goalId: String, amount: Long)

    /** Takes [amount] (> 0, at most what is saved) out of the goal. */
    suspend fun withdraw(goalId: String, amount: Long)

    /** Deletes the goal and its moves. */
    suspend fun deleteGoal(id: String)
}

class OfflineFirstSavingsRepository @Inject constructor(
    private val database: FundMateDatabase,
    private val dao: SavingsDao,
    private val timeProvider: TimeProvider
) : SavingsRepository {

    override fun observeGoals(): Flow<List<SavingsGoal>> = combine(dao.observeGoals(), dao.observeMoves()) {
            goals,
            moves
        ->
        val byGoal = moves.groupBy { it.goalId }
        goals.map { goal ->
            SavingsGoal(
                id = goal.id,
                name = goal.name,
                target = goal.target,
                createdAt = goal.createdAt,
                moves = byGoal[goal.id].orEmpty().map {
                    SavingsMove(it.id, it.goalId, it.amount, it.epochDay, it.createdAt)
                }
            )
        }
    }

    override suspend fun addGoal(name: String, target: Long): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= SavingsGoal.MAX_NAME_LENGTH) { "Invalid name" }
        require(target > 0) { "Target must be positive" }
        val now = timeProvider.nowMillis()
        val id = UUID.randomUUID().toString()
        dao.insertGoal(SavingsGoalEntity(id, trimmed, target, now, now))
        return id
    }

    override suspend fun deposit(goalId: String, amount: Long) {
        require(amount > 0) { "Amount must be positive" }
        move(goalId, amount)
    }

    override suspend fun withdraw(goalId: String, amount: Long) {
        require(amount > 0) { "Amount must be positive" }
        move(goalId, -amount)
    }

    override suspend fun deleteGoal(id: String) = dao.deleteGoal(id)

    private suspend fun move(goalId: String, amount: Long) = database.withTransaction {
        require(dao.goalExists(goalId) == 1) { "No goal $goalId" }
        require(dao.savedIn(goalId) + amount >= 0) { "Cannot take out more than is saved" }
        dao.insertMove(
            SavingsMoveEntity(
                UUID.randomUUID().toString(),
                goalId,
                amount,
                timeProvider.today().toEpochDay(),
                timeProvider.nowMillis()
            )
        )
    }
}
