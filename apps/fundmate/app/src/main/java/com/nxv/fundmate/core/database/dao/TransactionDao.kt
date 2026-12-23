package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.nxv.fundmate.core.database.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

/** What was spent in one category; [category] is a `Category` id. */
data class CategorySpending(val category: String, val total: Long)

@Dao
interface TransactionDao {
    /** Entries with [startEpochDay] <= epochDay <= [endEpochDay], newest first. */
    @Query(
        """
        SELECT * FROM transactions
        WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY epochDay DESC, createdAt DESC
        """
    )
    fun observeBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<TransactionEntity>>

    /** Expenses per category with [startEpochDay] <= epochDay <= [endEpochDay]; [walletId] null = every wallet. */
    @Query(
        """
        SELECT category, SUM(amount) AS total FROM transactions
        WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay AND type = 'EXPENSE'
            AND (:walletId IS NULL OR walletId = :walletId)
        GROUP BY category
        """
    )
    suspend fun spendingBetween(startEpochDay: Long, endEpochDay: Long, walletId: String?): List<CategorySpending>

    /** The newest expense paid by QR code to [payeeKey], or to anyone when it is null. */
    @Query(
        """
        SELECT * FROM transactions
        WHERE type = 'EXPENSE' AND payeeKey IS NOT NULL AND (:payeeKey IS NULL OR payeeKey = :payeeKey)
        ORDER BY createdAt DESC LIMIT 1
        """
    )
    suspend fun lastPaidByQr(payeeKey: String?): TransactionEntity?

    /** The newest payment nobody has confirmed, unless the person was first asked about it before [askedSince]. */
    @Query(
        """
        SELECT * FROM transactions
        WHERE awaitingQr IS NOT NULL AND (askedAt IS NULL OR askedAt >= :askedSince)
        ORDER BY createdAt DESC LIMIT 1
        """
    )
    fun observeAwaiting(askedSince: Long): Flow<TransactionEntity?>

    /** Remembers the first time only. */
    @Query("UPDATE transactions SET askedAt = :now WHERE id = :id AND askedAt IS NULL")
    suspend fun markAsked(id: String, now: Long)

    @Query("UPDATE transactions SET awaitingQr = NULL, askedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun confirmPaid(id: String, now: Long)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    /** The entry a group contribution made; there is at most one. */
    @Query("SELECT * FROM transactions WHERE sourceContributionId = :contributionId")
    suspend fun getBySource(contributionId: String): TransactionEntity?

    /** Turns every entry that came from the group into an ordinary one, which can be changed and deleted by hand. */
    @Query(
        """
        UPDATE transactions SET sourceContributionId = NULL, updatedAt = :now
        WHERE sourceContributionId IN (SELECT id FROM contributions WHERE groupId = :groupId)
        """
    )
    suspend fun unlinkGroup(groupId: String, now: Long)

    @Upsert
    suspend fun upsert(entity: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)
}
