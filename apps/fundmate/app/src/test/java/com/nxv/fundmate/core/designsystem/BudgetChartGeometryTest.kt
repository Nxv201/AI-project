package com.nxv.fundmate.core.designsystem

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BudgetChartGeometryTest {
    @Test fun pointsStartAtZero_andTheLimitLeavesHeadroom() {
        val geometry = BudgetChartGeometry.of(listOf(100L, 300L), days = 4, limit = 1_000L, projected = 600L)

        assertEquals(Offset(0f, 0f), geometry.actual.first())
        assertEquals(0.5f, geometry.actual.last().x, 0.0001f)
        assertEquals(300f / 1_100f, geometry.actual.last().y, 0.0001f)
        assertEquals(1_000f / 1_100f, geometry.limitY!!, 0.0001f)
        assertEquals(Offset(1f, 600f / 1_100f), geometry.projection)
    }

    @Test fun projectionAboveTheLimit_setsTheTop() {
        val geometry = BudgetChartGeometry.of(listOf(800L), days = 2, limit = 1_000L, projected = 1_600L)

        assertEquals(1_600f / 1_760f, geometry.projection!!.y, 0.0001f)
        assertEquals(1_000f / 1_760f, geometry.limitY!!, 0.0001f)
    }

    @Test fun noProjection_onceTheMonthIsOver_orBeforeItStarts() {
        assertNull(BudgetChartGeometry.of(listOf(1L, 2L), days = 2, limit = 10L, projected = 2L).projection)
        assertNull(BudgetChartGeometry.of(emptyList(), days = 2, limit = 10L, projected = null).projection)
    }

    @Test fun nothingSpent_noLimit_stillDraws() {
        val geometry = BudgetChartGeometry.of(listOf(0L), days = 30, limit = null, projected = 0L)

        assertNull(geometry.limitY)
        assertEquals(0f, geometry.actual.last().y)
    }
}
