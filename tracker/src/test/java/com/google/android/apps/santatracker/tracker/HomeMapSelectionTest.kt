// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class HomeMapSelectionTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())

    @Test fun allCitiesAreSelectableBeforeTakeoffAndNeitherPoleCanBeHome() {
        assertEquals(600, route.stops.size - 2)
        for (i in 1 until route.stops.lastIndex) {
            val map = HomeMapSelection(route, i)
            assertEquals(route.stops[i].location, map.center)
            assertEquals(i, map.nearest)
            assertEquals(0.0, map.distanceKm, 0.0)
        }
        for (i in listOf(-1, 0, route.stops.lastIndex, route.stops.size)) {
            assertThrows(IllegalArgumentException::class.java) { HomeMapSelection(route, i) }
        }
    }

    @Test fun theFinestGridCanReachEveryCityFromAnArbitraryStartingPoint() {
        val map = HomeMapSelection(route, 1)
        val start = map.center
        map.move(1, 0, 0)
        map.move(0, -1, 0)
        // A city is at most half a cell diagonal from the nearest cursor position.
        // Bound each axis by its length at the equator, where longitude spans the most km.
        val origin = GeoPoint(0.0, 0.0)
        val diagonal = hypot(
            origin.distanceTo(GeoPoint(map.center.lat - start.lat, 0.0)),
            origin.distanceTo(GeoPoint(0.0, map.center.lng - start.lng))
        )
        for (i in 1 until route.stops.lastIndex) {
            val city = route.stops[i]
            for (j in 1 until i) {
                assertTrue(city.city, city.location.distanceTo(route.stops[j].location) > diagonal)
            }
        }
    }

    @Test fun tapsSeparateNeighbouringCitiesWithoutSnappingTheCursor() {
        val map = HomeMapSelection(route, route.stops.indexOfFirst { it.city == "Rome" })
        assertEquals(4, map.zoom)
        val from = JourneyProjection.explore(map.center, map.zoom)
        map.move(-1, 0, 0)
        assertEquals(799f, from.x(map.center.lng), .001f)
        assertEquals("Rome", route.stops[map.nearest].city)
        map.move(-1, 0, 0)
        assertEquals("Vatican City", route.stops[map.nearest].city)
        assertTrue(map.distanceKm in 1.5..1.8)
        map.move(1, 0, 0)
        assertEquals("Rome", route.stops[map.nearest].city)
    }

    @Test fun zoomKeepsThePointAndHeldMovementIsFasterButBounded() {
        val map = HomeMapSelection(route, 218)
        map.move(0, 1, 0)
        val center = map.center
        val city = map.nearest
        val distance = map.distanceKm
        for (level in -1..5) {
            map.setZoom(level)
            assertEquals(level.coerceIn(0, 4), map.zoom)
            assertEquals(center, map.center)
            assertEquals(city, map.nearest)
            assertEquals(distance, map.distanceKm, 0.0)
        }
        fun step(repeat: Int): Double {
            val before = map.center.lng
            map.move(1, 0, repeat)
            return map.center.lng - before
        }
        val tap = step(0)
        val faster = step(3)
        val max = step(12)
        assertTrue(tap < faster && faster < max)
        assertEquals(max, step(Int.MAX_VALUE), 1e-8)
        assertEquals(tap, step(0), 1e-8)
        map.setZoom(0)
        assertTrue(step(0) > max)
    }

    @Test fun theDateLineWrapsInBothDirectionsAndThePolesClamp() {
        val map = HomeMapSelection(pair("0", "179.99", "0", "-179.99"), 1)
        map.move(1, 0, 0)
        assertTrue(map.center.lng in -180.0..-179.9)
        assertEquals(2, map.nearest)
        assertTrue(map.distanceKm < .3)
        map.move(-1, 0, 0)
        assertEquals(179.99, map.center.lng, 1e-8)
        assertEquals(1, map.nearest)
        map.setZoom(0)
        for (direction in listOf(-1, 1)) {
            repeat(20) { map.move(0, direction, it) }
            assertEquals(-90.0 * direction, map.center.lat, 0.0)
            assertTrue(map.nearest in 1..2)
            assertTrue(map.distanceKm in 10000.0..10010.0)
        }
    }

    @Test fun distanceIsGeographicAndEqualDistancesKeepTheEarlierCity() {
        val polar = JourneyForecast(pair("80", "1", "80.5", "0"))
        // One degree east here is much closer than half a degree north.
        assertEquals(1, polar.nearestCity(GeoPoint(80.0, 0.0)))
        val symmetric = JourneyForecast(pair("0", "179.99", "0", "-179.99"))
        assertEquals(1, symmetric.nearestCity(GeoPoint(0.0, 0.0)))
    }

    private fun pair(lat1: String, lng1: String, lat2: String, lng2: String) = SantaRoute.read(listOf(
        "id\tcity\tcityDe\tregion\tzone\tlat\tlng\tarrivalMs\tdepartureMs\tpresents",
        "takeoff\tPole\tPol\tZZ\tUTC\t90\t0\t0\t0\t0",
        "1\tA\tA\tFJ\tPacific/Fiji\t$lat1\t$lng1\t1\t2\t1",
        "2\tB\tB\tFJ\tPacific/Fiji\t$lat2\t$lng2\t3\t4\t2",
        "landing\tPole\tPol\tZZ\tUTC\t90\t0\t90000000\t90000000\t2"
    ).joinToString("\n").byteInputStream())
}
