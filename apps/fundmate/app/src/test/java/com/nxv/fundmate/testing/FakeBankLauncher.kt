package com.nxv.fundmate.testing

import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.BankLauncher

class FakeBankLauncher(private val apps: List<BankApp> = BankApp.entries) : BankLauncher {
    /** False when the app was removed after the form had listed it. */
    var canOpen = true
    var onOpen: () -> Unit = {}
    val opened = mutableListOf<Pair<BankApp, String?>>()

    override fun installed(): List<BankApp> = apps

    override fun open(app: BankApp, code: String?): Boolean {
        onOpen()
        opened += app to code
        return canOpen
    }
}
