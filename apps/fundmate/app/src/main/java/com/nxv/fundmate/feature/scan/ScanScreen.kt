package com.nxv.fundmate.feature.scan

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.annotation.StringRes
import androidx.camera.core.Camera
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.RoundIconButton
import com.nxv.fundmate.core.designsystem.rememberHapticConfirm

/** [onCode] gets the text of a code to pay with, once; [onManual] is for a payment without one. */
@Composable
fun ScanRoute(
    onBack: () -> Unit,
    onCode: (String) -> Unit,
    onManual: () -> Unit,
    viewModel: ScanViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = rememberHapticConfirm()
    LaunchedEffect(uiState.code) {
        val code = uiState.code ?: return@LaunchedEffect
        haptic()
        onCode(code)
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { if (it != null) viewModel.onPicked(it) }
    val permission = rememberCameraPermission()
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    // The camera closes, and its light goes out, whenever another app covers this one.
    LifecycleStartEffect(Unit) {
        onStopOrDispose { torchOn = false }
    }
    ScanScreen(
        uiState = uiState,
        cameraAllowed = permission.isGranted,
        torchOn = torchOn.takeIf { camera?.cameraInfo?.hasFlashUnit() == true },
        actions = ScanActions(
            onBack = onBack,
            onTorchChange = {
                torchOn = it
                camera?.cameraControl?.enableTorch(it)
            },
            onAllowCamera = permission.onAllow,
            onPickPicture = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
            onManual = onManual
        )
    ) {
        ScanCamera(
            onOpen = {
                camera = it
                if (it == null) viewModel.onNoCamera()
            },
            onText = viewModel::onSeen,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** The buttons of the scan screen. */
internal data class ScanActions(
    val onBack: () -> Unit = {},
    val onTorchChange: (Boolean) -> Unit = {},
    val onAllowCamera: () -> Unit = {},
    val onPickPicture: () -> Unit = {},
    val onManual: () -> Unit = {}
)

/** Dark in both themes, so the camera's picture stands out. [torchOn] is null when there is no torch to switch. */
@Composable
internal fun ScanScreen(
    uiState: ScanUiState,
    cameraAllowed: Boolean,
    torchOn: Boolean?,
    actions: ScanActions,
    modifier: Modifier = Modifier,
    camera: @Composable () -> Unit
) = FundMateTheme(darkTheme = true) {
    Surface(modifier.fillMaxSize(), color = Color.Black, contentColor = MaterialTheme.colorScheme.onSurface) {
        if (cameraAllowed) camera()
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            ScanTopBar(torchOn, actions)
            ScanGuide(uiState, cameraAllowed, actions.onAllowCamera)
            Row(
                Modifier.fillMaxWidth().padding(ScreenMargin),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ScanButton(Icons.Rounded.PhotoLibrary, R.string.scan_pick_picture, actions.onPickPicture)
                ScanButton(Icons.Rounded.Edit, R.string.scan_manual, actions.onManual)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScanTopBar(torchOn: Boolean?, actions: ScanActions) {
    CenterAlignedTopAppBar(
        title = { Text(stringResource(R.string.scan_title), style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
            RoundIconButton(onClick = actions.onBack) { Icon(Icons.Filled.Close, stringResource(R.string.add_close)) }
        },
        actions = {
            if (torchOn != null) {
                RoundIconButton(onClick = { actions.onTorchChange(!torchOn) }) {
                    Icon(
                        if (torchOn) Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn,
                        stringResource(if (torchOn) R.string.scan_torch_off else R.string.scan_torch_on)
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        modifier = Modifier.background(Brush.verticalGradient(listOf(Shade, Color.Transparent)))
    )
}

/** Where to hold the code and what is going on, or why the camera is needed. Takes the room between the bars. */
@Composable
private fun ColumnScope.ScanGuide(uiState: ScanUiState, cameraAllowed: Boolean, onAllowCamera: () -> Unit) {
    val message = when {
        uiState.isReading -> R.string.scan_reading
        uiState.problem != null -> uiState.problem.textRes
        cameraAllowed -> R.string.scan_hint
        else -> R.string.scan_camera_needed
    }
    Column(
        modifier = Modifier.weight(1f).padding(horizontal = ScreenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)
    ) {
        if (cameraAllowed) {
            // Smaller when the screen is on its side.
            ScanFrame(
                Modifier.weight(1f, fill = false)
                    .sizeIn(maxWidth = FrameSize, maxHeight = FrameSize)
                    .aspectRatio(1f)
            )
        }
        Surface(color = Shade, contentColor = Color.White, shape = MaterialTheme.shapes.medium) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    stringResource(message),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                Text(
                    stringResource(R.string.scan_private),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }
        if (!cameraAllowed) {
            Button(onClick = onAllowCamera, shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.scan_allow_camera))
            }
        }
    }
}

private val ScanProblem.textRes: Int
    get() = when (this) {
        ScanProblem.NO_CODE -> R.string.qr_no_code
        ScanProblem.NOT_PAYMENT -> R.string.qr_not_payment
        ScanProblem.DAMAGED_CODE -> R.string.qr_damaged
        ScanProblem.CANNOT_OPEN -> R.string.qr_cannot_open
        ScanProblem.NO_CAMERA -> R.string.scan_no_camera
    }

/** Four round corners that show where to hold the code. */
@Composable
private fun ScanFrame(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Spacer(
        modifier.drawBehind {
            val round = FrameCorner.toPx()
            val end = round + FrameArm.toPx()
            val corner = Path().apply {
                moveTo(0f, end)
                lineTo(0f, round)
                arcTo(Rect(0f, 0f, 2 * round, 2 * round), 2 * QUARTER_TURN, QUARTER_TURN, forceMoveTo = false)
                lineTo(end, 0f)
            }
            val stroke = Stroke(FrameStroke.toPx(), cap = StrokeCap.Round)
            repeat(CORNERS) { rotate(it * QUARTER_TURN) { drawPath(corner, color, style = stroke) } }
        }
    )
}

@Composable
private fun RowScope.ScanButton(icon: ImageVector, @StringRes label: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier.weight(1f).heightIn(min = ButtonHeight)
    ) {
        Icon(icon, contentDescription = null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
    }
}

private val ScreenMargin = 24.dp
private val ButtonHeight = 52.dp
private val FrameSize = 260.dp
private val FrameCorner = 24.dp
private val FrameArm = 28.dp
private val FrameStroke = 4.dp
private const val CORNERS = 4
private const val QUARTER_TURN = 90f

/** Behind white text, which has to stay readable over whatever the camera shows. */
private val Shade = Color.Black.copy(alpha = 0.6f)

@Preview
@Composable
private fun ScanScreenPreview() =
    ScanScreen(ScanUiState(), cameraAllowed = true, torchOn = false, actions = ScanActions()) {}

@Preview
@Composable
private fun ScanScreenWithoutCameraPreview() =
    ScanScreen(ScanUiState(), cameraAllowed = false, torchOn = null, actions = ScanActions()) {}
