package com.nxv.fundmate.core.payment

import org.junit.Assert.assertEquals
import org.junit.Test

class Crc16Test {
    @Test fun matchesTheStandardCheckValue() {
        assertEquals("29B1", crc16("123456789"))
    }

    @Test fun matchesTheChecksumsInsideRealCodes() {
        listOf(SampleCodes.TRANSFER_180K, SampleCodes.TRANSFER_NO_AMOUNT).forEach {
            assertEquals(it.takeLast(4), crc16(it.dropLast(4)))
        }
    }

    @Test fun keepsLeadingZeros() {
        // The first text of this kind whose checksum starts with 0, so a lost zero would show.
        val text = generateSequence(0) { it + 1 }.map { "code $it" }.first { crc16(it).startsWith("0") }
        assertEquals(4, crc16(text).length)
    }
}
