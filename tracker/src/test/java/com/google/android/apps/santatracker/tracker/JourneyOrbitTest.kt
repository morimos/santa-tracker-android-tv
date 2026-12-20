// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

class JourneyOrbitTest {
    @Test fun twoEasedHalfTurnsEndExactlyNorthAtFourSeconds() {
        val orbit = JourneyOrbit()
        assertFalse(orbit.active)
        orbit.start(42_000L)
        assertEquals(0f, orbit.bearing(42_000L), 0f)
        var previous = 0f
        for (elapsed in 0L until 4000L step 125L) {
            val angle = orbit.bearing(42_000L + elapsed)
            assertTrue(orbit.active)
            assertTrue(angle >= previous && angle < 360f)
            when (elapsed) {
                500L -> assertTrue(angle < 45f)
                1000L -> assertEquals(90f, angle, .001f)
                2000L -> assertEquals(180f, angle, 0f)
                3000L -> assertEquals(270f, angle, .001f)
            }
            previous = angle
        }
        assertEquals(0f, orbit.bearing(46_000L), 0f)
        assertFalse(orbit.active)
    }

    @Test fun cancellationAndFrameStallsNeverReplayOldTurns() {
        val orbit = JourneyOrbit()
        orbit.start(0)
        assertEquals(180f, orbit.bearing(2_000), 0f)
        orbit.cancel()
        assertFalse(orbit.active)
        assertEquals(0f, orbit.bearing(2_300), 0f)
        orbit.start(2_500)
        assertEquals(90f, orbit.bearing(3_500), .001f)
        assertEquals(0f, orbit.bearing(90_000), 0f)
        assertFalse(orbit.active)
    }

    @Test fun quarterTurnFacesEastAndKeepsWrappedPinsOnTheShortSide() {
        val santa = GeoPoint(15.0, 179.75)
        val east = GeoPoint(15.0, -179.75)
        val north = GeoPoint(15.5, 179.75)
        val live = JourneyProjection.follow(santa, 4, true)
        val view = live.orbit(santa, 90f)
        assertEquals(view.pivotX, view.x(east), .001f)
        assertEquals(view.pivotY - view.scale / 2, view.y(east), .001f)
        assertEquals(view.pivotX - view.scale / 2, view.x(north), .001f)
        assertEquals(view.pivotY, view.y(north), .001f)
        assertEquals(live.x(east), view.x(east.lng), 0f)
        assertEquals(live.y(north), view.y(north.lat), 0f)
        assertSame(live, live.orbit(santa, 0f))
    }

    @Test fun theLiveSleighStaysFixedThroughoutTakeoffVisitsAndLanding() {
        val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
        val camera = JourneyCamera(route)
        val end = JourneySchedule.DURATION_MS
        for (start in listOf(0L, route.stops[1].arrival - 2_000L, end - 4_000L)) {
            for (elapsed in 0L until 4_000L step 100L) {
                val frame = route.at(start + elapsed)
                val live = camera.frame(frame, null, 2, true, true, start + elapsed)
                val view = live.orbit(frame.position, elapsed * .09f)
                assertEquals(live.x(frame.position), view.x(frame.position), .001f)
                assertEquals(live.y(frame.position), view.y(frame.position), .001f)
                assertEquals(0f, live.bearing, 0f)
            }
        }
    }

    @Test fun everyCornerHasAtlasCoverageEvenBesideThePanelAndNearEitherPole() {
        for (zoom in 0..4) for (panel in listOf(false, true)) {
            val scale = JourneyProjection.scaleFor(zoom.toDouble(), panel)
            val view = JourneyProjection(179.9, 0.0, scale, if (panel) 1015f else 800f)
            for (dx in listOf(-230.0, 230.0)) for (dy in listOf(-195.0, 188.0)) {
                val santa = GeoPoint(-dy / scale, longitudeNear(view.lng + dx / scale, 0.0))
                for (degrees in 0 until 360 step 15) {
                    val shot = view.orbit(santa, degrees.toFloat())
                    val a = Math.toRadians(degrees.toDouble())
                    for (x in listOf(0.0, 1600.0)) for (y in listOf(0.0, 900.0)) {
                        // Undo the canvas turn to locate this TV corner in the source atlas.
                        val u = x - shot.pivotX
                        val v = y - shot.pivotY
                        val px = (shot.pivotX + u * cos(a) - v * sin(a)).toFloat()
                        val py = (shot.pivotY + u * sin(a) + v * cos(a)).toFloat()
                        assertTrue(px in shot.left..shot.right && py in shot.top..shot.bottom)
                        val copy = shot.worldAt(px)
                        assertTrue(copy in shot.worldAt(shot.left)..shot.worldAt(shot.right))
                        val center = shot.x(0.0) + copy * 360f * scale
                        assertEquals(center, px, 180f * scale + .001f)
                    }
                }
            }
        }
    }
}
