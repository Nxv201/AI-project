package com.nxv.fundmate.core.payment

/**
 * Bank apps that can be opened to pay a scanned code. An app is added once it has been seen on a real phone to open
 * with the transfer filled in. Its package must be in AndroidManifest.xml too, or Android says it isn't installed.
 */
enum class BankApp(val label: String, val packageName: String, val scheme: String) {
    /** Tried on 23/12/2026. */
    MB("MB", "com.mbmobile", "mbbank")
}

/** Opens bank apps. They only get the transfer to show: the person checks and confirms it there. */
interface BankLauncher {
    /** The bank apps on this phone. */
    fun installed(): List<BankApp>

    /**
     * Opens [app] with the transfer in [code] filled in, or on its first screen when [code] is null or the app
     * doesn't take it. False when the app can't be opened at all.
     */
    fun open(app: BankApp, code: String?): Boolean
}
