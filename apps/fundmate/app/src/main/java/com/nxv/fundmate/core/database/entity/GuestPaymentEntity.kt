package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey

/** What a guest paid into the fund for one group expense (session). */
@Entity(
    tableName = "guest_payments",
    primaryKeys = ["expenseId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = GroupExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GuestPaymentEntity(val expenseId: String, val position: Int, val name: String, val amount: Long)
