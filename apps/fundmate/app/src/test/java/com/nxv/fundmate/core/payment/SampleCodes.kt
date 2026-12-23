package com.nxv.fundmate.core.payment

/** Payment codes for tests. The account numbers are made up. */
object SampleCodes {
    /** VietQR to Sacombank, 180.000đ, with a bill number and the memo "thanh toan don hang". */
    const val TRANSFER_180K = "00020101021238570010A00000072701270006970403011300110123456780208QRIBFTTA" +
        "530370454061800005802VN62340107NPS68690819thanh toan don hang63042E2E"

    /** The same account without an amount, a name or a memo, like the code a stall sticks on the wall. */
    const val TRANSFER_NO_AMOUNT =
        "00020101021138570010A00000072701270006970403011300110123456780208QRIBFTTA53037045802VN63049E6F"

    fun field(tag: String, value: String): String = tag + value.length.toString().padStart(2, '0') + value

    /** A code made of [fields], with the start and the checksum every payment code has. */
    fun code(vararg fields: String): String {
        val body = "000201" + fields.joinToString("") + "6304"
        return body + crc16(body)
    }

    /** The NAPAS field of a VietQR code; [service] is `QRIBFTTA` for an account, `QRPUSH` for a shop. */
    fun napas(bin: String = "970422", number: String = "0000000000", service: String = "QRIBFTTA"): String = field(
        "38",
        field("00", "A000000727") + field("01", field("00", bin) + field("01", number)) + field("02", service)
    )

    /** A shop's code that bank apps can pay but that holds no account number to show. */
    fun shop(name: String = "COM TAM CO BA", amount: String = "45000"): String = code(
        napas(service = "QRPUSH"),
        field("53", "704"),
        field("54", amount),
        field("58", "VN"),
        field("59", name)
    )
}
