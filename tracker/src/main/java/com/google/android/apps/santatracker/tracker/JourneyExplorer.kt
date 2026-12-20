// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

/** Free camera independent of the sleigh, the route cursor and the selected city. */
class JourneyExplorer {
    var center: GeoPoint? = null
        private set
    val open get() = center != null

    fun start(route: SantaRoute, selected: Int?, frame: JourneyFrame) {
        // The North Pole sits on the first flight's meridian on the projected map.
        show(selected?.let { route.mapPoints[it] } ?: frame.position)
    }

    fun show(point: GeoPoint) {
        if (!point.lat.isFinite() || !point.lng.isFinite()) return
        center = if (point.lat in -90.0..90.0 && point.lng in -180.0..180.0) point
            else GeoPoint(point.lat.coerceIn(-90.0, 90.0), longitudeNear(point.lng % 360.0, 0.0))
    }

    /** Positive Y moves south. Keep taps precise at every zoom and accelerate on key repeats. */
    fun move(dx: Int, dy: Int, repeat: Int, zoom: Int) {
        val here = center ?: return
        val degrees = (16.0 + 3.0 * repeat.coerceIn(0, 12)) / scale(zoom)
        show(GeoPoint(here.lat - dy * degrees, here.lng + dx * degrees))
    }

    fun close() { center = null }

    companion object {
        // Panning, marker picking and rendering must agree even at overview zoom.
        private val scales = FloatArray(5) { JourneyProjection.scaleFor(it.toDouble(), false) }
        fun scale(zoom: Int): Float = scales[zoom.coerceIn(0, scales.lastIndex)]
    }
}
