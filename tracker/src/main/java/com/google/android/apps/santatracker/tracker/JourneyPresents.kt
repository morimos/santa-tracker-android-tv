/* SPDX-License-Identifier: Apache-2.0
 * Adapted from Google Santa Tracker Android's PresentMarker.kt and SantaMarker.kt,
 * Copyright 2019 Google LLC. Use screen-space arcs and elapsed time on TV. */
package com.google.android.apps.santatracker.tracker

import kotlin.math.roundToInt

/**
 * One reusable sample, read immediately by the map renderer. Derive each parcel from uptime
 * so a dropped frame or a long pause never queues deliveries or affects the real gift count.
 */
internal class JourneyPresents {
    companion object {
        private const val INTERVAL_MS = 1450
        private const val FLIGHT_MS = 3600
        const val SLOTS = (FLIGHT_MS + INTERVAL_MS - 1) / INTERVAL_MS

        // Alternate sides. Over ten launches each of the five colours visits both sides.
        private val heights = intArrayOf(91, 52, 68, 99, 46, 80, 55, 73, 90, 58)
        private val periodMs = heights.size * INTERVAL_MS.toLong()
    }

    var sprite = 0
        private set
    var dx = 0f
        private set
    var dy = 0f
        private set
    var size = 0f
        private set
    var angle = 0f
        private set
    var alpha = 0
        private set

    /** Slot zero is the most recent launch. A false result means this slot is invisible. */
    fun sample(slot: Int, timeMs: Long, visiting: Boolean, zoom: Int): Boolean {
        val now = Math.floorMod(timeMs, periodMs).toInt()
        val age = now % INTERVAL_MS + slot * INTERVAL_MS
        if (age >= FLIGHT_MS) return false
        val launch = (now / INTERVAL_MS + heights.size - slot) % heights.size
        val side = if (launch % 2 == 0) -1f else 1f
        val t = age.toFloat() / FLIGHT_MS
        val level = zoom.coerceIn(0, 4)
        sprite = launch % 5

        // Leave the chimney a little higher. The apex varies, but even the lowest landing
        // clears the destination label below the sleigh on the 1600 × 900 logical canvas.
        val start = if (visiting) -5f else 11f
        val end = 16f + (launch % 3) * 10f
        dx = side * (32f + (107f + level * 6f) * t)
        dy = start * (1f - t) + end * t - 4f * heights[launch] * t * (1f - t)
        angle = side * (38f * t - 13f)
        size = (24f + level * 2f) * (1f - .15f * t)
        // Fade the bundled full-colour sprite smoothly instead of swapping alpha bitmaps.
        val f = minOf(t / .22f, (1f - t) / .28f, 1f)
        alpha = (255f * f * f * (3f - 2f * f)).roundToInt()
        return alpha > 0
    }
}
