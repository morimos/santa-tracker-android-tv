// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyHomecomingTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val flying = route.at(JourneySchedule.DURATION_MS - 1)
    private val landed = route.at(JourneySchedule.DURATION_MS)
    private val pole = landed.position

    @Test fun pullbackKeepsTheFloeOnScreenFromEveryFinalCamera() {
        for (panel in listOf(false, true)) for (auto in listOf(false, true)) for (zoom in 0..4) {
            val camera = JourneyCamera(route)
            val last = camera.frame(flying, null, zoom, panel, auto, 0)
            fun shot(i: Int) = camera.frame(landed, null, zoom, false, false, 16L + i * 20L,
                homecoming = i / 150f)
            assertSame(last, shot(0))
            var previous = last
            for (i in 1..150) {
                val view = shot(i)
                assertTrue(view.scale / previous.scale in .97f..1.00001f)
                assertTrue(abs(view.x(pole) - previous.x(pole)) < 5f)
                assertTrue(abs(view.y(pole) - previous.y(pole)) < 1f)
                assertTrue(view.x(pole) in 604f..1016f && view.y(pole) in 199f..246f)
                previous = view
            }
            assertTrue(camera.overview)
            assertEquals(0, camera.level)
            assertSame(JourneyProjection.WORLD, previous)
        }
    }

    @Test fun manualTurnSettlesNorthAndReopeningSkipsTheWholeShot() {
        val camera = JourneyCamera(route)
        val last = camera.frame(flying, null, 2, true, true, 0, bearing = 300f)
        fun shot(t: Float) = camera.frame(landed, null, 2, false, false, 100, homecoming = t)
        assertSame(last, shot(0f))
        assertEquals(-30f, shot(.5f).bearing, .001f)
        val world = shot(1f)
        assertFalse(world.transformed)
        assertSame(world, JourneyCamera(route).frame(landed, null, 4, true, true, 0, dynamic = true))
        assertSame(world, camera.frame(landed, null, 1, false, false, 60_000))
    }

    @Test fun allCitiesAndHomeBadgesClearTheSummaryAndThereIsOnlyOnePole() {
        val view = JourneyProjection.WORLD
        val x = view.x(pole)
        val y = view.y(pole)
        assertTrue(x - 52f >= 550f && y - 40f >= 160f)
        val marker = HomeMarker()
        val pins = JourneyPins(route.mapPoints)
        pins.layout(view, 0, landed.visitedThrough, null, returning = true)
        val lastCity = route.stops.lastIndex - 1
        assertTrue(pins.isVisible(0))
        assertTrue(pins.isVisible(lastCity))
        assertFalse(pins.isVisible(route.stops.lastIndex))
        pins.draw { index, px, py, scale ->
            val point = if (index == 0) pole else route.mapPoints[index]
            assertEquals(view.x(point), px, 0f)
            assertEquals(view.y(point), py, 0f)
            if (index == lastCity) assertEquals(1f, scale, 0f)
        }
        for (i in 1..lastCity) {
            val city = route.mapPoints[i]
            assertTrue(view.x(city) in 580f..1540f && view.y(city) in 200f..680f)
            assertTrue(marker.place(view.x(city), view.y(city), false, x, y, x, y, overview = true))
            assertTrue(marker.x in 576f..1514f && marker.y in 186f..684f)
            assertTrue(abs(marker.x - x) >= 78f || abs(marker.y - y) >= 66f)
        }
    }

    @Test fun reviewRespectsTheJournalFocusAndFreeMapReticle() {
        val camera = JourneyCamera(route)
        val world = camera.frame(landed, null, 2, false, false, 0)
        val pin = camera.frame(landed, 218, 3, true, true, 16, journal = true, homecoming = .1f)
        assertFalse(camera.overview)
        assertEquals(JourneyProjection.follow(route.mapPoints[218], 3, true), pin)
        val center = GeoPoint(-25.0, 179.0)
        val free = camera.frame(landed, null, 4, false, true, 32, explorer = center)
        assertFalse(camera.overview)
        assertEquals(JourneyProjection.explore(center, 4), free)
        assertSame(world, camera.frame(landed, null, 4, false, true, 48))
    }
}
