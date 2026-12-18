package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Money moved between two wallets. A wallet with transfers cannot be deleted, only archived. */
@Entity(
    tableName = "transfers",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromWalletId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["toWalletId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("fromWalletId"), Index("toWalletId"), Index("epochDay")]
)
data class TransferEntity(
    @PrimaryKey val id: String,
    val fromWalletId: String,
    val toWalletId: String,
    val amount: Long,
    val epochDay: Long,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long
)
