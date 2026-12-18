package com.nxv.fundmate.core.database

import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType

private const val WALLETS_SQL =
    "CREATE TABLE IF NOT EXISTS `wallets` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, " +
        "`initialBalance` INTEGER NOT NULL, `excludeFromTotal` INTEGER NOT NULL, `archived` INTEGER NOT NULL, " +
        "`sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"

/** Adds the "Tiền mặt" wallet (balance 0). Every database needs at least one wallet. */
private fun SupportSQLiteDatabase.insertDefaultWallet() = execSQL(
    "INSERT OR IGNORE INTO wallets (id, name, type, initialBalance, excludeFromTotal, archived, sortOrder, " +
        "createdAt, updatedAt) VALUES (?, ?, ?, 0, 0, 0, 0, 0, 0)",
    arrayOf(Wallet.DEFAULT_ID, Wallet.DEFAULT_NAME, WalletType.CASH.name)
)

/**
 * v7 → v8: creates `wallets` with "Tiền mặt", and rebuilds `transactions` with a `walletId` column
 * (SQLite cannot add a NOT NULL foreign key column in place). Every old entry goes into "Tiền mặt".
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(WALLETS_SQL)
        db.insertDefaultWallet()
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `_new_transactions` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                "`amount` INTEGER NOT NULL, `category` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                "`epochDay` INTEGER NOT NULL, `sourceContributionId` TEXT, `walletId` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`sourceContributionId`) REFERENCES `contributions`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
        )
        db.execSQL(
            "INSERT INTO `_new_transactions` (id, type, amount, category, note, epochDay, sourceContributionId, " +
                "walletId, createdAt, updatedAt) SELECT id, type, amount, category, note, epochDay, " +
                "sourceContributionId, ?, createdAt, updatedAt FROM transactions",
            arrayOf(Wallet.DEFAULT_ID)
        )
        db.execSQL("DROP TABLE transactions")
        db.execSQL("ALTER TABLE `_new_transactions` RENAME TO `transactions`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_epochDay` ON `transactions` (`epochDay`)")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_sourceContributionId` " +
                "ON `transactions` (`sourceContributionId`)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId` ON `transactions` (`walletId`)")
    }
}

/** On a fresh install, creates the "Tiền mặt" wallet so there is always one to put entries in. */
val SEED_DEFAULT_WALLET = object : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) = db.insertDefaultWallet()
}
