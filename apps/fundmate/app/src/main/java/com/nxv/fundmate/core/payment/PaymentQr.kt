package com.nxv.fundmate.core.payment

import com.nxv.fundmate.core.model.PayeeAccount

/** What the text of a QR code says about a payment. */
sealed interface PaymentQr {

    /** A code to pay with: the add form can start from it. [name] and [amount] are null when the code has none. */
    sealed interface Payable : PaymentQr {
        val name: String?
        val amount: Long?

        /** The same every time this payee is paid, to recognise them by. Null when the code doesn't say who it is. */
        val payeeKey: String?
    }

    /** VietQR transfer to a bank account. [memo] is the transfer text the payee asks for. */
    data class Transfer(
        val account: PayeeAccount,
        override val name: String?,
        override val amount: Long?,
        val memo: String?
    ) : Payable {
        override val payeeKey get() = "${account.bin}:${account.number}"
    }

    /**
     * Any other payment code: a shop's (`QRPUSH`), VNPAY-QR, a transfer to a card. What it holds is not a bank account
     * to show, and card numbers must not be kept, so only the name and the amount are read.
     */
    data class Other(override val name: String?, override val amount: Long?) : Payable {
        override val payeeKey get() = name?.let { "name:$it" }
    }

    data class Unreadable(val reason: Reason) : PaymentQr

    enum class Reason { NOT_PAYMENT, CUT_SHORT, WRONG_CHECKSUM }

    companion object {
        /** Reads [code] on the phone, without looking anything up. Never throws, whatever the QR code says. */
        fun parse(code: String): PaymentQr {
            val text = code.trim()
            return when {
                !text.startsWith(START) -> Unreadable(Reason.NOT_PAYMENT)

                !END.containsMatchIn(text) -> Unreadable(Reason.CUT_SHORT)

                // Paying the wrong account is the worst that can happen, so a code that fails the check is never used.
                !hasRightChecksum(text) -> Unreadable(Reason.WRONG_CHECKSUM)

                else -> fieldsOf(text)?.let(::payable) ?: Unreadable(Reason.CUT_SHORT)
            }
        }

        /**
         * The text of a [Transfer] code that asks for [amount]. It stays as it is when it already does, so the payee
         * can match the payment to a bill. Null for any other code: those are not ours to change.
         */
        fun withAmount(code: String, amount: Long): String? {
            val text = code.trim()
            val transfer = parse(text) as? Transfer ?: return null
            return if (transfer.amount == amount) text else fieldsOf(text)?.askingFor(amount)
        }
    }
}

private const val START = "000201"
private const val CHECKSUM_LENGTH = 4
private const val CHECKSUM_HEADER = "6304"
private val END = Regex("$CHECKSUM_HEADER[0-9A-Fa-f]{$CHECKSUM_LENGTH}$")

private const val USE_FIELD = "01"
private const val NAPAS_FIELD = "38"
private const val CURRENCY_FIELD = "53"
private const val AMOUNT_FIELD = "54"
private const val NAME_FIELD = "59"
private const val EXTRA_FIELD = "62"
private const val CHECKSUM_FIELD = "63"

private const val NAPAS_ID = "A000000727"
private const val TO_ACCOUNT = "QRIBFTTA"
private const val VND = "704"
private const val SINGLE_USE = "12"
private val BIN = Regex("[0-9]{6}")
private val ACCOUNT_NUMBER = Regex("[0-9A-Za-z]+")
private val WHOLE_DONG = Regex("""([0-9]{1,12})(\.0*)?""")

private fun hasRightChecksum(text: String): Boolean =
    crc16(text.dropLast(CHECKSUM_LENGTH)).equals(text.takeLast(CHECKSUM_LENGTH), ignoreCase = true)

/** Fields of a code or of one of its values; [decode] turns a raw value into text. */
private class Fields(private val raw: Map<String, String>, private val decode: (String) -> String) {
    operator fun get(tag: String): String? = raw[tag]?.let(decode)?.trim()?.ifEmpty { null }

    fun inside(tag: String): Fields? = raw[tag]?.let(::parseTlv)?.let { Fields(it, decode) }

    /** A code with these fields that asks for [amount], once. The other fields keep their values and order. */
    fun askingFor(amount: Long): String {
        val others = raw + (USE_FIELD to SINGLE_USE) - listOf(CURRENCY_FIELD, AMOUNT_FIELD, CHECKSUM_FIELD)
        val (before, after) = others.toList().partition { (tag, _) -> tag < CURRENCY_FIELD }
        val fields = before + listOf(CURRENCY_FIELD to VND, AMOUNT_FIELD to amount.toString()) + after
        val text = decode(fields.joinToString("") { (tag, value) -> tlv(tag, value) }) + CHECKSUM_HEADER
        return text + crc16(text)
    }
}

/**
 * Lengths should count characters, but some code makers count UTF-8 bytes, which differs once a name has accents.
 * Reading those as one character per byte lets the same parser handle both.
 */
private fun fieldsOf(text: String): Fields? {
    val bytes = text.encodeToByteArray().toString(Charsets.ISO_8859_1)
    return readFields(text) { it }
        ?: readFields(bytes) { it.toByteArray(Charsets.ISO_8859_1).decodeToString() }
}

private fun readFields(text: String, decode: (String) -> String): Fields? =
    parseTlv(text)?.takeIf { CHECKSUM_FIELD in it }?.let { Fields(it, decode) }

private fun payable(code: Fields): PaymentQr.Payable {
    val name = code[NAME_FIELD]
    val amount = code[AMOUNT_FIELD]?.takeIf { code[CURRENCY_FIELD] == VND }?.let(::wholeDong)
    val account = code.inside(NAPAS_FIELD)?.let(::accountIn)
    return if (account != null) {
        PaymentQr.Transfer(account, name, amount, memo = code.inside(EXTRA_FIELD)?.get("08"))
    } else {
        PaymentQr.Other(name, amount)
    }
}

/** The account in the NAPAS field, or null when the code isn't a plain transfer to a bank account. */
private fun accountIn(napas: Fields): PayeeAccount? {
    val isTransfer = napas["00"] == NAPAS_ID && napas["02"] == TO_ACCOUNT
    val target = napas.inside("01").takeIf { isTransfer }
    val bin = target?.get("00")?.takeIf(BIN::matches)
    val number = target?.get("01")?.takeIf(ACCOUNT_NUMBER::matches)
    return if (bin != null && number != null) PayeeAccount(bin, number) else null
}

/** "180000" or "180000.00" in đồng. Zero, parts of a đồng and sums too long for the form count as no amount. */
private fun wholeDong(text: String): Long? =
    WHOLE_DONG.matchEntire(text)?.groupValues?.get(1)?.toLong()?.takeIf { it > 0 }
