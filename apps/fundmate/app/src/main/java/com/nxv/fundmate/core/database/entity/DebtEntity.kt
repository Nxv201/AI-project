package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey val id: String,
    val person: String,
    /** [com.nxv.fundmate.core.model.DebtDirection] name. */
    val direction: String,
    val amount: Long,
    val epochDay: Long,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** One repayment of a debt; deleting the debt removes its payments. */
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("debtId")]
)
data class DebtPaymentEntity(
    @PrimaryKey val id: String,
    val debtId: String,
    val amount: Long,
    val epochDay: Long,
    val createdAt: Long
)
