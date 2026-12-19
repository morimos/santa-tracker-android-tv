/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyMapTest {
    private val stops = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream()).stops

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
        for (stop in stops) {
            assertTrue(stop.id, world.x(stop.location.lng) in 495f..1540f)
            assertTrue(stop.id, world.y(stop.location.lat) in 165f..745f)
        }
        for (zoom in 1..4) {
            val view = JourneyProjection.follow(center, zoom, true)
            assertEquals(world.scale * (1 shl zoom), view.scale, .001f)
        }
        val takeoff = JourneyProjection.follow(stops.first().location, 2, true)
        assertTrue(takeoff.y(stops[1].location.lat) in 300f..700f)
    }

    @Test fun everySelectionAndPolarLimitClearsTheHudEvenWhileMoving() {
        val points = stops.map { it.location } + listOf(GeoPoint(90.0, -180.0), GeoPoint(-90.0, 180.0))
        var previous: JourneyProjection? = null
        for (panel in listOf(true, false)) for (zoom in 0..4) for (point in points) {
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
        val crossings = stops.zipWithNext().filter { (a, b) -> abs(a.location.lng - b.location.lng) > 180 }
        assertEquals(3, crossings.size)
        for ((a, b) in crossings) {
            var view = JourneyProjection.follow(a.location, 2, true)
            var previous = a.location.lng
            for (step in 1..240) {
                val here = a.location.interpolate(b.location, step / 240.0)
                val unrolled = longitudeNear(here.lng, a.location.lng)
                assertTrue(abs(unrolled - previous) < 3)
                val before = view.x(b.location.lng)
                view = JourneyProjection.follow(here, 2, true, view, 33L)
                assertTrue(abs(view.x(b.location.lng) - before) < 36f)
                previous = unrolled
            }
        }
    }
}
