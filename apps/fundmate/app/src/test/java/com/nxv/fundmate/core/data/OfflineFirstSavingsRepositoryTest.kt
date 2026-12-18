package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.testing.FakeTimeProvider
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineFirstSavingsRepositoryTest {
    private lateinit var db: FundMateDatabase
    private lateinit var repository: OfflineFirstSavingsRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        repository = OfflineFirstSavingsRepository(db, db.savingsDao(), FakeTimeProvider(LocalDate.of(2026, 12, 17)))
    }

    @After fun tearDown() = db.close()

    @Test fun depositsAndWithdrawals_addUp() = runTest {
        val id = repository.addGoal(" Mua xe ", 20_000_000)
        repository.deposit(id, 5_000_000)
        repository.withdraw(id, 1_000_000)

        val goal = repository.observeGoals().first().single()
        assertEquals("Mua xe", goal.name)
        assertEquals(4_000_000L, goal.saved)
    }

    @Test(expected = IllegalArgumentException::class)
    fun withdrawMoreThanSaved_isRejected() = runTest {
        val id = repository.addGoal("Mua xe", 20_000_000)
        repository.deposit(id, 1_000)
        repository.withdraw(id, 1_001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroTarget_isRejected() = runTest {
        repository.addGoal("Mua xe", 0)
    }

    @Test fun deleteRemovesMoves() = runTest {
        val id = repository.addGoal("Mua xe", 20_000_000)
        repository.deposit(id, 5_000_000)

        repository.deleteGoal(id)

        assertTrue(repository.observeGoals().first().isEmpty())
        assertTrue(db.backupDao().savingsMoves().isEmpty())
    }
}
