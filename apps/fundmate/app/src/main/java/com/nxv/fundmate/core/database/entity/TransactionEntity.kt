package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index("epochDay"),
        Index(value = ["sourceContributionId"], unique = true)
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    /** [com.nxv.fundmate.core.model.TransactionType] name. */
    val type: String,
    val amount: Long,
    /** [com.nxv.fundmate.core.model.Category] name. */
    val category: String,
    val note: String,
    val epochDay: Long,
    /** Set when this entry was created from a group contribution (foreign key added in DB v2). */
    val sourceContributionId: String?,
    val createdAt: Long,
    val updatedAt: Long
)
