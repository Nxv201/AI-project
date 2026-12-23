package com.nxv.fundmate.core.payment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmvTlvTest {
    @Test fun splitsFieldsByTheirLengths() {
        assertEquals(mapOf("00" to "01", "54" to "", "59" to "TAP HOA"), parseTlv("0002015400" + "5907TAP HOA"))
    }

    @Test fun lengthsThatDontAddUp_giveNull() {
        listOf("", "00", "0002", "00020", "000301", "0002011", "00-1", "ab02xy", "00+101").forEach {
            assertNull(it, parseTlv(it))
        }
    }
}
