// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class JourneyTargetsTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val targets = JourneyTargets(route)
    private val returning = route.at(JourneySchedule.DURATION_MS - 1)

    @Test fun overlappingCitiesIncludeTheCurrentFlightTargetButNoLaterStops() {
        val berlin = route.stops.indexOfFirst { it.city == "Berlin" }
        val potsdam = berlin + 1
        val first = route.stops[berlin]
        val next = route.stops[potsdam]
        assertEquals("Potsdam", next.city)
        val visit = route.at(first.arrival)
        val single = targets.nearby(first.location, 4, visit)
        val flight = route.at(first.departure)
        val both = targets.nearby(first.location, 4, flight)
        assertEquals(listOf(berlin, potsdam), both)
        assertSame(both, targets.nearby(first.location, 4, route.at(next.arrival)))
        assertEquals(listOf(potsdam, berlin), targets.nearby(next.location, 4, flight))
        assertEquals(listOf(berlin), single)
        assertEquals(single, targets.nearby(first.location, 4, visit))
    }

    @Test fun pickingUsesTheVisibleWorldCopyAcrossTheDateLine() {
        val suva = route.stops.indexOfFirst { it.city == "Suva" }
        val city = route.stops[suva]
        val frame = route.at(city.arrival)
        assertEquals(suva, targets.nearby(GeoPoint(city.location.lat, -179.9), 2, frame).first())
    }

    @Test fun theReticleIsCircularAndMatchesTheVisibleScaleAtAllZoomLevels() {
        val first = route.stops[1].location
        val frame = route.at(0)
        for (zoom in 0..4) {
            val scale = JourneyExplorer.scale(zoom)
            fun hit(x: Double, y: Double): Boolean {
                val center = GeoPoint(first.lat + y / scale, first.lng + x / scale)
                return targets.nearby(center, zoom, frame).isNotEmpty()
            }
            assertTrue(hit(29.9, 0.0))
            assertFalse(hit(0.0, 30.1))
            assertFalse(hit(22.0, 22.0))
        }
        val center = first.copy(lng = first.lng + 1.0)
        assertTrue(targets.nearby(center, 3, frame).isNotEmpty())
        assertTrue(targets.nearby(center, 4, frame).isEmpty())
    }

    @Test fun everyCityIsReachableOnTheReturnLegButNeitherPoleIsSelectable() {
        for (i in 1 until route.stops.lastIndex) {
            assertEquals(i, targets.nearby(route.stops[i].location, 4, returning).first())
        }
        for (i in listOf(0, route.stops.lastIndex)) {
            assertTrue(targets.nearby(route.mapPoints[i], 4, returning).isEmpty())
        }
        val city = route.stops[1].location
        assertTrue(targets.nearby(city, 4, route.at(-1)).isEmpty())
        assertTrue(targets.nearby(city, 4, route.at(JourneySchedule.DURATION_MS)).isEmpty())
    }

    @Test fun reviewRequiresLandingEvenWhenTheLastCityIsCached() {
        val landing = route.at(JourneySchedule.DURATION_MS)
        for (i in 1 until route.stops.lastIndex) {
            val hits = targets.nearby(route.mapPoints[i], 4, landing, review = true)
            assertEquals(i, hits.first())
            assertTrue(hits.all { it in 1 until route.stops.lastIndex })
        }
        val last = route.mapPoints[route.stops.lastIndex - 1]
        assertTrue(targets.nearby(last, 4, returning, review = true).isEmpty())
        assertTrue(targets.nearby(last, 4, landing).isEmpty())
        for (pole in listOf(route.mapPoints.first(), route.mapPoints.last())) {
            assertTrue(targets.nearby(pole, 4, landing, review = true).isEmpty())
        }
    }
}
