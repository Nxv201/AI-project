package com.nxv.fundmate.core.designsystem

import androidx.compose.ui.graphics.Color
import com.nxv.fundmate.core.model.WalletType

private val CashGradient = listOf(Color(0xFF166534), Color(0xFF15803D))
private val BankGradient = listOf(Color(0xFF1E40AF), Color(0xFF1D4ED8))
private val EWalletGradient = listOf(Color(0xFF6D28D9), Color(0xFF7C3AED))
private val OtherGradient = listOf(Color(0xFF334155), Color(0xFF475569))
private val CreditCardGradient = listOf(Color(0xFF9F1239), Color(0xFFBE123C))

/**
 * Two-stop gradient of a wallet card, by [WalletType]. Every stop keeps white text above 4.5:1, so the same colours
 * serve both themes.
 */
fun walletGradient(type: WalletType): List<Color> = when (type) {
    WalletType.CASH -> CashGradient
    WalletType.BANK -> BankGradient
    WalletType.E_WALLET -> EWalletGradient
    WalletType.OTHER -> OtherGradient
    WalletType.CREDIT_CARD -> CreditCardGradient
}
