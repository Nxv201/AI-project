package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.NewDebt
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
class OfflineFirstDebtRepositoryTest {
    private lateinit var db: FundMateDatabase
    private lateinit var repository: OfflineFirstDebtRepository
    private val today = LocalDate.of(2026, 12, 17)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        repository = OfflineFirstDebtRepository(db, db.debtDao(), FakeTimeProvider(today))
    }

    @After fun tearDown() = db.close()

    @Test fun ac10_paymentsReduceRemaining_untilSettled() = runTest {
        val id = repository.addDebt(NewDebt(" An ", DebtDirection.LENT, 500_000, today, ""))
        repository.addPayment(id, 200_000, today)
        assertEquals(300_000L, repository.observeDebts().first().single().remaining)

        repository.addPayment(id, 300_000, today)
        val debt = repository.observeDebts().first().single()
        assertEquals("An", debt.person)
        assertTrue(debt.isSettled)
        assertEquals(2, debt.payments.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun overpaymentIsRejected() = runTest {
        val id = repository.addDebt(NewDebt("An", DebtDirection.LENT, 500_000, today, ""))
        repository.addPayment(id, 500_001, today)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankPersonIsRejected() = runTest {
        repository.addDebt(NewDebt("  ", DebtDirection.BORROWED, 1_000, today, ""))
    }

    @Test fun ac10_3_deleteRemovesPayments() = runTest {
        val id = repository.addDebt(NewDebt("An", DebtDirection.LENT, 500_000, today, ""))
        repository.addPayment(id, 100_000, today)

        repository.deleteDebt(id)

        assertTrue(repository.observeDebts().first().isEmpty())
        assertTrue(db.backupDao().debtPayments().isEmpty())
    }
}
