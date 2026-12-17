package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.TimeProvider
import java.time.LocalDate

class FakeTimeProvider(var today: LocalDate = LocalDate.of(2026, 12, 17), var now: Long = 1_000L) : TimeProvider {
    override fun today(): LocalDate = today

    override fun nowMillis(): Long = now++
}
