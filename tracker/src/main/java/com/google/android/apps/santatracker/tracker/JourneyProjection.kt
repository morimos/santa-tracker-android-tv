/* SPDX-License-Identifier: Apache-2.0
 * Copyright 2026 Christmas Village TV contributors. */
package com.google.android.apps.santatracker.tracker

import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.round
import kotlin.math.sinh

/** Unroll a longitude onto the same side of the date line as the preceding point. */
internal fun longitudeNear(lng: Double, reference: Double) =
    lng + 360.0 * round((reference - lng) / 360.0)

/** Undo the Web Mercator projection in traditions/land.bin once when loading its rings. */
internal fun atlasLatitude(mercatorY: Float): Float =
    -Math.toDegrees(atan(sinh(Math.toRadians(mercatorY.toDouble())))).toFloat()

/** North-up, equidistant cylindrical projection. Keep the Arctic coast visible at takeoff. */
internal data class JourneyProjection(
    val lng: Double, val lat: Double, val scale: Float, val anchorX: Float
) {
    fun x(longitude: Double) = anchorX + ((longitudeNear(longitude, lng) - lng) * scale).toFloat()
    fun y(latitude: Double) = 440f + ((lat - latitude) * scale).toFloat()

    companion object {
        fun follow(
            focus: GeoPoint, zoom: Int, panelVisible: Boolean,
            previous: JourneyProjection? = null, elapsedMs: Long = 0
        ): JourneyProjection {
            val anchor = if (panelVisible) 1015f else 800f
            // Leave room above the North Pole for the clocks and the whole iceberg.
            val width = if (zoom == 0 && !panelVisible) 1160 else 1024 shl zoom
            val scale = width / 360f
            val limit = (90.0 - 352.0 / scale).coerceAtLeast(0.0)
            val latitude = focus.lat.coerceIn(-limit, limit)

            // Ease across neighbouring stops. Snap on resume and bound the lag on long
            // jumps so the focused pin and its label always clear the panel and footer.
            val lag = if (previous == null || elapsedMs !in 0L..500L) 0.0 else exp(-elapsedMs / 90.0)
            val dx = if (previous == null) 0.0 else previous.x(focus.lng) - anchor.toDouble()
            val dy = if (previous == null) 0.0 else previous.y(focus.lat) - 440.0
            val targetY = ((latitude - focus.lat) * scale).coerceIn(-195.0, 188.0)
            val offsetX = (dx * lag).coerceIn(-230.0, 230.0)
            val offsetY = (targetY + (dy - targetY) * lag).coerceIn(-195.0, 188.0)
            return JourneyProjection(focus.lng - offsetX / scale, focus.lat + offsetY / scale, scale, anchor)
        }
    }
}
