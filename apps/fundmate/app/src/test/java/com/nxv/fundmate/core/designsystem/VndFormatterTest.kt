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

    @Test fun shortBelowAMillionIsTheFullAmount() = assertEquals("850.000đ", VndFormatter.short(850_000))

    @Test fun shortMillionsKeepTwoDecimals() = assertEquals("2,61 tr", VndFormatter.short(2_610_000))

    @Test fun shortRoundsHalfUpAndDropsZeros() {
        assertEquals("1,24 tr", VndFormatter.short(1_235_000))
        assertEquals("15 tr", VndFormatter.short(15_000_000))
    }

    @Test fun shortBillions() = assertEquals("1,5 tỷ", VndFormatter.short(1_500_000_000))

    @Test fun shortNegative() = assertEquals("\u22122,5 tr", VndFormatter.short(-2_500_000))
}
