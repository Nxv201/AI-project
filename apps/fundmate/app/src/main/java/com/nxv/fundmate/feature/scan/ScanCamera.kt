package com.nxv.fundmate.feature.scan

import android.content.Context
import android.util.Log
import android.util.Size
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.InitializationException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nxv.fundmate.core.qr.QrFrameAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.awaitCancellation

/**
 * Shows the back camera, and passes the QR codes it sees to [onText] from another thread. [onOpen] gets the camera, or
 * null when the phone can't open one.
 */
@Composable
internal fun ScanCamera(onOpen: (Camera?) -> Unit, onText: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnOpen by rememberUpdatedState(onOpen)
    val currentOnText by rememberUpdatedState(onText)
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    LaunchedEffect(context, lifecycleOwner) {
        val preview = Preview.Builder().build()
        preview.setSurfaceProvider { surfaceRequest = it }
        val analysis = ImageAnalysis.Builder().setResolutionSelector(AnalysisSize).build()
        analysis.setAnalyzer(Dispatchers.Default.asExecutor(), QrFrameAnalyzer { currentOnText(it) })

        val provider = cameraProvider(context)
        currentOnOpen(provider?.openBackCamera(lifecycleOwner, preview, analysis))
        try {
            awaitCancellation()
        } finally {
            provider?.unbindAll()
        }
    }
    surfaceRequest?.let {
        CameraXViewfinder(it, modifier, isTapToFocusEnabled = true, isPinchToZoomEnabled = true)
    }
}

private suspend fun cameraProvider(context: Context): ProcessCameraProvider? = try {
    ProcessCameraProvider.awaitInstance(context)
} catch (e: InitializationException) {
    Log.w(TAG, "No camera to use", e)
    null
}

private fun ProcessCameraProvider.openBackCamera(
    owner: LifecycleOwner,
    preview: Preview,
    analysis: ImageAnalysis
): Camera? = try {
    bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
} catch (e: IllegalArgumentException) {
    Log.w(TAG, "No back camera", e)
    null
}

private const val TAG = "ScanCamera"

/** 720p is enough for a code across a counter, and quick to read. CameraX by itself takes less than half of that. */
private val AnalysisSize = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
    .setResolutionStrategy(
        ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
    )
    .build()
