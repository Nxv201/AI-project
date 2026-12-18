package com.nxv.fundmate.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.dao.TransactionDao
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.model.Wallet
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionDaoTest {
    private lateinit var db: FundMateDatabase
    private lateinit var dao: TransactionDao

    private val dec = LocalDate.of(2026, 12, 1).toEpochDay()..LocalDate.of(2026, 12, 31).toEpochDay()

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        dao = db.transactionDao()
    }

    @After fun tearDown() = db.close()

    private fun entity(id: String, date: LocalDate, createdAt: Long) = TransactionEntity(
        id = id,
        type = "EXPENSE",
        amount = 10_000,
        category = "FOOD",
        note = "",
        epochDay = date.toEpochDay(),
        sourceContributionId = null,
        walletId = Wallet.DEFAULT_ID,
        createdAt = createdAt,
        updatedAt = createdAt
    )

    @Test fun observeBetween_filtersMonth_newestFirst() = runTest {
        dao.upsert(entity("nov", LocalDate.of(2026, 11, 30), 1))
        dao.upsert(entity("early", LocalDate.of(2026, 12, 1), 2))
        dao.upsert(entity("late", LocalDate.of(2026, 12, 17), 3))
        dao.upsert(entity("lateAfter", LocalDate.of(2026, 12, 17), 4))

        val ids = dao.observeBetween(dec.first, dec.last).first().map { it.id }

        assertEquals(listOf("lateAfter", "late", "early"), ids)
    }

    @Test fun deleteById_removesRow() = runTest {
        dao.upsert(entity("a", LocalDate.of(2026, 12, 2), 1))
        dao.deleteById("a")
        assertEquals(emptyList<TransactionEntity>(), dao.observeBetween(dec.first, dec.last).first())
    }
}
