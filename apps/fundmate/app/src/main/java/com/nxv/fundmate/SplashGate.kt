package com.nxv.fundmate

/**
 * Decides how long the opening screen stays: until the first screen has its data, but never longer than
 * [maxMillis], so a slow database shows the app's own loading state instead of a frozen-looking screen.
 */
class SplashGate(private val maxMillis: Long, private val now: () -> Long) {
    private val startedAt = now()
    private var loaded = false

    val isClosed: Boolean get() = !loaded && now() - startedAt < maxMillis

    fun open() {
        loaded = true
    }
}
