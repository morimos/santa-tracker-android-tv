// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

/** Everything follows the playback clock, including the leader and the two curtains. */
internal object CinemaPremiereTiming {
    private fun ease(ms: Long, from: Long, to: Long): Float {
        val t = (ms - from).coerceIn(0L, to - from).toFloat() / (to - from)
        return t * t * (3f - 2f * t)
    }

    fun title(ms: Long) = 1f - ease(ms, 850, 1100)
    fun opening(ms: Long) = ease(ms, 1100, 2050)
    fun leaderMs(ms: Long) = (ms - 1700L).coerceIn(0L, 2999L)
    fun iris(ms: Long) = ease(ms, 4700, 5000)
    fun closing(ms: Long) = 1f - ease(ms, 0, 950)
    fun greeting(ms: Long) = ease(ms, 950, 1250) * (1f - ease(ms, 3680, 4000))

    // Let the incoming image cover the old one before fading the exposed margins.
    // This also clears the edges when switching between landscape and square images.
    fun incoming(ms: Long) = ease(ms, 0, 650)
    fun outgoing(ms: Long) = 1f - ease(ms, 300, 650)
}
