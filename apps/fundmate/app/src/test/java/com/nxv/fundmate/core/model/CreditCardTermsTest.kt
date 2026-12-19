package com.nxv.fundmate.core.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreditCardTermsTest {
    private val terms = CreditCardTerms(creditLimit = 20_000_000, statementDay = 25, dueDay = 10)

    private fun card(balance: Long) =
        WalletBalance(Wallet("visa", "Visa", WalletType.CREDIT_CARD, 0, creditCard = terms), balance)

    /** AC26: spending on a card raises what is owed and lowers what is left of the limit. */
    @Test fun ac26_debtAndAvailableCredit() {
        val item = card(-1_500_000)

        assertEquals(1_500_000L, item.cardDebt)
        assertEquals(18_500_000L, item.availableCredit)
        assertFalse(item.isOverLimit)
    }

    /** AC28: spending past the limit is allowed but shown as over the limit. */
    @Test fun ac28_overLimit() {
        val item = card(-20_300_000)

        assertEquals(-300_000L, item.availableCredit)
        assertTrue(item.isOverLimit)
    }

    @Test fun overpaidCard_owesNothing_andOtherWalletsHaveNoCredit() {
        assertEquals(0L, card(200_000).cardDebt)
        assertEquals(20_200_000L, card(200_000).availableCredit)
        val cash = WalletBalance(Wallet("c", "Tiền mặt", WalletType.CASH, 0), -100_000)
        assertEquals(0L, cash.cardDebt)
        assertNull(cash.availableCredit)
        assertFalse(cash.isOverLimit)
    }

    /** AC29: after the last statement's payment date has passed, the next statement and its due date show. */
    @Test fun ac29_upcoming_movesToNextStatement_afterDueDatePassed() {
        val cycle = terms.upcoming(LocalDate.of(2026, 12, 19))

        assertEquals(LocalDate.of(2026, 12, 25), cycle.statementDate)
        assertEquals(LocalDate.of(2027, 1, 10), cycle.dueDate)
    }

    /** AC29: until the payment date, the last statement and its due date show. */
    @Test fun ac29_upcoming_keepsLastStatement_untilItsDueDate() {
        assertEquals(
            CardCycle(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 10)),
            terms.upcoming(LocalDate.of(2026, 12, 5))
        )
        assertEquals(
            CardCycle(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 10)),
            terms.upcoming(LocalDate.of(2026, 12, 10))
        )
        // On the statement day itself the new statement has closed.
        assertEquals(
            CardCycle(LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 10)),
            terms.upcoming(LocalDate.of(2026, 12, 25))
        )
    }

    @Test fun dueDay_afterStatementDay_isInTheSameMonth() {
        val sameMonth = CreditCardTerms(10_000_000, statementDay = 5, dueDay = 20)

        assertEquals(
            CardCycle(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 20)),
            sameMonth.upcoming(LocalDate.of(2026, 12, 19))
        )
        assertEquals(
            CardCycle(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 20)),
            sameMonth.upcoming(LocalDate.of(2026, 12, 21))
        )
    }

    @Test fun day31_fallsOnTheLastDayOfShortMonths() {
        val endOfMonth = CreditCardTerms(10_000_000, statementDay = 31, dueDay = 15)

        assertEquals(LocalDate.of(2027, 2, 28), endOfMonth.lastStatement(LocalDate.of(2027, 3, 10)))
        assertEquals(LocalDate.of(2027, 3, 15), endOfMonth.dueDateFor(LocalDate.of(2027, 2, 28)))
    }

    @Test fun validity() {
        assertTrue(terms.isValid)
        assertFalse(terms.copy(creditLimit = 0).isValid)
        assertFalse(terms.copy(statementDay = 0).isValid)
        assertFalse(terms.copy(dueDay = 32).isValid)
    }
}
