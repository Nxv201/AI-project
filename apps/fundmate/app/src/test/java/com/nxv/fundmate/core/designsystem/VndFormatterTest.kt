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

    @Test fun compactBelowAThousandIsTheFullAmount() = assertEquals("500đ", VndFormatter.compact(500))

    @Test fun compactThousands() {
        assertEquals("250k", VndFormatter.compact(250_000))
        assertEquals("945k", VndFormatter.compact(945_000))
        assertEquals("1,5k", VndFormatter.compact(1_500))
    }

    @Test fun compactMillionsKeepAboutThreeDigits() {
        assertEquals("1,53tr", VndFormatter.compact(1_530_000))
        assertEquals("7,19tr", VndFormatter.compact(7_190_000))
        assertEquals("11,3tr", VndFormatter.compact(11_250_000))
        assertEquals("15tr", VndFormatter.compact(15_000_000))
        assertEquals("125tr", VndFormatter.compact(125_400_000))
    }

    @Test fun compactRoundsUpIntoTheNextUnit() {
        assertEquals("1tr", VndFormatter.compact(999_600))
        assertEquals("1tỷ", VndFormatter.compact(999_700_000))
    }

    @Test fun compactBillionsAndNegative() {
        assertEquals("1,2tỷ", VndFormatter.compact(1_200_000_000))
        assertEquals("\u22122,5tr", VndFormatter.compact(-2_500_000))
    }

    @Test fun shortNegative() = assertEquals("\u22122,5 tr", VndFormatter.short(-2_500_000))
}
