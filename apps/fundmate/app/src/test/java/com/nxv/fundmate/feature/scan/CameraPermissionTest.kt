package com.nxv.fundmate.feature.scan

import android.Manifest.permission.CAMERA
import android.app.Application
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class CameraPermissionTest {
    @get:Rule val composeRule = createComposeRule()

    private val app = shadowOf(ApplicationProvider.getApplicationContext<Application>())
    private lateinit var permission: CameraPermission

    private fun show() {
        composeRule.setContent { permission = rememberCameraPermission() }
        composeRule.waitForIdle()
    }

    @Test fun allowedBefore_opensTheCameraAtOnce() {
        app.grantPermissions(CAMERA)
        show()
        assertTrue(permission.isGranted)
    }

    @Test fun ac64_refusedForGood_theButtonOpensTheSettingsPage() {
        show()
        assertFalse(permission.isGranted)

        composeRule.runOnIdle { permission.onAllow() }
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app.nextStartedActivity.action)
    }
}
