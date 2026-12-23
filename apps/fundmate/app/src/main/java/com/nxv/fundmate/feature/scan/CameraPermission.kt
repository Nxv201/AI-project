package com.nxv.fundmate.feature.scan

import android.Manifest.permission.CAMERA
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Whether the camera may be used, and what "Cho phép camera" does. */
internal data class CameraPermission(val isGranted: Boolean, val onAllow: () -> Unit)

/** Asks for the camera when the screen opens. After a "no", asking again is left to the button. */
@Composable
internal fun rememberCameraPermission(): CameraPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var isGranted by remember { mutableStateOf(context.mayUseCamera()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(RequestPermission()) { isGranted = it }
    LaunchedEffect(Unit) {
        if (!isGranted && !asked && !activity.canAskAgain()) {
            asked = true
            request.launch(CAMERA)
        }
    }
    // It may have been allowed on the settings page meanwhile.
    LifecycleResumeEffect(context) {
        isGranted = context.mayUseCamera()
        onPauseOrDispose {}
    }
    return CameraPermission(
        isGranted = isGranted,
        // After a second "no" Android refuses without asking, and only its settings page can change that.
        onAllow = { if (activity.canAskAgain()) request.launch(CAMERA) else context.openAppSettings() }
    )
}

private fun Context.mayUseCamera(): Boolean = checkSelfPermission(CAMERA) == PERMISSION_GRANTED

/** True between the first "no" and the second one. */
private fun Activity?.canAskAgain(): Boolean = this?.shouldShowRequestPermissionRationale(CAMERA) == true

private fun Context.openAppSettings() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
