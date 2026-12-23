package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.testing.FakeTimeProvider
import java.time.LocalDate
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Which payment the ledger asks about, and for how long, read with Room. */
@RunWith(AndroidJUnit4::class)
class AwaitingPaymentTest {
    private lateinit var db: FundMateDatabase
    private lateinit var ledger: OfflineFirstLedgerRepository
    private val time = FakeTimeProvider(now = 100.days.inWholeMilliseconds)
    private val today = LocalDate.of(2026, 12, 17)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
    }

    @After fun tearDown() = db.close()

    private fun expense(amount: Long, code: String?) =
        NewTransaction(TransactionType.EXPENSE, amount, Category.FOOD, "", today, awaitingQr = code)

    private suspend fun asked() = ledger.observeAwaitingPayment().first()

    @Test fun ac81_asksAboutTheNewestPayment_whichIsAlreadyCounted() = runTest {
        ledger.add(expense(45_000, CODE))
        val newest = ledger.add(expense(95_000, CODE))
        ledger.add(expense(10_000, code = null))

        assertEquals(newest, asked()?.id)
        assertEquals(mapOf(Category.FOOD.id to 150_000L), ledger.spendingBetween(today, today))
    }

    @Test fun ac82_confirmedPayment_stays_andTheOneBeforeItIsAskedAbout() = runTest {
        val older = ledger.add(expense(45_000, code = ""))
        val newest = ledger.add(expense(95_000, CODE))

        ledger.confirmPaid(newest)

        val confirmed = checkNotNull(ledger.getById(newest))
        assertFalse(confirmed.isAwaitingPayment)
        assertEquals(95_000L, confirmed.amount)
        assertEquals(older, asked()?.id)
    }

    @Test fun ac83_undoingTheDelete_bringsTheQuestionBack() = runTest {
        ledger.markAsked(ledger.add(expense(45_000, CODE)))
        val payment = checkNotNull(asked())

        ledger.delete(payment.id)
        assertNull(asked())

        ledger.restore(payment)
        assertEquals(payment, asked())
    }

    @Test fun ac84_asksFor24Hours_fromTheFirstTimeThePersonSeesIt() = runTest {
        val id = ledger.add(expense(45_000, CODE))
        time.now += 3.days.inWholeMilliseconds
        assertEquals(CODE, asked()?.awaitingQr)

        ledger.markAsked(id)
        time.now += 23.hours.inWholeMilliseconds
        ledger.markAsked(id)
        assertNotNull(asked())

        time.now += 2.hours.inWholeMilliseconds
        assertNull(asked())
        val entry = checkNotNull(ledger.getById(id))
        assertEquals(45_000L, entry.amount)
        assertEquals(CODE, entry.awaitingQr)
    }

    @Test fun ac86_editedPayment_isNotAskedAboutAgain() = runTest {
        val id = ledger.add(expense(45_000, CODE))
        ledger.markAsked(id)

        ledger.update(id, expense(54_000, code = null))

        assertNull(asked())
        val entry = checkNotNull(ledger.getById(id))
        assertEquals(54_000L, entry.amount)
        assertNull(entry.askedAt)
    }

    private companion object {
        const val CODE = "000201...6304ABCD"
    }
}
