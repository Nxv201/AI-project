package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.DefaultCategory
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.NewWallet
import com.nxv.fundmate.core.model.PaymentSuggestion
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.FakeTimeProvider
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** What the form starts with after a scan, read from earlier payments with Room. */
@RunWith(AndroidJUnit4::class)
class PaymentSuggestionTest {
    private lateinit var db: FundMateDatabase
    private lateinit var ledger: OfflineFirstLedgerRepository
    private lateinit var wallets: OfflineFirstWalletRepository
    private val shopping = Category.of(DefaultCategory.SHOPPING)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        val time = FakeTimeProvider()
        ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
        wallets = OfflineFirstWalletRepository(db, db.walletDao(), time)
    }

    @After fun tearDown() = db.close()

    private suspend fun pay(payeeKey: String?, category: Category, note: String, walletId: String) = ledger.add(
        NewTransaction(TransactionType.EXPENSE, 45_000, category, note, LocalDate.of(2026, 12, 17), walletId, payeeKey)
    )

    @Test fun ac60_samePayee_getsWhatWasPickedTheLastTime() = runTest {
        val mb = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        pay(STALL, shopping, "Cô Ba", Wallet.DEFAULT_ID)
        pay(STALL, Category.FOOD, "Cơm tấm Cô Ba", mb)
        pay(null, shopping, "Ghi tay", Wallet.DEFAULT_ID)

        assertEquals(
            PaymentSuggestion(Category.FOOD.id, mb, "Cơm tấm Cô Ba", isKnownPayee = true),
            ledger.suggestionFor(STALL)
        )
    }

    @Test fun ac60_someoneNew_getsTheCategoryAndWalletOfTheLastPayment_butNotItsNote() = runTest {
        val mb = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        pay(STALL, Category.FOOD, "Cơm tấm Cô Ba", mb)

        val sameBankOtherAccount = STALL.dropLast(1) + "8"
        listOf(sameBankOtherAccount, null).forEach {
            assertEquals(PaymentSuggestion(Category.FOOD.id, mb), ledger.suggestionFor(it))
        }
    }

    @Test fun ac60_firstPayment_startsInAWalletAtABank_ifThereIsOne() = runTest {
        assertEquals(PaymentSuggestion(), ledger.suggestionFor(STALL))

        wallets.add(NewWallet("MoMo", WalletType.E_WALLET, 0))
        val mb = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        assertEquals(PaymentSuggestion(walletId = mb), ledger.suggestionFor(STALL))
    }

    @Test fun ac60_archivedWallet_isNotSuggested() = runTest {
        val old = wallets.add(NewWallet("Ví cũ", WalletType.BANK, 0))
        val mb = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        pay(STALL, Category.FOOD, "", old)
        wallets.setArchived(old, archived = true)

        assertEquals(
            PaymentSuggestion(Category.FOOD.id, mb, note = null, isKnownPayee = true),
            ledger.suggestionFor(STALL)
        )
    }

    private companion object {
        const val STALL = "970422:0000000009"
    }
}
