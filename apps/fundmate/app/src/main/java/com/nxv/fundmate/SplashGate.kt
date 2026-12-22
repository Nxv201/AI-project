package com.nxv.fundmate

/**
 * Decides how long the opening screen stays: at least [minMillis], so it can be seen on a fast phone, then until the
 * first screen has its data, but never longer than [maxMillis], so a slow database shows the app's own loading state
 * instead of a frozen-looking screen.
 */
class SplashGate(private val minMillis: Long, private val maxMillis: Long, private val now: () -> Long) {
    private val startedAt = now()
    private var loaded = false

    val isClosed: Boolean get() = now() - startedAt < if (loaded) minMillis else maxMillis

    fun open() {
        loaded = true
    }
}
