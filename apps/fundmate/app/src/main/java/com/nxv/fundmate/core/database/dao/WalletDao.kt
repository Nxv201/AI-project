package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nxv.fundmate.core.database.entity.WalletEntity
import com.nxv.fundmate.core.database.entity.WalletSum
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY sortOrder, createdAt, id")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY sortOrder, createdAt, id")
    suspend fun getAll(): List<WalletEntity>

    /** Income minus expense per wallet, for wallets that have entries. */
    @Query(
        """
        SELECT walletId, SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END) AS total
        FROM transactions GROUP BY walletId
        """
    )
    fun observeSums(): Flow<List<WalletSum>>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getById(id: String): WalletEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :walletId")
    suspend fun countEntries(walletId: String): Int

    @Query("SELECT COUNT(*) FROM wallets WHERE archived = 0")
    suspend fun countActive(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM wallets")
    suspend fun maxSortOrder(): Int

    /** The wallet of the newest entry, if that wallet is not archived. */
    @Query(
        """
        SELECT w.id FROM transactions t JOIN wallets w ON w.id = t.walletId
        WHERE w.archived = 0 ORDER BY t.createdAt DESC LIMIT 1
        """
    )
    suspend fun lastUsedActiveId(): String?

    @Query("SELECT id FROM wallets WHERE archived = 0 ORDER BY sortOrder, createdAt, id LIMIT 1")
    suspend fun firstActiveId(): String?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: WalletEntity)

    @Update
    suspend fun update(entity: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun delete(id: String)
}

/** The wallet a new entry goes into unless the user picks one: the last one used, else the first. */
suspend fun WalletDao.defaultWalletId(): String =
    lastUsedActiveId() ?: firstActiveId() ?: error("There is always at least one wallet that is not archived")
