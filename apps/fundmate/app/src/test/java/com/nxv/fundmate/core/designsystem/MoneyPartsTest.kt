package com.nxv.fundmate.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyPartsTest {
    @Test fun positive_splitsNumberAndUnit() {
        assertEquals(MoneyParts("1.250.000", "đ"), moneyParts(1_250_000))
    }

    @Test fun negative_usesTypographicMinus() {
        assertEquals(MoneyParts("\u221250.000", "đ"), moneyParts(-50_000))
    }

    @Test fun zero_hasNoSign() {
        assertEquals(MoneyParts("0", "đ"), moneyParts(0, showSign = true))
    }

    @Test fun showSign_addsPlusOnlyForPositive() {
        assertEquals("+50.000", moneyParts(50_000, showSign = true).number)
        assertEquals("\u221250.000", moneyParts(-50_000, showSign = true).number)
    }

    @Test fun withoutSign_joinsBackToVndFormatter() {
        listOf(0L, 7L, 999L, 1_000L, -1_234_567L, Long.MAX_VALUE, -Long.MAX_VALUE).forEach { amount ->
            val parts = moneyParts(amount)
            assertEquals(VndFormatter.format(amount), parts.number + parts.unit)
        }
    }
}
