/* SPDX-License-Identifier: Apache-2.0
 * Adapted from Google Santa Tracker Android's PresentMarker.kt and SantaMarker.kt,
 * Copyright 2019 Google LLC. The TV uses the offline route and its own projection. */
package com.google.android.apps.santatracker.tracker

import kotlin.math.roundToInt

/** Decorative deliveries. The route clock sets the launch cadence independently of frame rate. */
internal class JourneyPresents(private val route: SantaRoute) {
    companion object {
        private const val INTERVAL_MS = 1450
        private const val AIR_MS = 2600
        private const val FADE_MS = 1000
        private const val LIFE_MS = AIR_MS + FADE_MS
        const val SLOTS = (LIFE_MS + INTERVAL_MS - 1) / INTERVAL_MS

        // Alternate sides. Over ten launches each of the five colours visits both sides.
        private val heights = intArrayOf(91, 52, 68, 99, 46, 80, 55, 73, 90, 58)
    }

    // Key by launch number so a parcel keeps its coordinates when it moves to an older slot.
    private class Parcel {
        var launch = -1
        var startLng = 0.0
        var startLat = 0.0
        var endLng = 0.0
        var endLat = 0.0
        var width = 0f
    }

    private val parcels = Array(SLOTS) { Parcel() }
    var sprite = 0
        private set
    var x = 0f
        private set
    var y = 0f
        private set
    var size = 0f
        private set
    var angle = 0f
        private set
    var alpha = 0
        private set

    /** Slot zero is the most recent launch. Read the resulting sprite only on success. */
    fun sample(slot: Int, elapsedMs: Long, view: JourneyProjection, zoom: Int): Boolean {
        if (slot !in 0 until SLOTS || elapsedMs !in 0L until JourneySchedule.DURATION_MS) return false
        val launch = (elapsedMs / INTERVAL_MS).toInt() - slot
        val startMs = launch * INTERVAL_MS.toLong()
        val age = (elapsedMs - startMs).toInt()
        if (launch < 0 || age >= LIFE_MS) return false

        val parcel = parcels[launch % SLOTS]
        val pattern = launch % heights.size
        val side = if (pattern % 2 == 0) -1f else 1f
        if (parcel.launch != launch) {
            // Look up the actual release point even if the first visible frame follows a
            // seek or a landing. Convert the desired spread to degrees just once.
            val frame = route.at(startMs)
            val origin = frame.position
            val scale = view.scale.toDouble()
            val level = zoom.coerceIn(0, 4)
            val start = if (frame.visiting) -5.0 else 11.0
            val end = 16.0 + (pattern % 3) * 10.0
            parcel.startLng = origin.lng + side * 32.0 / scale
            parcel.startLat = (origin.lat - start / scale).coerceIn(-90.0, 90.0)
            // Keep the entire arc on one unrolled longitude interval, even across ±180°.
            parcel.endLng = origin.lng + side * minOf(36.0, (139.0 + level * 6.0) / scale)
            parcel.endLat = (origin.lat - end / scale).coerceIn(-90.0, 90.0)
            parcel.width = 24f + level * 2f
            parcel.launch = launch
        }

        // Ease to rest at the target. During the fade only the camera can move it.
        val t = (age.toFloat() / AIR_MS).coerceAtMost(1f)
        val u = t + t * t * (1f - t)
        val lng = parcel.startLng + (parcel.endLng - parcel.startLng) * u
        val lat = parcel.startLat + (parcel.endLat - parcel.startLat) * u
        val dx = view.x(lng) - view.pivotX
        val dy = view.y(lat) - view.pivotY
        x = view.pivotX + view.projectX(dx, dy)
        y = view.pivotY + view.projectY(dx, dy) - 4f * heights[pattern] * u * (1f - u)
        sprite = pattern % 5
        angle = side * (38f * u - 13f)
        size = parcel.width * (1f - .15f * u)
        // Fade the bundled full-colour sprite smoothly instead of swapping alpha bitmaps.
        val f = minOf(age / 800f, (LIFE_MS - age).toFloat() / FADE_MS, 1f)
        alpha = (255f * f * f * (3f - 2f * f)).roundToInt()
        return alpha > 0
    }
}
