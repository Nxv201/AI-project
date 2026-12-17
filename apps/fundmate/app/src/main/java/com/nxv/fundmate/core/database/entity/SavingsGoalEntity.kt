package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val target: Long,
    val createdAt: Long,
    val updatedAt: Long
)

/** Money put into (positive) or taken out of (negative) a goal; deleting the goal removes them. */
@Entity(
    tableName = "savings_moves",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("goalId")]
)
data class SavingsMoveEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val amount: Long,
    val epochDay: Long,
    val createdAt: Long
)
