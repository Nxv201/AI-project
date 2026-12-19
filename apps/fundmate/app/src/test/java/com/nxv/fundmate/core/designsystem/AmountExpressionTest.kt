package com.nxv.fundmate.core.designsystem

import com.nxv.fundmate.core.designsystem.AmountExpression.DIVIDE
import com.nxv.fundmate.core.designsystem.AmountExpression.MINUS
import com.nxv.fundmate.core.designsystem.AmountExpression.PLUS
import com.nxv.fundmate.core.designsystem.AmountExpression.TIMES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountExpressionTest {
    private fun type(vararg keys: String) = keys.fold("") { e, k -> AmountExpression.input(e, k) }

    @Test fun digitsDropLeadingZeros() {
        assertEquals("", type("0", "000"))
        assertEquals("5", type("0", "5"))
        assertEquals("50000", type("5", "0", "000"))
    }

    @Test fun eachNumberStopsAtTwelveDigits() {
        val twelve = type(*Array(13) { "9" })
        assertEquals("9".repeat(12), twelve)
        assertEquals("9".repeat(12) + "+" + "1".repeat(12), type(twelve, "+", *Array(13) { "1" }))
    }

    @Test fun operatorIsIgnoredAtStartAndReplacesAnotherOperator() {
        assertEquals("", type("$PLUS"))
        assertEquals("5$TIMES", type("5", "$PLUS", "$TIMES"))
    }

    @Test fun timesAndDivideGoBeforePlusAndMinus() {
        assertEquals(190_000L, AmountExpression.evaluate("120000${PLUS}35000${TIMES}2"))
        assertEquals(90_000L, AmountExpression.evaluate("100000${MINUS}20000${DIVIDE}2"))
    }

    @Test fun divisionRoundsHalfUpToTheDong() {
        assertEquals(33_334L, AmountExpression.evaluate("100001${DIVIDE}3"))
        assertEquals(2L, AmountExpression.evaluate("3${DIVIDE}2"))
    }

    @Test fun trailingOperatorIsIgnored() = assertEquals(50_000L, AmountExpression.evaluate("50000$PLUS"))

    @Test fun invalidResultsAreNull() {
        assertNull(AmountExpression.evaluate(""))
        assertNull(AmountExpression.evaluate("5${DIVIDE}0"))
        assertNull(AmountExpression.evaluate("5${MINUS}9"))
        assertNull(AmountExpression.evaluate("999999999999${PLUS}1"))
    }

    @Test fun resultDigitsIsEmptyForZeroOrInvalid() {
        assertEquals("", AmountExpression.resultDigits("5${MINUS}5"))
        assertEquals("", AmountExpression.resultDigits("5${DIVIDE}0"))
        assertEquals("70000", AmountExpression.resultDigits("50000${PLUS}20000"))
    }

    @Test fun prettyGroupsThousandsAndSpacesOperators() =
        assertEquals("120.000 $PLUS 35.000 $TIMES 2", AmountExpression.pretty("120000${PLUS}35000${TIMES}2"))
}
