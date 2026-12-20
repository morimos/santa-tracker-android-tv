/* SPDX-License-Identifier: Apache-2.0
 * Copyright 2026 Christmas Village TV contributors. */
package com.google.android.apps.santatracker.tracker

import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sinh

/** Unroll a longitude onto the same side of the date line as the preceding point. */
internal fun longitudeNear(lng: Double, reference: Double) =
    lng + 360.0 * round((reference - lng) / 360.0)

/** Undo the Web Mercator projection in traditions/land.bin once when loading its rings. */
internal fun atlasLatitude(mercatorY: Float): Float =
    -Math.toDegrees(atan(sinh(Math.toRadians(mercatorY.toDouble())))).toFloat()

/** Equidistant cylindrical projection with an optional camera turn around the moving sleigh. */
internal data class JourneyProjection(
    val lng: Double, val lat: Double, val scale: Float, val anchorX: Float,
    val bearing: Float = 0f, val pivotX: Float = 800f, val pivotY: Float = 450f
) {
    // Keep the underlying camera north-up. Never feed an orbit back into the follow easing.
    fun orbit(santa: GeoPoint, degrees: Float) = if (degrees == 0f) this else
        copy(bearing = degrees, pivotX = x(santa.lng), pivotY = y(santa.lat))

    // The atlas and paths use a rotated canvas with unrotated map coordinates.
    fun x(longitude: Double) = anchorX + ((longitudeNear(longitude, lng) - lng) * scale).toFloat()
    fun y(latitude: Double) = 440f + ((lat - latitude) * scale).toFloat()

    // Labels and markers stay upright. Their anchors rotate opposite to the camera.
    private val cosine = if (bearing == 0f) 1f else cos(Math.toRadians(bearing.toDouble())).toFloat()
    private val sine = if (bearing == 0f) 0f else sin(Math.toRadians(bearing.toDouble())).toFloat()
    fun rotateX(dx: Float, dy: Float) = dx * cosine + dy * sine
    fun rotateY(dx: Float, dy: Float) = dy * cosine - dx * sine
    fun x(point: GeoPoint) = if (bearing == 0f) x(point.lng) else
        pivotX + rotateX(x(point.lng) - pivotX, y(point.lat) - pivotY)
    fun y(point: GeoPoint) = if (bearing == 0f) y(point.lat) else
        pivotY + rotateY(x(point.lng) - pivotX, y(point.lat) - pivotY)

    // The farthest screen corner sets a stable coverage radius for the whole turn,
    // including the off-centre shot beside the dashboard and the polar offsets.
    val radius = if (bearing == 0f) 0f else
        hypot(maxOf(pivotX, 1600f - pivotX), maxOf(pivotY, 900f - pivotY)) + 1f
    val left get() = if (bearing == 0f) 0f else pivotX - radius
    val right get() = if (bearing == 0f) 1600f else pivotX + radius
    val top get() = if (bearing == 0f) 0f else pivotY - radius
    val bottom get() = if (bearing == 0f) 900f else pivotY + radius
    fun worldAt(pixel: Float) = floor((pixel - x(0.0)) / (360f * scale) + .5f).toInt()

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
