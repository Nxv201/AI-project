package com.nxv.fundmate.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class VndFormatterTest {
    @Test fun zero() = assertEquals("0đ", VndFormatter.format(0))

    @Test fun thousands() = assertEquals("50.000đ", VndFormatter.format(50_000))

    @Test fun millions() = assertEquals("1.234.567đ", VndFormatter.format(1_234_567))

    @Test fun negative() = assertEquals("\u221250.000đ", VndFormatter.format(-50_000))

    @Test fun maxAmount() = assertEquals("999.999.999.999đ", VndFormatter.format(999_999_999_999))

    @Test fun minLongDoesNotCrash() = assertEquals(
        "\u22129.223.372.036.854.775.808đ",
        VndFormatter.format(Long.MIN_VALUE)
    )
}
