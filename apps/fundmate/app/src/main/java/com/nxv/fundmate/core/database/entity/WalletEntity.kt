package com.nxv.fundmate.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** [com.nxv.fundmate.core.model.WalletType] name. */
    val type: String,
    val initialBalance: Long,
    val excludeFromTotal: Boolean,
    val archived: Boolean,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
    /** Credit card only (all three set, or all null). VND, > 0. */
    @ColumnInfo(defaultValue = "NULL") val creditLimit: Long? = null,
    /** Credit card only: day of the month the statement closes, 1..31. */
    @ColumnInfo(defaultValue = "NULL") val statementDay: Int? = null,
    /** Credit card only: day of the month the payment is due, 1..31. */
    @ColumnInfo(defaultValue = "NULL") val dueDay: Int? = null
)

/** The sum of one wallet's entries: income positive, expense negative. */
data class WalletSum(val walletId: String, val total: Long)
