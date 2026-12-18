package com.nxv.fundmate.core.database.entity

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
    val updatedAt: Long
)

/** The sum of one wallet's entries: income positive, expense negative. */
data class WalletSum(val walletId: String, val total: Long)
