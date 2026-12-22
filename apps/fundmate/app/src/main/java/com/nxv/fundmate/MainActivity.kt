package com.nxv.fundmate

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.navigation.FundMateApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val gate = SplashGate(SPLASH_MIN_MILLIS, SPLASH_MAX_MILLIS, SystemClock::uptimeMillis)
        // Only a fresh start waits: a restored activity (rotation, for example) may also be on another tab, which
        // never reports that the ledger has loaded.
        val freshStart = savedInstanceState == null
        splashScreen.setKeepOnScreenCondition { freshStart && gate.isClosed }
        splashScreen.fadeOutOnExit()
        setContent {
            FundMateTheme {
                FundMateApp(onFirstScreenLoaded = gate::open)
            }
        }
    }

    private fun SplashScreen.fadeOutOnExit() = setOnExitAnimationListener { splash ->
        splash.view.animate().alpha(0f).setDuration(SPLASH_FADE_MILLIS).withEndAction(splash::remove)
    }

    private companion object {
        const val SPLASH_MIN_MILLIS = 1_000L
        const val SPLASH_MAX_MILLIS = 1_500L
        const val SPLASH_FADE_MILLIS = 150L
    }
}
