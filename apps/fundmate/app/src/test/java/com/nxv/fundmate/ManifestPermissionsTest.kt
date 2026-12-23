package com.nxv.fundmate

import android.Manifest.permission.CAMERA
import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManifestPermissionsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** The manifest the app is built with, so a library that asks for the Internet doesn't get in unnoticed. */
    @Test fun ac67_onlyTheCameraAndNotificationsAreAskedFor() {
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = packageInfo.requestedPermissions.orEmpty().filter { it.startsWith("android.permission.") }
        assertEquals(setOf(CAMERA, POST_NOTIFICATIONS), permissions.toSet())
    }
}
