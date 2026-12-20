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

/** Equidistant cylindrical map with an optional turn and tilt around the moving sleigh. */
internal data class JourneyProjection(
    val lng: Double, val lat: Double, val scale: Float, val anchorX: Float,
    val bearing: Float = 0f, val pivotX: Float = 800f, val pivotY: Float = 450f,
    val tilt: Float = 0f
) {
    // Keep the underlying camera north-up. Never feed an orbit back into the follow easing.
    fun orbit(santa: GeoPoint, degrees: Float, tilt: Float = 0f) =
        if (degrees == 0f && tilt == 0f) this else
            copy(bearing = degrees, pivotX = x(santa.lng), pivotY = y(santa.lat), tilt = tilt)

    /** Pull back from the last shot. Interpolating longitude directly would sweep the
     * floe off screen at high zoom, so ease its screen position and zoom separately. */
    fun homecoming(pole: GeoPoint, progress: Float): JourneyProjection {
        if (progress <= 0f) return this
        if (progress >= 1f) return WORLD
        val t = progress * progress * (3f - 2f * progress)
        fun blend(from: Float, to: Float) = from + (to - from) * t
        val zoom = (scale * (WORLD.scale.toDouble() / scale).pow(t.toDouble())).toFloat()
        val anchor = blend(anchorX, WORLD.anchorX)
        val px = blend(x(pole), WORLD.x(pole))
        val py = blend(y(pole), WORLD.y(pole))
        val view = JourneyProjection(pole.lng + (anchor - px) / zoom, pole.lat + (py - 440f) / zoom,
            zoom, anchor)
        // A manual orbit can still be active on the last frame. Take the short turn north.
        val angle = if (bearing > 180f) bearing - 360f else bearing
        return view.orbit(pole, angle * (1f - t), tilt * (1f - t))
    }

    // The atlas and paths use a rotated canvas with unrotated map coordinates.
    fun x(longitude: Double) = anchorX + ((longitudeNear(longitude, lng) - lng) * scale).toFloat()
    fun y(latitude: Double) = 440f + ((lat - latitude) * scale).toFloat()

    // Rotate the ground opposite to the camera, then pitch it around the screen's
    // horizontal axis through Santa. Distant (negative Y) objects recede in depth.
    val transformed = bearing != 0f || tilt != 0f
    private val cosine = if (bearing == 0f) 1f else cos(Math.toRadians(bearing.toDouble())).toFloat()
    private val sine = if (bearing == 0f) 0f else sin(Math.toRadians(bearing.toDouble())).toFloat()
    private val pitch = if (tilt == 0f) 1f else cos(Math.toRadians(tilt.toDouble())).toFloat()
    private val depth = if (tilt == 0f) 0f else sin(Math.toRadians(tilt.toDouble())).toFloat() / FOCAL_LENGTH

    /** Homogeneous transform of ground offsets relative to the pivot, in Android Matrix order. */
    fun groundMatrix(out: FloatArray) {
        out[0] = cosine
        out[1] = sine
        out[2] = 0f
        out[3] = -sine * pitch
        out[4] = cosine * pitch
        out[5] = 0f
        out[6] = sine * depth
        out[7] = -cosine * depth
        out[8] = 1f
    }

    // Project the anchors of upright labels, markers and parcels with the same matrix.
    // Distant offscreen pins behind the eye must never wrap back into the viewport.
    private fun weight(v: Float) = maxOf(0.1f, 1f - v * depth)
    fun projectX(dx: Float, dy: Float): Float {
        val u = dx * cosine + dy * sine
        return if (tilt == 0f) u else u / weight(dy * cosine - dx * sine)
    }

    fun projectY(dx: Float, dy: Float): Float {
        val v = dy * cosine - dx * sine
        return if (tilt == 0f) v else v * pitch / weight(v)
    }

    fun x(point: GeoPoint) = if (!transformed) x(point.lng) else
        pivotX + projectX(x(point.lng) - pivotX, y(point.lat) - pivotY)
    fun y(point: GeoPoint) = if (!transformed) y(point.lat) else
        pivotY + projectY(x(point.lng) - pivotX, y(point.lat) - pivotY)

    // Invert the pitch at the two farthest horizontal corners. Rotation preserves
    // their radii, so a square page of this size covers every intermediate bearing.
    private fun cornerRadius(y: Float) =
        hypot(maxOf(pivotX, 1600f - pivotX) * pitch, y) / (pitch + depth * y)
    val radius = if (!transformed) 0f else maxOf(cornerRadius(-pivotY), cornerRadius(900f - pivotY)) + 1f
    val left get() = if (!transformed) 0f else pivotX - radius
    val right get() = if (!transformed) 1600f else pivotX + radius
    val top get() = if (!transformed) 0f else pivotY - radius
    val bottom get() = if (!transformed) 900f else pivotY + radius
    fun worldAt(pixel: Float) = floor((pixel - x(0.0)) / (360f * scale) + .5f).toInt()

    companion object {
        // Logical 1600 × 900 pixels. At 35° even the highest visible corner
        // remains comfortably below the horizon on every supported zoom.
        private const val FOCAL_LENGTH = 2600f

        // One complete world at x=580..1540, leaving the full ice floe clear of the summary.
        val WORLD = JourneyProjection(0.0, 0.0, 960f / 360f, 1060f)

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
            destination: GeoPoint?, lookAhead: Double, compact: Boolean = false
        ): JourneyProjection {
            val anchor = if (panelVisible) 1015f else 800f
            val scale = scaleFor(zoom, panelVisible || compact)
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
            // The compact bar starts at y=578. Aim at the middle of the free space,
            // keeping both the sprite and its caption clear even after a camera switch.
            val offsetY = if (compact) {
                val aim = -110.0 + targetY.coerceIn(-105.0, 90.0)
                (aim + (dy - aim) * lag).coerceIn(-215.0, -20.0)
            } else (targetY + (dy - targetY) * lag).coerceIn(-195.0, 188.0)
            return JourneyProjection(focus.lng - offsetX / scale, focus.lat + offsetY / scale, scale, anchor)
        }
    }
}
