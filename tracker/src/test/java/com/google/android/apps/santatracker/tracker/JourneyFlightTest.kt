// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyFlightTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val tokyo = route.stops.indexOfFirst { it.city == "Tokyo" }

    private fun shot(at: Long, dynamic: Boolean = true) = JourneyCamera(route)
        .frame(route.at(at), null, 2, true, true, at, dynamic = dynamic)

    @Test fun shortFlightsStayLevelUntilTouchdownAndBothPolesRetainTheClassicView() {
        fun classic(t: Long) = assertEquals(shot(t, false), shot(t))
        classic(-1L)
        classic(JourneySchedule.DURATION_MS)
        for (i in 1..route.stops.lastIndex) {
            val start = route.stops[i - 1].departure
            val stop = route.stops[i]
            classic(start + 10_000)
            classic(stop.arrival - 15_000)
            classic(stop.arrival - 1)
            if (stop.arrival - start < 60_000L) {
                for (time in start until stop.arrival step 1_000L) classic(time)
            } else {
                assertTrue("No perspective on flight $i", shot(start + 20_000).tilt > 0f)
            }
        }
    }

    @Test fun everyCityGetsAStableLandingAndLevelsOutBeforeDeparture() {
        val cities = route.stops.subList(1, route.stops.lastIndex)
        assertEquals(600, cities.size)
        for (city in cities) {
            val label = city.city
            assertEquals(label, shot(city.arrival, false), shot(city.arrival))
            val close = shot(city.arrival + 2_000)
            assertEquals(label, 35f, close.tilt, .001f)
            assertTrue(label, close.scale > shot(city.arrival + 2_000, false).scale)
            assertEquals(label, close, shot(city.departure - 5_000))
            assertEquals(label, 17.5f, shot(city.departure - 2_500).tilt, .001f)
            assertEquals(label, shot(city.departure, false), shot(city.departure))
        }
    }

    @Test fun oneMinuteFlightPansForTenSecondsCatchesUpInFiveThenHolds() {
        val start = route.stops[tokyo - 1].departure
        assertEquals(60_000L, route.stops[tokyo].arrival - start)
        val full = shot(start + 20_000)
        assertTrue(full.scale > shot(start + 20_000, false).scale)
        assertTrue(abs(full.bearing) > 0f && full.tilt in 1f..35f)
        assertEquals(full.bearing / 2, shot(start + 15_000).bearing, .001f)
        assertTrue(abs(full.pivotX - full.anchorX) > .01f)
        val caught = shot(start + 25_000)
        assertEquals(caught.anchorX, caught.pivotX, .001f)
        assertEquals(full.bearing, caught.bearing, 0f)
        assertEquals(full.bearing, shot(start + 35_000).bearing, 0f)
        assertEquals(full.bearing / 2, shot(start + 40_000).bearing, .001f)
        assertEquals(0f, shot(start + 45_000).bearing, 0f)
    }

    @Test fun landingEasesToCloseUpAndReleasesBeforeTakeoff() {
        val stop = route.stops[tokyo]
        val close = shot(stop.arrival + 2_000)
        assertEquals(0f, shot(stop.arrival).bearing, 0f)
        assertEquals(close.bearing / 2, shot(stop.arrival + 1_000).bearing, .001f)
        assertTrue(abs(close.bearing) in 1f..45f)
        assertTrue(close.scale > shot(stop.arrival, false).scale)
        assertEquals(35f, close.tilt, 0f)
        assertEquals(close, shot(stop.departure - 5_000))
        assertEquals(close.tilt / 2, shot(stop.departure - 2_500).tilt, .001f)
        assertEquals(0f, shot(stop.departure - 1).bearing, .001f)
        assertEquals(shot(stop.departure, false), shot(stop.departure))
    }

    @Test fun longFlightsAlternateSmoothlyAndResumeAtTheScheduledAngle() {
        val camera = JourneyCamera(route)
        var previous = 0f
        for (at in 0L..route.stops[1].arrival step 100L) {
            val view = camera.frame(route.at(at), null, 2, false, true, at, dynamic = true)
            assertTrue("jump at $at", abs(view.bearing - previous) < 2f)
            assertTrue(view.tilt in 0f..35f)
            assertTrue(view.x(route.at(at).position) in 569.99f..1030.01f)
            if (at % 5_000L == 0L) assertEquals(shot(at).bearing, view.bearing, 0f)
            previous = view.bearing
        }
        assertNotEquals(shot(20_000).bearing, shot(60_000).bearing, .001f)
    }

    @Test fun manualControlSuppressesTheShotAndReentryTakesTwoSeconds() {
        val camera = JourneyCamera(route)
        val frame = route.at(route.stops[tokyo].arrival + 10_000)
        fun draw(t: Long, enabled: Boolean) =
            camera.frame(frame, null, 2, true, true, t, dynamic = enabled)
        val close = draw(0, true)
        val quiet = draw(100, false)
        assertEquals(0f, quiet.bearing, 0f)
        assertEquals(0f, quiet.tilt, 0f)
        assertEquals(90f, quiet.orbit(frame.position, 90f).bearing, 0f)
        assertEquals(0f, draw(4_100, true).tilt, 0f)
        assertEquals(close.tilt / 2, draw(5_100, true).tilt, .001f)
        assertEquals(close, draw(6_100, true))
    }

    @Test fun selectionExplorerAndReturnAreAlwaysLevel() {
        val frame = route.at(route.stops[tokyo].arrival + 6_000)
        val camera = JourneyCamera(route)
        fun level(view: JourneyProjection) {
            assertEquals(0f, view.bearing, 0f)
            assertEquals(0f, view.tilt, 0f)
        }
        level(camera.frame(frame, null, 2, true, false, 0, dynamic = true))
        level(camera.frame(frame, 2, 2, true, true, 3_000, dynamic = true))
        level(camera.frame(frame, null, 2, true, true, 6_000, frame.position, dynamic = true))
        val back = JourneyReturn()
        for (t in listOf(9_000L, 10_000L, 11_000L)) {
            level(camera.frame(frame, null, 2, true, true, t, returning = back, dynamic = true))
        }
    }
}
