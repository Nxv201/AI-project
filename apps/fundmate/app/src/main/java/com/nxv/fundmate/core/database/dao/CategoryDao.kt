package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.nxv.fundmate.core.database.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY createdAt, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY createdAt, id")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: CategoryEntity)

    /** Returns the number of rows changed: 0 when [id] is not a category the user added. */
    @Query("UPDATE categories SET name = :name, icon = :icon WHERE id = :id")
    suspend fun update(id: String, name: String, icon: String?): Int

    @Query("UPDATE transactions SET category = :toId, updatedAt = :now WHERE category = :fromId")
    suspend fun moveTransactions(fromId: String, toId: String, now: Long)

    @Query("DELETE FROM budgets WHERE categoryId = :id")
    suspend fun deleteBudget(id: String)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Deletes category [id] in one transaction: its entries move to [moveToId] and its budget goes. */
    @Transaction
    suspend fun deleteMovingTransactions(id: String, moveToId: String, now: Long) {
        moveTransactions(id, moveToId, now)
        deleteBudget(id)
        deleteById(id)
    }
}
