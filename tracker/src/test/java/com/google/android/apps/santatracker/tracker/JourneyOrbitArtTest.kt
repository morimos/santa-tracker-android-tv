// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyOrbitArtTest {
    @Test fun flightUsesEachCameraRelativeDirectionAndReturnsToTheStartingSprite() {
        for (start in 0..7) {
            val heading = start * 45.0
            for (step in 0..8) {
                assertEquals((start + 8 - step) % 8, MarkerMotion.direction(heading, step * 45f))
            }
        }
        assertEquals(7, MarkerMotion.direction(0.0, 22.51f))
        assertEquals(0, MarkerMotion.direction(0.0, 22.5f))
    }

    @Test fun rotatedPinsReserveUprightBoundsForLabelsAcrossTheDateLine() {
        val santa = GeoPoint(0.0, 179.0)
        val view = JourneyProjection(179.0, 0.0, 40f, 800f).orbit(santa, 90f)
        val points = listOf(GeoPoint(90.0, 0.0), GeoPoint(0.0, -177.0))
        val pins = JourneyPins(points)
        pins.layout(view, 4, 1, null)
        assertTrue(pins.isVisible(1))
        pins.draw { index, x, y, _ ->
            assertEquals(1, index)
            assertEquals(800f, x, .001f)
            assertEquals(280f, y, .001f)
        }
        val labels = LabelSpace()
        labels.reset(false, 800f, 440f, 800f, 440f)
        assertFalse(labels.place(800f, 260f, 40f, pins))
        assertTrue(labels.place(960f, 440f, 40f, pins))
    }

    @Test fun activeTrailEndsOnTheMovingSleighOnEitherSideOfTheDateLine() {
        val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
        val end = (1..route.mapPoints.lastIndex).first {
            abs(route.mapPoints[it].lng - route.mapPoints[it - 1].lng) > 180.0
        }
        val arc = JourneyArc(route, end)
        val departure = route.stops[end - 1].departure
        val arrival = route.stops[end].arrival
        for (now in listOf(departure, (arrival + departure) / 2, arrival - 1)) {
            val frame = route.at(now)
            var lng = 0f
            arc.lineTo(frame) { x, _ -> lng = x }
            for (zoom in 0..4) for (degrees in 0..345 step 15) {
                val view = JourneyProjection.follow(frame.position, zoom, true)
                    .orbit(frame.position, degrees.toFloat())
                var hits = 0
                view.forEachTrailOrigin { origin ->
                    if (abs(origin + lng * view.scale - view.x(frame.position)) < .005f) hits++
                }
                assertEquals(1, hits)
            }
        }
    }

    @Test fun aHalfTurnAroundAnOffsetSleighBringsAnExtraWorldCopyOnScreen() {
        val view = JourneyProjection(179.0, 0.0, 1024f / 360f, 1015f)
            .orbit(GeoPoint(0.0, -118.0), 180f)
        val positions = mutableListOf<Float>()
        view.forEachTrailOrigin { origin ->
            // A westbound leg from -179° can end on the other side at -181°.
            val x = 2 * view.pivotX - (origin - 181f * view.scale)
            if (x in 0f..1600f) positions.add(x)
        }
        assertEquals(2, positions.size)
        assertEquals(1024f, abs(positions.first() - positions.last()), .001f)
    }
}
