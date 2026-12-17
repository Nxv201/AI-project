package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    foreignKeys = [
        // Deleting a group contribution removes the personal entry it created.
        ForeignKey(
            entity = ContributionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceContributionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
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
    /** [com.nxv.fundmate.core.model.Category] id: a `DefaultCategory` name or a `categories.id`. */
    val category: String,
    val note: String,
    val epochDay: Long,
    /** Set when this entry was created from a group contribution. */
    val sourceContributionId: String?,
    val createdAt: Long,
    val updatedAt: Long
)
