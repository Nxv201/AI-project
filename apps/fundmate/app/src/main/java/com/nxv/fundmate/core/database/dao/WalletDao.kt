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

    /** Income − expense + transfers in − transfers out, per wallet that has any of them. */
    @Query(
        """
        SELECT walletId, SUM(total) AS total FROM (
            SELECT walletId, CASE WHEN type = 'INCOME' THEN amount ELSE -amount END AS total FROM transactions
            UNION ALL SELECT toWalletId AS walletId, amount AS total FROM transfers
            UNION ALL SELECT fromWalletId AS walletId, -amount AS total FROM transfers
        ) GROUP BY walletId
        """
    )
    fun observeSums(): Flow<List<WalletSum>>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getById(id: String): WalletEntity?

    /** Entries and transfers that use the wallet. */
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM transactions WHERE walletId = :walletId)
            + (SELECT COUNT(*) FROM transfers WHERE fromWalletId = :walletId OR toWalletId = :walletId)
        """
    )
    suspend fun countEntries(walletId: String): Int

    /** Income − expense + transfers in − transfers out of one wallet, without its initial balance. */
    @Query(
        """
        SELECT COALESCE(SUM(total), 0) FROM (
            SELECT CASE WHEN type = 'INCOME' THEN amount ELSE -amount END AS total
            FROM transactions WHERE walletId = :walletId
            UNION ALL SELECT amount AS total FROM transfers WHERE toWalletId = :walletId
            UNION ALL SELECT -amount AS total FROM transfers WHERE fromWalletId = :walletId
        )
        """
    )
    suspend fun sumOf(walletId: String): Long

    @Query("SELECT COUNT(*) FROM wallets WHERE archived = 0")
    suspend fun countActive(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM wallets")
    suspend fun maxSortOrder(): Int

    /**
     * The wallet of the newest entry in one that is not archived. Paying by QR code doesn't count: that takes a bank
     * wallet, while the next entry typed in by hand is mostly cash. Nor does paying into a group fund, for the same
     * reason.
     */
    @Query(
        """
        SELECT w.id FROM transactions t JOIN wallets w ON w.id = t.walletId
        WHERE w.archived = 0 AND t.payeeKey IS NULL AND t.sourceContributionId IS NULL
        ORDER BY t.createdAt DESC LIMIT 1
        """
    )
    suspend fun lastUsedActiveId(): String?

    @Query("SELECT id FROM wallets WHERE archived = 0 ORDER BY sortOrder, createdAt, id LIMIT 1")
    suspend fun firstActiveId(): String?

    @Query("SELECT id FROM wallets WHERE archived = 0 AND type = 'BANK' ORDER BY sortOrder, createdAt, id LIMIT 1")
    suspend fun firstActiveBankId(): String?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: WalletEntity)

    @Update
    suspend fun update(entity: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun delete(id: String)
}

/** The wallet a new entry goes into unless the user picks one: the last one used by hand, else the first. */
suspend fun WalletDao.defaultWalletId(): String =
    lastUsedActiveId() ?: firstActiveId() ?: error("There is always at least one wallet that is not archived")
