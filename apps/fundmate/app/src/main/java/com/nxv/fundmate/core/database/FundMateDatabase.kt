package com.nxv.fundmate.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.nxv.fundmate.core.database.dao.TransactionDao
import com.nxv.fundmate.core.database.entity.TransactionEntity

@Database(
    entities = [TransactionEntity::class],
    version = 1,
    exportSchema = true
)
abstract class FundMateDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    companion object {
        const val NAME = "fundmate.db"
    }
}
