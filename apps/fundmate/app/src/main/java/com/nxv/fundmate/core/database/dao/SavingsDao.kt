package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nxv.fundmate.core.database.entity.SavingsGoalEntity
import com.nxv.fundmate.core.database.entity.SavingsMoveEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsDao {
    @Query("SELECT * FROM savings_goals ORDER BY createdAt, id")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_moves ORDER BY epochDay, createdAt")
    fun observeMoves(): Flow<List<SavingsMoveEntity>>

    @Query("SELECT COUNT(*) FROM savings_goals WHERE id = :id")
    suspend fun goalExists(id: String): Int

    @Query("SELECT COALESCE(SUM(amount), 0) FROM savings_moves WHERE goalId = :goalId")
    suspend fun savedIn(goalId: String): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoal(entity: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMove(entity: SavingsMoveEntity)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteGoal(id: String)
}
