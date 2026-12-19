package com.nxv.fundmate.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView

const val COUNT_UP_MILLIS = 600
const val DRAW_MILLIS = 700

/** The system "remove animations" setting writes 0 to the animator duration scale. */
fun shouldAnimate(durationScale: Float): Boolean = durationScale > 0f

/** Value [progress] (0..1) of the way from [from] to [to]; exactly [to] at the end, with no rounding drift. */
fun countUpValue(from: Long, to: Long, progress: Float): Long = when {
    progress >= 1f -> to
    progress <= 0f -> from
    else -> from + ((to - from).toDouble() * progress).toLong()
}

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
 * [target] counted up from the previous value (0 the first time) over ~600ms;
 * [target] at once when motion is reduced.
 */
@Composable
fun rememberCountUp(target: Long): Long {
    val reduce = rememberReduceMotion()
    var shown by remember { mutableLongStateOf(if (reduce) target else 0L) }
    LaunchedEffect(target, reduce) {
        if (reduce) {
            shown = target
        } else {
            val from = shown
            Animatable(0f).animateTo(1f, tween(COUNT_UP_MILLIS, easing = LinearEasing)) {
                shown = countUpValue(from, target, value)
            }
            shown = target
        }
    }
    return shown
}

/** 0 -> 1 once when the screen opens, to draw charts gradually; always 1 when motion is reduced. */
@Composable
fun rememberDrawProgress(): Float {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) progress.snapTo(1f) else progress.animateTo(1f, tween(DRAW_MILLIS))
    }
    return progress.value
}

/** A light confirming vibration for a successful save; needs no permission. */
@Composable
fun rememberHapticConfirm(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return { haptic.performHapticFeedback(HapticFeedbackType.Confirm) }
}
