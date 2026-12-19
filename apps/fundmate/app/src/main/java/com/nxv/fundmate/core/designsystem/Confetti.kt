package com.nxv.fundmate.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val PARTICLE_COUNT = 36
private const val CONFETTI_MILLIS = 900
private const val FULL_CIRCLE = 6.2831855f
private const val MAX_DISTANCE = 140f
private const val MIN_DISTANCE = 40f
private const val GRAVITY = 60f
private const val MAX_RADIUS = 5f
private const val MIN_RADIUS = 2f
private val ConfettiPalette = listOf(CategoryOrange, CategoryBlue, CategoryPink, CategoryPurple, CategoryYellow)

/** One piece of confetti: flies out at [angle] by [distance] dp-ish units, then falls a little. */
data class Particle(val angle: Float, val distance: Float, val radius: Float, val color: Color)

/** Deterministic particles for [seed], so the burst is testable. */
fun confettiParticles(seed: Int, count: Int = PARTICLE_COUNT): List<Particle> {
    val random = Random(seed)
    return List(count) {
        Particle(
            angle = random.nextFloat() * FULL_CIRCLE,
            distance = MIN_DISTANCE + random.nextFloat() * (MAX_DISTANCE - MIN_DISTANCE),
            radius = MIN_RADIUS + random.nextFloat() * (MAX_RADIUS - MIN_RADIUS),
            color = ConfettiPalette[random.nextInt(ConfettiPalette.size)]
        )
    }
}

/** A one-shot burst (under a second) from the centre. Draws nothing when motion is reduced. */
@Composable
fun ConfettiBurst(seed: Int, modifier: Modifier = Modifier) {
    if (rememberReduceMotion()) return
    val particles = remember(seed) { confettiParticles(seed) }
    val progress = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(seed) {
        progress.animateTo(1f, tween(CONFETTI_MILLIS, easing = LinearEasing))
        done = true
    }
    if (done) return
    Canvas(modifier.fillMaxSize().clearAndSetSemantics {}) {
        val t = progress.value
        val density = this.density
        particles.forEach { p ->
            val d = p.distance * t * density
            val center = Offset(
                size.width / 2 + cos(p.angle) * d,
                size.height / 2 + sin(p.angle) * d + GRAVITY * t * t * density
            )
            drawCircle(p.color.copy(alpha = 1f - t), p.radius * density, center)
        }
    }
}
