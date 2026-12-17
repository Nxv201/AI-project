package com.nxv.fundmate.core.data

import java.time.LocalDate
import javax.inject.Inject

/** Injected so tests can pin "today" and "this month". */
interface TimeProvider {
    fun today(): LocalDate

    fun nowMillis(): Long
}

class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun today(): LocalDate = LocalDate.now()

    override fun nowMillis(): Long = System.currentTimeMillis()
}
