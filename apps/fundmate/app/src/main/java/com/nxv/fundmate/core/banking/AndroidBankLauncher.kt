package com.nxv.fundmate.core.banking

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.BankLauncher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Calls the bank app itself: nothing goes through a website, and FundMate needs no Internet permission. */
class AndroidBankLauncher @Inject constructor(@ApplicationContext private val context: Context) : BankLauncher {
    override fun installed(): List<BankApp> = BankApp.entries.filter { homeIntent(it) != null }

    override fun open(app: BankApp, code: String?): Boolean =
        listOfNotNull(code?.let { transferIntent(app, it) }, homeIntent(app)).any(::start)

    private fun homeIntent(app: BankApp): Intent? = context.packageManager.getLaunchIntentForPackage(app.packageName)

    /** The link chat apps open bank apps with; [code] is the whole VietQR text. */
    private fun transferIntent(app: BankApp, code: String): Intent {
        val link = Uri.Builder().scheme(app.scheme).authority("applink")
            .appendQueryParameter("targetPage", "QRPay")
            .appendQueryParameter("qrContent", code)
            .build()
        return Intent(Intent.ACTION_VIEW, link)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            // Any app can say it opens these links. Only the bank's own may get this one.
            .setPackage(app.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Cannot open ${intent.`package`}", e)
        false
    }

    private companion object {
        const val TAG = "BankLauncher"
    }
}
