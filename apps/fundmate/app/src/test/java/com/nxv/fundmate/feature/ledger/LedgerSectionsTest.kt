package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.core.designsystem.groupedRowShape
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerSectionsTest {
    private val today = LocalDate.of(2026, 12, 17)

    private fun tx(id: String, type: TransactionType, amount: Long, date: LocalDate) = Transaction(
        id,
        type,
        amount,
        if (type ==
            TransactionType.EXPENSE
        ) {
            Category.FOOD
        } else {
            Category.SALARY
        },
        "",
        date,
        1
    )

    @Test fun groupByDay_keepsOrderAndNetsEachDay() {
        val items = listOf(
            tx("a", TransactionType.EXPENSE, 50_000, today),
            tx("b", TransactionType.INCOME, 200_000, today),
            tx("c", TransactionType.EXPENSE, 30_000, today.minusDays(1))
        )

        val days = groupByDay(items)

        assertEquals(listOf(today, today.minusDays(1)), days.map { it.date })
        assertEquals(listOf("a", "b"), days[0].items.map { it.id })
        assertEquals(150_000L, days[0].total)
        assertEquals(-30_000L, days[1].total)
    }

    @Test fun groupByDay_ofNothing_isEmpty() {
        assertEquals(emptyList<DayGroup>(), groupByDay(emptyList()))
    }

    @Test fun groupedRowShape_roundsOnlyTheOuterCorners() {
        val corner = 20.dp
        assertEquals(RoundedCornerShape(corner), groupedRowShape(0, 1))
        assertEquals(RoundedCornerShape(corner, corner, 0.dp, 0.dp), groupedRowShape(0, 3))
        assertEquals(RoundedCornerShape(0.dp), groupedRowShape(1, 3))
        assertEquals(RoundedCornerShape(0.dp, 0.dp, corner, corner), groupedRowShape(2, 3))
    }
}
