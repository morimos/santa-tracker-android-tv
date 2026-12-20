// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import org.junit.Assert.*
import org.junit.Test

class JourneyExplorerTest {
    private val explorer = JourneyExplorer()

    @Test fun startUsesTheDisplayedPinOrTheLiveSleigh() {
        val route = SantaRoute.read(java.io.File("src/main/assets/tracker/route.tsv").inputStream())
        val frame = route.at(30_000L)
        explorer.start(route, 0, frame)
        assertEquals(GeoPoint(90.0, route.stops[1].location.lng), explorer.center)
        explorer.start(route, 1, frame)
        assertEquals(route.stops[1].location, explorer.center)
        explorer.start(route, null, frame)
        assertEquals(frame.position, explorer.center)
    }

    @Test fun closedMapIgnoresInputAndReopeningUsesTheNewLocation() {
        explorer.move(1, 0, 0, 3)
        assertNull(explorer.center)
        explorer.show(GeoPoint(52.52437, 13.41053))
        assertTrue(explorer.open)
        explorer.move(0, -1, 0, 2)
        explorer.close()
        assertFalse(explorer.open)
        val here = GeoPoint(-33.86785, 151.20732)
        explorer.show(here)
        assertEquals(here, explorer.center)
    }

    @Test fun everyZoomKeepsTheReticleFixedAndTapsMoveTheSameScreenDistance() {
        val start = GeoPoint(51.0, 179.99)
        for (zoom in 0..4) {
            explorer.show(start)
            explorer.move(1, 0, 0, zoom)
            explorer.move(0, -1, 0, zoom)
            val center = requireNotNull(explorer.center)
            assertTrue(center.lng in -180.0..-170.0)
            val view = JourneyProjection.explore(center, zoom)
            assertEquals(JourneyProjection.follow(start, zoom, false).scale, view.scale, 0f)
            assertEquals(784f, view.x(start.lng), .001f)
            assertEquals(456f, view.y(start.lat), .001f)
            for (other in 0..4) {
                val changed = JourneyProjection.explore(center, other)
                assertEquals(800f, changed.x(center.lng), .001f)
                assertEquals(440f, changed.y(center.lat), .001f)
            }
            explorer.move(-1, 0, 0, zoom)
            explorer.move(0, 1, 0, zoom)
            assertEquals(start.lng, explorer.center!!.lng, 1e-8)
            assertEquals(start.lat, explorer.center!!.lat, 1e-8)
        }
    }

    @Test fun heldDirectionsAccelerateToABoundedStepAndNewTapsStayPrecise() {
        explorer.show(GeoPoint(0.0, 0.0))
        fun step(repeat: Int): Float {
            val before = JourneyProjection.explore(explorer.center!!, 4)
            explorer.move(1, 0, repeat, 4)
            return before.x(explorer.center!!.lng) - before.anchorX
        }
        val tap = step(0)
        val held = step(5)
        val max = step(12)
        assertTrue(tap < held && held < max)
        assertEquals(max, step(Int.MAX_VALUE), .001f)
        assertEquals(tap, step(0), .001f)
    }

    @Test fun bothPolesAreReachableAndNeverWrapToTheOppositeHemisphere() {
        for (sign in listOf(-1, 1)) {
            explorer.show(GeoPoint(0.0, 45.0))
            repeat(100) { explorer.move(0, sign, it, 4) }
            val pole = GeoPoint(-90.0 * sign, 45.0)
            assertEquals(pole, explorer.center)
            assertEquals(440f, JourneyProjection.explore(pole, 0).y(pole.lat), 0f)
            explorer.move(0, -sign, 0, 4)
            assertTrue(explorer.center!!.lat * sign > -90.0)
        }
    }

    @Test fun labelsRespectTheReticleAndOnlyReserveTheSidebarForAnActiveCity() {
        val space = LabelSpace()
        val pins = JourneyPins(emptyList())
        space.reset(false, -1000f, 0f, -1000f, 0f, exploring = true)
        assertFalse(space.place(800f, 440f, 90f, pins))
        assertTrue(space.place(440f, 450f, 130f, pins))
        space.reset(true, 775f, 450f, -1000f, 0f, exploring = true)
        assertFalse(space.place(566f, 450f, 80f, pins))
        assertTrue(space.place(1150f, 450f, 100f, pins))
    }
}
