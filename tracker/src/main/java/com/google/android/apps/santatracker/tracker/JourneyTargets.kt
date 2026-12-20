// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

/** Hit-test geographic anchors, including cities whose icons overlap at the current zoom. */
class JourneyTargets(route: SantaRoute) {
    private val points = route.mapPoints
    private val distances = DoubleArray(points.size)
    private val nearestFirst = Comparator<Int> { a, b -> distances[a].compareTo(distances[b]) }
    private var lastCenter: GeoPoint? = null
    private var lastZoom = -1
    private var lastCity = 0
    private var hits: List<Int> = emptyList()

    /** The flight target can be inspected before delivery. Mail still checks the arrival time. */
    fun nearby(center: GeoPoint, zoom: Int, frame: JourneyFrame, review: Boolean = false): List<Int> {
        // Check the mode before the cache. The return leg and review share a last city.
        if (frame.finished != review || frame.stopIndex == 0) return emptyList()
        val through = minOf(frame.stopIndex, points.lastIndex - 1)
        if (center == lastCenter && zoom == lastZoom && through == lastCity) return hits
        val scale = JourneyExplorer.scale(zoom)
        // Keep a snapshot so an open city picker stays stable while the flight continues.
        hits = buildList {
            for (i in 1..through) {
                val point = points[i]
                val dy = (point.lat - center.lat) * scale
                if (kotlin.math.abs(dy) > RADIUS) continue
                val dx = (longitudeNear(point.lng, center.lng) - center.lng) * scale
                val squared = dx * dx + dy * dy
                if (squared <= RADIUS * RADIUS) {
                    distances[i] = squared
                    add(i)
                }
            }
            // Stable sorting preserves travel order for equally close anchors.
            sortWith(nearestFirst)
        }
        lastCenter = center
        lastZoom = zoom
        lastCity = through
        return hits
    }

    companion object { const val RADIUS = 30f }
}
