/* SPDX-License-Identifier: Apache-2.0
 * Copyright 2019. Google LLC
 * Copyright 2026 Christmas Village TV contributors
 * Adapted from TrackerMapFragment.followSanta for an offline, north-up TV map. */
package com.google.android.apps.santatracker.tracker

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/** Follow a changing target. Fullscreen returns take two seconds, village pans are shorter. */
class JourneyReturn internal constructor(private val durationMs: Long = 2_000L) {
    private lateinit var from: JourneyProjection
    private var startMs = 0L
    private var longitude = 0.0
    internal var target: JourneyProjection? = null
        private set
    internal var finished = false
        private set

    internal fun frame(previous: JourneyProjection?, live: JourneyProjection, nowMs: Long): JourneyProjection {
        if (previous == null || finished) {
            finished = true
            return live
        }
        if (target == null) {
            from = previous
            startMs = nowMs
            longitude = from.lng
        }
        target = live
        // Keep the initial direction even when Santa flies across the opposite meridian.
        longitude = longitudeNear(live.lng, longitude)
        val t = (nowMs - startMs).toDouble() / durationMs
        if (t >= 1.0) {
            finished = true
            return live
        }
        if (t <= 0.0) return from

        // Ease the pan in and out. Pull back midway on long trips so a transoceanic
        // return at maximum zoom does not sweep thousands of pixels past the viewer.
        val pan = t * t * t * (10.0 + t * (6.0 * t - 15.0))
        val dx = longitude - from.lng
        val dy = live.lat - from.lat
        val span = maxOf(abs(dx) / 800.0, abs(dy) / 480.0)
        val logScale = ln(from.scale.toDouble()) * (1 - pan) + ln(live.scale.toDouble()) * pan
        val overview = if (span == 0.0) logScale else
            ln(maxOf(JourneyProjection.scaleFor(0.0, true).toDouble(), 1.0 / span))
        val pullback = sin(PI * t)
        val scale = exp(logScale - (logScale - overview).coerceAtLeast(0.0) * pullback * pullback)
        return JourneyProjection(from.lng + dx * pan, from.lat + dy * pan, scale.toFloat(),
            from.anchorX + (live.anchorX - from.anchorX) * pan.toFloat())
    }
}
