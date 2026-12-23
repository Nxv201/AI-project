package com.nxv.fundmate.core.payment

/**
 * Names of the banks and wallets VietQR codes point to, by BIN, as people know them.
 * Source: https://api.vietqr.io/v2/banks, read on 23/12/2026.
 */
object BankDirectory {
    /** For example "Vietcombank"; null for a BIN that isn't listed here. */
    fun nameOf(bin: String): String? = names[bin]

    private val names = mapOf(
        "970415" to "VietinBank",
        "970436" to "Vietcombank",
        "970418" to "BIDV",
        "970405" to "Agribank",
        "970448" to "OCB",
        "970422" to "MB",
        "970407" to "Techcombank",
        "970416" to "ACB",
        "970432" to "VPBank",
        "970423" to "TPBank",
        "970403" to "Sacombank",
        "970437" to "HDBank",
        "970454" to "BVBank",
        "970429" to "SCB",
        "970441" to "VIB",
        "970443" to "SHB",
        "970431" to "Eximbank",
        "970426" to "MSB",
        "546034" to "Cake",
        "546035" to "Ubank",
        "963388" to "Timo",
        "970400" to "Saigonbank",
        "970409" to "Bac A Bank",
        "970412" to "PVcomBank",
        "970414" to "MBV",
        "970419" to "NCB",
        "970424" to "Shinhan Bank",
        "970425" to "ABBank",
        "970427" to "VietABank",
        "970428" to "Nam A Bank",
        "970430" to "PGBank",
        "970433" to "VietBank",
        "970434" to "Indovina Bank",
        "970438" to "BaoViet Bank",
        "970440" to "SeABank",
        "970444" to "CBBank",
        "970446" to "Co-opBank",
        "970449" to "LPBank",
        "970452" to "KienlongBank",
        "970457" to "Woori Bank",
        "422589" to "CIMB",
        "970406" to "Vikki Bank",
        "970408" to "GPBank",
        "970421" to "VRB",
        "970410" to "Standard Chartered",
        "970439" to "Public Bank",
        "970442" to "Hong Leong Bank",
        "970458" to "UOB",
        "458761" to "HSBC",
        "971025" to "MoMo",
        "971101" to "ZaloPay",
        "971005" to "Viettel Money",
        "971011" to "VNPT Money"
    )
}
