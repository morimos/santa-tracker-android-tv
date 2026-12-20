// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

/** Temporary map cursor. The caller can confirm a route city, never the cursor coordinates. */
class HomeMapSelection(private val route: SantaRoute, startIndex: Int) {
    private val forecast = JourneyForecast(route)

    init {
        require(startIndex in 1 until route.stops.lastIndex) { "Expected a city on the current route" }
    }

    var center = route.stops[startIndex].location
        private set
    var nearest = forecast.nearestCity(center)
        private set
    val distanceKm get() = center.distanceTo(route.stops[nearest].location)

    private var level = 4
    val zoom get() = level

    fun setZoom(level: Int) {
        this.level = level.coerceIn(0, 4)
    }

    /** At full zoom a tap moves one TV unit, precise enough to separate Rome and Vatican City. */
    fun move(dx: Int, dy: Int, repeat: Int) {
        val tap = 1 shl (4 - zoom)
        val degrees = (tap + 3.0 * repeat.coerceIn(0, 12)) / JourneyExplorer.scale(zoom)
        val point = GeoPoint(
            (center.lat - dy * degrees).coerceIn(-90.0, 90.0),
            longitudeNear(center.lng + dx * degrees, 0.0)
        )
        if (center == point) return
        center = point
        nearest = forecast.nearestCity(point)
    }
}
