package com.nxv.fundmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WalletBalanceTest {
    private fun balance(id: String, amount: Long, exclude: Boolean = false, archived: Boolean = false) =
        WalletBalance(Wallet(id, id, WalletType.OTHER, 0, excludeFromTotal = exclude, archived = archived), amount)

    /** AC19: a wallet marked "không tính vào tổng" is left out of "Tổng các ví". */
    @Test fun ac19_total_leavesOutExcludedAndArchivedWallets() {
        val total = WalletBalance.total(
            listOf(
                balance("cash", 1_000_000),
                balance("bank", -200_000),
                balance("momo", 500_000, exclude = true),
                balance("old", 300_000, archived = true)
            )
        )

        assertEquals(800_000L, total)
    }
}
