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
        ),
        // A wallet with entries cannot be deleted, only archived.
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("epochDay"),
        Index(value = ["sourceContributionId"], unique = true),
        Index("walletId")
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
    /** The wallet the money came from or went into: a `wallets.id`. */
    val walletId: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Who was paid, on an entry made from a QR code: a `PaymentQr.Payable.payeeKey`. Null on any other entry. */
    val payeeKey: String? = null,
    /** As `Transaction.awaitingQr`. */
    val awaitingQr: String? = null,
    /** As `Transaction.askedAt`. */
    val askedAt: Long? = null
)
