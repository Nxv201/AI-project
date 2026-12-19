package com.nxv.fundmate.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView

const val DRAW_MILLIS = 400

/** The system "remove animations" setting writes 0 to the animator duration scale. */
fun shouldAnimate(durationScale: Float): Boolean = durationScale > 0f

/** True when the user turned animations off in system settings. Previews and tests never reduce motion. */
@Composable
fun rememberReduceMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val resolver = LocalView.current.context.contentResolver
    return remember(resolver) {
        !shouldAnimate(Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))
    }
}

/**
 * 0 -> 1 the first time a chart is shown, to draw it gradually; always 1 when motion is reduced.
 * Saved state remembers that it has played, so scrolling the chart off and back on does not redraw it.
 */
@Composable
fun rememberDrawProgress(): Float {
    val reduce = rememberReduceMotion()
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (reduce || played) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce || played) progress.snapTo(1f) else progress.animateTo(1f, tween(DRAW_MILLIS))
        played = true
    }
    return progress.value
}

/** A light confirming vibration for a successful save; needs no permission. */
@Composable
fun rememberHapticConfirm(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return { haptic.performHapticFeedback(HapticFeedbackType.Confirm) }
}
