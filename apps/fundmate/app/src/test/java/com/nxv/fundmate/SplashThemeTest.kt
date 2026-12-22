package com.nxv.fundmate

import android.content.Context
import android.content.res.Resources
import android.graphics.drawable.AnimatedVectorDrawable
import android.util.TypedValue
import androidx.core.splashscreen.R as SplashR
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class SplashThemeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun theme(style: Int): Resources.Theme = context.resources.newTheme().apply { applyStyle(style, true) }

    private fun Resources.Theme.value(attribute: Int): TypedValue =
        TypedValue().also { assertTrue(resolveAttribute(attribute, it, true)) }

    @Test
    fun `opening theme hands over to the app theme`() {
        val post = theme(R.style.Theme_FundMate_Starting).value(SplashR.attr.postSplashScreenTheme)
        assertEquals(R.style.Theme_FundMate, post.resourceId)
    }

    @Test
    fun `status bar icons are light on the opening screen and dark on the light ledger`() {
        assertEquals(0, theme(R.style.Theme_FundMate_Starting).value(android.R.attr.windowLightStatusBar).data)
        assertNotEquals(0, theme(R.style.Theme_FundMate).value(android.R.attr.windowLightStatusBar).data)
    }

    @Test
    @Config(qualifiers = "night")
    fun `status bar icons stay light on the dark ledger`() {
        assertEquals(0, theme(R.style.Theme_FundMate).value(android.R.attr.windowLightStatusBar).data)
    }

    @Test
    fun `android 12 and later animate the wallet and show the app name`() {
        val starting = theme(R.style.Theme_FundMate_Starting)
        val icon = starting.value(android.R.attr.windowSplashScreenAnimatedIcon).resourceId
        assertTrue(context.resources.getDrawable(icon, starting) is AnimatedVectorDrawable)
        val branding = starting.value(android.R.attr.windowSplashScreenBrandingImage).resourceId
        assertEquals(R.drawable.splash_branding, branding)
    }
}
