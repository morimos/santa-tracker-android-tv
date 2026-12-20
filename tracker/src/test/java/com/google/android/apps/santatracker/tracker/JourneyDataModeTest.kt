// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyDataModeTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())

    @Test fun preferenceIsStableAcrossRestartsAndUnknownValuesKeepTheDetailedView() {
        assertEquals(listOf("detailed", "compact", "chronicle", "off"), JourneyDataMode.entries.map { it.id })
        assertEquals(JourneyDataMode.DETAILED, JourneyDataMode.fromSaved(null))
        assertEquals(JourneyDataMode.DETAILED, JourneyDataMode.fromSaved("unknown"))
        for (mode in JourneyDataMode.entries) assertEquals(mode, JourneyDataMode.fromSaved(mode.id))
        val controls = JourneyControls()
        assertTrue(controls.panel)
        assertFalse(controls.compact)
        assertFalse(controls.chronicle)
        controls.dataMode = JourneyDataMode.OFF
        assertFalse(controls.panel)
        assertFalse(controls.compact)
        assertFalse(controls.chronicle)
    }

    @Test fun chronicleResumesAfterInspectionWithoutChangingCameraOrRemoteFocus() {
        val controls = JourneyControls(waiting = true)
        controls.dataMode = JourneyDataMode.fromSaved("chronicle")
        controls.selectCamera(JourneyCameraMode.DYNAMIC)
        assertFalse(controls.chronicle)
        controls.takeOff()
        assertTrue(controls.chronicle)
        assertTrue(controls.panel)
        assertFalse(controls.compact)
        assertTrue(controls.dynamicFollowing)
        controls.interact(1_000L)
        controls.browse(route.at(route.stops[218].arrival), -1)
        assertEquals(217, controls.selected)
        assertFalse(controls.chronicle)
        assertTrue(controls.panel)
        controls.updateIdle(21_000L, active = true)
        assertNull(controls.selected)
        assertTrue(controls.chronicle)
        controls.explore(30_000L, 3)
        assertFalse(controls.chronicle)
        assertTrue(controls.follow())
        assertTrue(controls.chronicle)
        assertEquals(JourneyCameraMode.DYNAMIC, controls.cameraMode)
        controls.selectCamera(JourneyCameraMode.OFF)
        assertTrue(controls.chronicle)
        assertEquals(JourneyDataMode.CHRONICLE, controls.dataMode)
        assertFalse(controls.follow())
    }

    @Test fun preflightAndBrowsingKeepTheirDetailsWithoutLosingTheFlightPreference() {
        val controls = JourneyControls(waiting = true)
        controls.dataMode = JourneyDataMode.COMPACT
        assertTrue(controls.panel)
        assertFalse(controls.compact)
        controls.takeOff()
        assertTrue(controls.compact)
        controls.browse(route.at(route.stops[218].arrival), -1)
        assertFalse(controls.compact)
        assertTrue(controls.panel)
        controls.follow()
        assertTrue(controls.compact)
        controls.explore(30_000L, 3)
        assertFalse(controls.compact)
        controls.follow()
        assertTrue(controls.compact)
        assertEquals(JourneyDataMode.COMPACT, controls.dataMode)
    }

    @Test fun compactModeKeepsTheSleighAboveTheStripAcrossZoomLevelsAndTurns() {
        val camera = JourneyCamera(route)
        var uptime = 0L
        for (index in listOf(1, 218, 350, 600, 601)) {
            val stop = route.stops[index]
            for (zoom in 0..4) {
                for (offset in listOf(-15_000L, -1L, 0L)) {
                    if (index == route.stops.lastIndex && offset == 0L) continue
                    val frame = route.at(stop.arrival + offset)
                    for (turn in listOf(0f, 90f, 180f, 270f)) {
                        uptime += 32
                        val view = camera.frame(frame, null, zoom, false, true, uptime,
                            dynamic = true, bearing = turn, compact = true)
                        assertTrue(view.x(frame.position) in 569f..1031f)
                        assertTrue(view.y(frame.position) in 224f..421f)
                    }
                }
            }
        }
    }

    @Test fun compactFlightLeavesRoomForSantaCaptionDestinationAndHomeOnEveryLeg() {
        val house = HomeMarker()
        val marker = NextMarker()
        for (index in 1..route.stops.lastIndex) {
            val stop = route.stops[index]
            val target = route.mapPoints[index]
            val pole = index == route.stops.lastIndex
            for (time in listOf(route.stops[index - 1].departure + 2_000, stop.arrival - 1)) {
                val frame = route.at(time)
                val view = JourneyCamera(route).frame(frame, null, 2, false, true, 0, compact = true)
                val sx = view.x(frame.position)
                val sy = view.y(frame.position)
                val x = view.x(target)
                val y = view.y(target)
                val label = "stop $index at $time"
                assertEquals(800f, view.anchorX, 0f)
                assertTrue(label, sy >= 220f && sy + 148f < 578f)
                val badge = if (pole) null else house
                if (badge != null) {
                    assertTrue(label, badge.place(x, y, false, sx, sy, sx, sy, compact = true))
                    assertTrue(label, abs(badge.x - 800f) > 406f || badge.y + 26f < 578f)
                }
                assertTrue(label, marker.place(x, y, pole, sx, sy, false, badge != null, badge, compact = true))
                assertTrue(label, abs(marker.x - 800f) > 380f + marker.halfWidth ||
                    marker.centerY + marker.halfHeight < 578f)
            }
        }
    }
}
