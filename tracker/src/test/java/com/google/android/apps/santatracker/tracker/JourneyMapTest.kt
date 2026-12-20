/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyMapTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val points = route.mapPoints

    @Test fun projectedRingsAndMarkersUseTheSameNorthUpLatitudes() {
        assertEquals(0f, atlasLatitude(0f), .00001f)
        assertEquals(45f, atlasLatitude(-50.498986f), .00001f)
        assertEquals(-85.05113f, atlasLatitude(180f), .00001f)
        val view = JourneyProjection.follow(GeoPoint(45.0, 0.0), 2, true)
        assertEquals(440f, view.y(atlasLatitude(-50.498986f).toDouble()), .001f)
        assertTrue(view.y(50.0) < view.y(40.0))
        assertTrue(view.x(-10.0) < view.x(10.0))
    }

    @Test fun overviewFitsTheRouteBesideThePanelAndZoomDoublesDetail() {
        val center = GeoPoint(0.0, 0.0)
        val world = JourneyProjection.follow(center, 0, true)
        for (point in points) {
            assertTrue(world.x(point.lng) in 495f..1540f)
            assertTrue(world.y(point.lat) in 165f..745f)
        }
        for (zoom in 1..4) {
            val view = JourneyProjection.follow(center, zoom, true)
            assertEquals(world.scale * (1 shl zoom), view.scale, .001f)
        }
        val takeoff = JourneyProjection.follow(points.first(), 0, true)
        assertTrue(takeoff.y(points[1].lat) in 300f..700f)
        val full = JourneyProjection.follow(center, 0, false)
        assertTrue(full.y(90.0) - 40f > 108f)
        assertTrue(full.y(-90.0) < 770f)
    }

    @Test fun polarFlightsKeepTheTrailMarkerAndSelectedPinOnTheSameMeridian() {
        val end = JourneySchedule.DURATION_MS
        assertEquals(GeoPoint(90.0, -157.47502), points.first())
        assertEquals(GeoPoint(90.0, -170.7025), points.last())
        assertEquals(points.first(), route.at(-1).position)
        assertEquals(points.last(), route.at(end).position)
        assertEquals(180.0, route.at(0).heading, 0.0)
        assertEquals(0.0, route.at(end - 1).heading, 0.0)
        assertEquals(45.992435, route.at(450_000).position.lat, 1E-7)
        assertEquals(9_786.84975, route.at(900_000).distanceKm, .00001)
        assertEquals(37.86097, route.at(89_502_500).position.lat, 1E-7)
        for (i in listOf(1, points.lastIndex)) {
            val start = route.stops[i - 1].departure
            val duration = route.stops[i].arrival - start
            val from = points[i - 1]
            val to = points[i]
            var view = JourneyProjection.follow(from, 2, true)
            for (step in 0..100) {
                val here = route.at(start + duration * step / 100).position
                assertEquals(from.interpolate(to, step / 100.0), here)
                assertEquals(from.lng, here.lng, 0.0)
                view = JourneyProjection.follow(here, 2, true, view, 33L)
                assertEquals(view.anchorX, view.x(to.lng), .001f)
            }
        }
    }

    @Test fun everySelectionAndPolarLimitClearsTheHudEvenWhileMoving() {
        val targets = points + listOf(GeoPoint(90.0, -180.0), GeoPoint(-90.0, 180.0))
        var previous: JourneyProjection? = null
        for (panel in listOf(true, false)) for (zoom in 0..4) for (point in targets) {
            val moving = JourneyProjection.follow(point, zoom, panel, previous, 16L)
            val anchor = if (panel) 1015f else 800f
            assertTrue(abs(moving.x(point.lng) - anchor) <= 230.01f)
            assertTrue(moving.y(point.lat) in 244.99f..628.01f)
            val resumed = JourneyProjection.follow(point, zoom, panel, moving, 5000L)
            assertEquals(anchor, resumed.x(point.lng), .001f)
            assertTrue(resumed.y(point.lat) in 244.99f..628.01f)
            previous = moving
        }
    }

    @Test fun cameraAndTrailStayContinuousInBothDirectionsAcrossTheDateLine() {
        val (tonga, fiji) = points.zipWithNext().single { (a, b) -> abs(a.lng - b.lng) > 180 }
        for ((a, b) in listOf(tonga to fiji, fiji to tonga)) {
            var view = JourneyProjection.follow(a, 2, true)
            var previous = a.lng
            for (step in 1..240) {
                val here = a.interpolate(b, step / 240.0)
                val unrolled = longitudeNear(here.lng, a.lng)
                assertTrue(abs(unrolled - previous) < 3)
                val before = view.x(b.lng)
                view = JourneyProjection.follow(here, 2, true, view, 33L)
                assertTrue(abs(view.x(b.lng) - before) < 36f)
                previous = unrolled
            }
        }
    }
}
