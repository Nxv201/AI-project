package com.nxv.fundmate.core.payment

import com.nxv.fundmate.core.model.PayeeAccount
import com.nxv.fundmate.core.payment.PaymentQr.Other
import com.nxv.fundmate.core.payment.PaymentQr.Reason
import com.nxv.fundmate.core.payment.PaymentQr.Transfer
import com.nxv.fundmate.core.payment.PaymentQr.Unreadable
import com.nxv.fundmate.core.payment.SampleCodes.code
import com.nxv.fundmate.core.payment.SampleCodes.field
import com.nxv.fundmate.core.payment.SampleCodes.napas
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentQrTest {
    private val vnd = field("53", "704")

    @Test fun ac55_transferWithAmountAndMemo() {
        assertEquals(
            Transfer(PayeeAccount("970403", "0011012345678"), name = null, amount = 180_000, "thanh toan don hang"),
            PaymentQr.parse(SampleCodes.TRANSFER_180K)
        )
    }

    @Test fun ac55_transferWithoutAmount() {
        assertEquals(
            Transfer(PayeeAccount("970403", "0011012345678"), name = null, amount = null, memo = null),
            PaymentQr.parse("  ${SampleCodes.TRANSFER_NO_AMOUNT}\n")
        )
    }

    @Test fun ac56_oneWrongCharacter_isRefused() {
        val code = SampleCodes.TRANSFER_180K
        // "6304" announces the checksum: without it the code looks unfinished.
        val announcement = code.length - 8..code.length - 5
        for (i in 6 until code.length) {
            val changed = code.replaceRange(i, i + 1, if (code[i] == '7') "1" else "7")
            val reason = if (i in announcement) Reason.CUT_SHORT else Reason.WRONG_CHECKSUM
            assertEquals("character $i", Unreadable(reason), PaymentQr.parse(changed))
        }
    }

    @Test fun ac56_codeCutShort_isRefused() {
        val code = SampleCodes.TRANSFER_180K
        for (length in 6 until code.length) {
            assertEquals("$length characters", Unreadable(Reason.CUT_SHORT), PaymentQr.parse(code.take(length)))
        }
    }

    @Test fun ac56_otherQrCodes_areNotPayments() {
        listOf("", "https://example.com/menu", "WIFI:T:WPA;S:Quan;P:12345678;;", "0123456789").forEach {
            assertEquals(it, Unreadable(Reason.NOT_PAYMENT), PaymentQr.parse(it))
        }
    }

    @Test fun ac56_randomText_neverThrows() {
        val random = Random(20261223)
        val characters = "0123456789ABCDEFQRz .đé\n"
        repeat(1_000) {
            val text = String(CharArray(random.nextInt(120)) { characters.random(random) })
            PaymentQr.parse(text)
            // With the right start and checksum, the fields themselves are what gets read.
            PaymentQr.parse(code(text))
            PaymentQr.parse(code(field("38", text.take(99)), field("62", text.takeLast(99))))
        }
    }

    @Test fun ac66_shopCode_keepsOnlyNameAndAmount() {
        assertEquals(Other("COM TAM CO BA", 45_000), PaymentQr.parse(SampleCodes.shop()))
    }

    @Test fun ac66_vnpayAndCardCodes_keepOnlyNameAndAmount() {
        val vnpayField = field("26", field("00", "A000000775") + field("01", "0101234567"))
        val vnpay = code(vnpayField, vnd, field("59", "TAP HOA HA"))
        assertEquals(Other("TAP HOA HA", null), PaymentQr.parse(vnpay))

        val card = code(napas(number = "9704000000000000", service = "QRIBFTTC"), vnd, field("54", "20000"))
        assertEquals(Other(null, 20_000), PaymentQr.parse(card))
    }

    @Test fun amount_isWholeDongOnly() {
        fun amountOf(text: String, currency: String = "704") =
            (PaymentQr.parse(code(napas(), field("53", currency), field("54", text))) as Transfer).amount

        assertEquals(180_000L, amountOf("180000.00"))
        assertEquals(999_999_999_999, amountOf("999999999999"))
        listOf("0", "180000.50", "1000000000000", "abc", "-5", "").forEach { assertNull(it, amountOf(it)) }
        // 100 baht are not 100đ.
        assertNull(amountOf("100", currency = "764"))
    }

    @Test fun nameWithAccents_isReadWhetherLengthsCountCharactersOrBytes() {
        val name = "Cơm tấm Cô Ba"
        val byCharacters = code(napas(), vnd, field("59", name), field("62", field("08", "tiền cơm")))
        val inBytes = "59" + name.encodeToByteArray().size + name
        val byBytes = code(napas(), vnd, inBytes)

        val expected = Transfer(PayeeAccount("970422", "0000000000"), name, amount = null, "tiền cơm")
        assertEquals(expected, PaymentQr.parse(byCharacters))
        assertEquals(expected.copy(memo = null), PaymentQr.parse(byBytes))
    }

    @Test fun accountWithLetters_isKept_andBrokenAccountIsNotShown() {
        val virtual = PaymentQr.parse(code(napas(number = "VQRQ0001ABCD"), vnd)) as Transfer
        assertEquals("VQRQ0001ABCD", virtual.account.number)

        listOf(napas(bin = "97042"), napas(number = ""), napas(number = "12&34")).forEach {
            assertEquals(Other(null, null), PaymentQr.parse(code(it, vnd)))
        }
    }

    /** The expected codes were worked out by another program, checksum included. */
    @Test fun ac57_amountIsWrittenIntoTheCode() {
        val stall = PaymentQr.withAmount(SampleCodes.TRANSFER_NO_AMOUNT, 180_000)
        val bill = PaymentQr.withAmount(SampleCodes.TRANSFER_180K, 95_000)

        val account = "00020101021238570010A00000072701270006970403011300110123456780208QRIBFTTA"
        assertEquals(account + "530370454061800005802VN63049E5B", stall)
        assertEquals(account + "53037045405950005802VN62340107NPS68690819thanh toan don hang6304B774", bill)
    }

    @Test fun ac57_sameAmount_leavesTheCodeAsItIs() {
        val code = SampleCodes.TRANSFER_180K
        assertEquals(code, PaymentQr.withAmount(" $code\n", 180_000))
    }

    @Test fun ac57_onlyAccountTransfersAreRewritten() {
        val card = code(napas(number = "9704000000000000", service = "QRIBFTTC"), vnd)
        listOf(SampleCodes.shop(), card, "https://example.com/menu", SampleCodes.TRANSFER_180K.dropLast(1)).forEach {
            assertNull(it, PaymentQr.withAmount(it, 50_000))
        }
    }

    @Test fun ac57_nameAndMemoStay_howeverTheirLengthsAreCounted() {
        val name = "QUÁN CÔ BA"
        val memo = field("62", field("08", "com trua"))
        val byCharacters = code(napas(), vnd, field("58", "VN"), field("59", name), memo)
        val byBytes = code(napas(), field("58", "VN"), "59" + name.encodeToByteArray().size + name, memo)

        listOf(byCharacters, byBytes).forEach {
            val before = PaymentQr.parse(it) as Transfer
            val after = PaymentQr.withAmount(it, 1_250_000)
            assertEquals(before.copy(amount = 1_250_000), PaymentQr.parse(checkNotNull(after)))
            assertEquals(name, before.name)
        }
    }

    @Test fun ac60_payeeKey_staysTheSame_whateverTheAmount() {
        fun keyOf(code: String) = (PaymentQr.parse(code) as PaymentQr.Payable).payeeKey

        assertEquals("970403:0011012345678", keyOf(SampleCodes.TRANSFER_180K))
        assertEquals("970403:0011012345678", keyOf(SampleCodes.TRANSFER_NO_AMOUNT))
        assertEquals("name:COM TAM CO BA", keyOf(SampleCodes.shop("COM TAM CO BA", "45000")))
        assertNull(keyOf(code(napas(service = "QRPUSH"), vnd)))
    }

    @Test fun lowerCaseChecksum_isAccepted() {
        val code = SampleCodes.TRANSFER_180K
        assertEquals(PaymentQr.parse(code), PaymentQr.parse(code.dropLast(4) + code.takeLast(4).lowercase()))
    }
}
