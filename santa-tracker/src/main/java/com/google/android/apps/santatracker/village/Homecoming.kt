// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.time.Instant

/** Only a viewer following the flight gets a timed finale. A visit from the clock is untimed. */
internal class Homecoming(startedAt: Long? = null) {
    var startedAt = startedAt
        private set
    val automatic get() = startedAt != null

    // Use real elapsed time even when the preview clock stops exactly at landing.
    fun progress(now: Long, animate: Boolean): Float {
        val start = startedAt ?: return 1f
        return if (animate) ((now - start) / 3_000f).coerceIn(0f, 1f) else 1f
    }

    fun stay() { startedAt = null }

    fun shouldClose(clock: VillageCountdown, departure: Instant, now: Long): Boolean {
        if (!clock.reviewAvailable || clock.departure != departure) return true
        val start = startedAt ?: return false
        return now < start || now - start >= 13_000L
    }
}
