/*
 * Copyright 2020 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Adapted from Google Santa Tracker Web's modvil/elements/maputils.js.
 * Use native map coordinates and limit overlapping markers on TV.
 */
package com.google.android.apps.santatracker.tracker

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

internal const val TRAIL_LENGTH = 20

/** Before canvas rotation a corner can lie outside 0..1600. Include the copies on
 * either side of the visible area since a leg can cross the date line unrolled. */
internal inline fun JourneyProjection.forEachTrailOrigin(draw: (Float) -> Unit) {
    val origin = x(0.0)
    val width = 360f * scale
    val first = floor((left - origin) / width).toInt()
    val last = ceil((right - origin) / width).toInt()
    for (wrap in first..last) draw(origin + wrap * width)
}

internal val JourneyFrame.visitedThrough: Int
    get() = if (visiting) stopIndex else stopIndex - 1

/** Derive the whole window from this frame, including after a jump in either direction. */
internal inline fun JourneyFrame.forEachTrailLeg(draw: (end: Int, alpha: Int, active: Boolean) -> Unit) {
    if (finished) return
    val reached = visitedThrough
    for (end in maxOf(1, reached - TRAIL_LENGTH + 1)..reached) {
        val age = reached - end
        draw(end, (255f * (TRAIL_LENGTH - age) / TRAIL_LENGTH).roundToInt(), false)
    }
    if (!visiting) draw(stopIndex, 255, true)
}

/** Sample a leg once. Its active prefix always ends at the exact live position. */
internal class JourneyArc(route: SantaRoute, val end: Int) {
    val from = route.mapPoints[end - 1]
    private val to = route.mapPoints[end]
    private val duration = route.stops[end].arrival - route.stops[end - 1].departure
    private val span = maxOf(abs(to.lat - from.lat), abs(longitudeNear(to.lng, from.lng) - from.lng))
    // The polar meridians project to exact straight lines.
    private val steps = if (from.lng == to.lng) 1 else maxOf(4, (2 * span).toInt())
    private val interior = Array(steps - 1) { from.interpolate(to, (it + 1.0) / steps) }

    inline fun lineTo(active: JourneyFrame?, vertex: (x: Float, y: Float) -> Unit) {
        val elapsed = duration - (active?.remainingMs ?: 0L)
        for (i in interior.indices) {
            if ((i + 1) * duration >= elapsed * steps) break
            val point = interior[i]
            vertex(longitudeNear(point.lng, from.lng).toFloat(), -point.lat.toFloat())
        }
        val point = active?.position ?: to
        vertex(longitudeNear(point.lng, from.lng).toFloat(), -point.lat.toFloat())
    }
}

/** Reuse the accepted screen-space bounds. Hiding an icon never changes D-pad order. */
internal class JourneyPins(private val points: List<GeoPoint>) {
    private val indices = IntArray(points.size)
    private val xs = FloatArray(points.size)
    private val ys = FloatArray(points.size)
    private val scales = FloatArray(points.size)
    private val lefts = FloatArray(points.size)
    private val tops = FloatArray(points.size)
    private val rights = FloatArray(points.size)
    private val bottoms = FloatArray(points.size)
    private val visible = BooleanArray(points.size)
    private var first = 0
    private var count = 0

    fun isVisible(index: Int) = visible[index]

    fun layout(view: JourneyProjection, zoom: Int, reached: Int, selected: Int?, returning: Boolean = false) {
        visible.fill(false)
        count = 0
        // Reserve the focus first. Its enlarged artwork is drawn last, above Santa.
        if (selected != null) reserve(view, selected, true, 1f)
        first = count
        // The same ice floe is on the incoming meridian on the last leg. Inspecting
        // stop zero still takes the user to the original departure point.
        if (selected != 0) reserve(view, 0, false, 1f, if (returning) points.last() else points.first())
        // Landing is already represented by the floe. Keep the final city at full size.
        val newest = if (returning) minOf(reached, points.lastIndex - 1) else reached
        for (i in newest downTo 1) {
            if (i == selected) continue
            val scale = when {
                zoom >= 3 || i == newest -> 1f
                zoom == 2 -> .8f
                else -> .6f
            }
            reserve(view, i, false, scale)
        }
    }

    /** Test both incoming labels and lower-priority markers, with a four-pixel gap. */
    fun overlaps(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        for (i in 0 until count) {
            if (right + 4f > lefts[i] && left - 4f < rights[i] &&
                bottom + 4f > tops[i] && top - 4f < bottoms[i]) return true
        }
        return false
    }

    inline fun draw(marker: (index: Int, x: Float, y: Float, scale: Float) -> Unit) {
        for (i in first until count) marker(indices[i], xs[i], ys[i], scales[i])
    }

    private fun reserve(
        view: JourneyProjection, index: Int, selected: Boolean, scale: Float, point: GeoPoint = points[index]
    ) {
        val x = view.x(point)
        val y = view.y(point)
        // SantaArt centers the iceberg but anchors each ribbon at its bottom tip.
        val home = index == 0
        val w = if (home) (if (selected) 64f else 52f) else if (selected) 21f else 12f * scale
        val h = if (home) w * 50f / 66f else 2.4f * w
        val bottom = if (home) y + h else if (selected) y + 10f else y
        val top = y - h
        if (x + w < 0f || x - w > 1600f || bottom < 0f || top > 900f) return
        if (overlaps(x - w, top, x + w, bottom)) return
        visible[index] = true
        indices[count] = index
        xs[count] = x
        ys[count] = y
        scales[count] = scale
        lefts[count] = x - w
        tops[count] = top
        rights[count] = x + w
        bottoms[count] = bottom
        count++
    }
}
