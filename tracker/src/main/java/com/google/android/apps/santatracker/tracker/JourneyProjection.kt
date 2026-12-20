/* SPDX-License-Identifier: Apache-2.0
 * Copyright 2026 Christmas Village TV contributors. */
package com.google.android.apps.santatracker.tracker

import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.pow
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
        fun scaleFor(zoom: Double, panelVisible: Boolean): Float {
            // Fade out the extra width of the unobstructed world view up to level one.
            val extra = if (panelVisible) 0.0 else 136.0 * (1.0 - zoom).coerceAtLeast(0.0)
            return ((1024.0 * 2.0.pow(zoom) + extra) / 360.0).toFloat()
        }

        /** The fixed TV reticle must point at the same coordinate, even when zooming at a pole. */
        fun explore(point: GeoPoint, zoom: Int) =
            JourneyProjection(point.lng, point.lat, JourneyExplorer.scale(zoom), 800f)

        fun follow(
            focus: GeoPoint, zoom: Int, panelVisible: Boolean,
            previous: JourneyProjection? = null, elapsedMs: Long = 0
        ) = follow(focus, zoom.toDouble(), panelVisible, previous, elapsedMs, null, 0.0)

        fun follow(
            focus: GeoPoint, zoom: Double, panelVisible: Boolean,
            previous: JourneyProjection?, elapsedMs: Long,
            destination: GeoPoint?, lookAhead: Double
        ): JourneyProjection {
            val anchor = if (panelVisible) 1015f else 800f
            val scale = scaleFor(zoom, panelVisible)
            // Leave room above the North Pole for the clocks and the whole iceberg.
            val limit = (90.0 - 352.0 / scale).coerceAtLeast(0.0)
            val latitude = focus.lat.coerceIn(-limit, limit)
            val to = destination ?: focus
            val targetX = ((focus.lng - longitudeNear(to.lng, focus.lng)) * scale * lookAhead)
                .coerceIn(-230.0, 230.0)
            val polarOffset = ((latitude - focus.lat) * scale).coerceIn(-195.0, 188.0)
            val targetY = (polarOffset + (to.lat - focus.lat) * scale * lookAhead)
                .coerceIn(-195.0, 188.0)

            // Ease across neighbouring stops. Snap on resume and bound the lag on long
            // jumps so the focused pin and its label always clear the panel and footer.
            val response = if (destination == null) 90.0 else 300.0
            val lag = if (previous == null || elapsedMs !in 0L..500L) 0.0 else exp(-elapsedMs / response)
            val dx = if (previous == null) 0.0 else previous.x(focus.lng) - anchor.toDouble()
            val dy = if (previous == null) 0.0 else previous.y(focus.lat) - 440.0
            val offsetX = (targetX + (dx - targetX) * lag).coerceIn(-230.0, 230.0)
            val offsetY = (targetY + (dy - targetY) * lag).coerceIn(-195.0, 188.0)
            return JourneyProjection(focus.lng - offsetX / scale, focus.lat + offsetY / scale, scale, anchor)
        }
    }
}
