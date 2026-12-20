// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class NorthPoleMapTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())

    @Test fun allHomeCitiesFitTheOverviewWithoutCoveringTheCountdown() {
        val pole = route.at(-1)
        val marker = HomeMarker()
        val labels = LabelSpace()
        for (panel in listOf(false, true)) {
            val view = JourneyProjection.follow(pole.position, 0, panel)
            val x = view.x(pole.position.lng)
            val y = view.y(pole.position.lat)
            for (city in route.mapPoints.drop(1).dropLast(1)) {
                assertTrue(marker.place(view.x(city.lng), view.y(city.lat), panel, x, y, x, y, waiting = true))
                assertTrue(marker.x <= 1084f || marker.y >= 274f)
            }
            labels.reset(panel, x, y, x, y, waiting = true)
            assertFalse(labels.place(1300f, 170f, 95f, JourneyPins(route.mapPoints)))
        }
    }

    @Test fun poleZoomHasNoInspectionOrIdleTimeoutAndHandsOffOnlyOnce() {
        for (auto in listOf(false, true)) {
            val controls = JourneyControls(selected = 25, zoom = 0, panel = false, waiting = true)
            controls.automatic = auto
            assertNull(controls.selected)
            controls.interact(100, 0)
            controls.zoomBy(4)
            controls.browse(route.at(-1), 1)
            controls.updateIdle(30_000, true)
            assertEquals(4, controls.zoom)
            assertNull(controls.selected)
            assertFalse(controls.follow())
            controls.takeOff()
            assertEquals(2, controls.zoom)
            assertFalse(controls.panel)
            assertEquals(auto, controls.autoFollowing)
            controls.interact(40_000, 2)
            controls.zoomBy(-1)
            controls.takeOff()
            assertEquals(1, controls.zoom)
        }
    }

    @Test fun beforeTakeoffOnlyTheIceFloeIsReservedAtEveryManualZoom() {
        val camera = JourneyCamera(route)
        val pins = JourneyPins(route.mapPoints)
        val waiting = route.at(-1)
        val pole = route.mapPoints.first()
        var uptime = 0L
        for (panel in listOf(false, true)) for (auto in listOf(false, true)) for (zoom in 0..4) {
            uptime += 1_000L
            val view = camera.frame(waiting, null, zoom, panel, auto, uptime)
            assertEquals(zoom, camera.level)
            assertEquals(if (panel) 1015f else 800f, view.x(pole.lng), .01f)
            assertEquals(245f, view.y(pole.lat), .01f)
            pins.layout(view, zoom, waiting.visitedThrough, null)
            assertEquals(listOf(0), route.stops.indices.filter(pins::isVisible))
            waiting.forEachTrailLeg { _, _, _ -> fail("No flights before departure") }
        }
    }

    @Test fun polarProjectionContinuesIntoTheFirstFlightOnTheDepartureMillisecond() {
        val before = route.at(-1)
        val after = route.at(0)
        assertEquals(0, before.stopIndex)
        assertEquals(1, after.stopIndex)
        assertEquals(before.position, after.position)
        assertEquals(0L, after.gifts)
        assertEquals(0.0, after.distanceKm, 0.0)
        for (panel in listOf(false, true)) {
            val camera = JourneyCamera(route)
            val pole = camera.frame(before, null, 0, panel, true, 10_000)
            val launch = camera.frame(after, null, 2, panel, true, 10_033)
            assertEquals(pole.x(before.position.lng), launch.x(after.position.lng), .01f)
            assertEquals(pole.y(before.position.lat), launch.y(after.position.lat), .01f)
            assertTrue(launch.scale / pole.scale in .94f..1.06f)
            val first = route.mapPoints[1]
            assertTrue(launch.y(first.lat) in 300f..700f)
            camera.frame(route.at(10_000), null, 2, panel, true, 20_033)
            assertEquals(2, camera.level)
        }
    }
}
