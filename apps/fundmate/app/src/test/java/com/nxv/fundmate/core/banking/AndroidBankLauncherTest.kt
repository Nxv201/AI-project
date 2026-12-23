package com.nxv.fundmate.core.banking

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.PaymentQr
import com.nxv.fundmate.core.payment.SampleCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class AndroidBankLauncherTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val launcher = AndroidBankLauncher(context)

    /** As on a phone, starting an app that isn't there fails. */
    @Before fun checkActivities() = shadowOf(context).checkActivities(true)

    private fun install(app: BankApp, takesLinks: Boolean = true) {
        val screen = ComponentName(app.packageName, "MainActivity")
        val home = IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        val links = IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addDataScheme(app.scheme)
        }
        with(shadowOf(context.packageManager)) {
            addActivityIfNotPresent(screen)
            addIntentFilterForActivity(screen, home)
            if (takesLinks) addIntentFilterForActivity(screen, links)
        }
    }

    @Test fun ac97_theCodeGoesStraightToTheBankApp() {
        install(BankApp.MB)
        val code = checkNotNull(PaymentQr.withAmount(SampleCodes.TRANSFER_180K, 95_000))

        assertTrue(launcher.open(BankApp.MB, code))

        val intent = shadowOf(context).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("com.mbmobile", intent.`package`)
        val link = checkNotNull(intent.data)
        assertEquals("mbbank://applink", "${link.scheme}://${link.authority}")
        assertEquals("QRPay", link.getQueryParameter("targetPage"))
        assertEquals(code, link.getQueryParameter("qrContent"))
        // Spaces the way a browser writes them: not every app reads "+" as a space.
        assertTrue(link.toString().endsWith("thanh%20toan%20don%20hang6304B774"))
    }

    @Test fun ac97_withoutACode_orWhenTheLinkIsNotTaken_theAppOpensOnItsFirstScreen() {
        install(BankApp.MB, takesLinks = false)

        listOf(null, SampleCodes.TRANSFER_180K).forEach { code ->
            assertTrue(launcher.open(BankApp.MB, code))
            with(shadowOf(context).nextStartedActivity) {
                assertEquals(Intent.ACTION_MAIN, action)
                assertEquals("com.mbmobile", component?.packageName)
            }
        }
    }

    @Test fun ac77_anAppThatIsNotInstalled_isNotOffered_andOpensNothing() {
        assertEquals(emptyList<BankApp>(), launcher.installed())
        assertFalse(launcher.open(BankApp.MB, SampleCodes.TRANSFER_180K))
        assertNull(shadowOf(context).nextStartedActivity)

        install(BankApp.MB)
        assertEquals(listOf(BankApp.MB), launcher.installed())
    }
}
