// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class NextMarkerTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())

    @Test fun everyLegKeepsItsDestinationSeparateFromSantaEvenWhenItIsHome() {
        val marker = NextMarker()
        val badge = HomeMarker()
        for (panel in listOf(false, true)) {
            for (i in 1..route.stops.lastIndex) {
                val pole = i == route.stops.lastIndex
                val target = route.mapPoints[i]
                val arrival = route.stops[i].arrival
                val departure = route.stops[i - 1].departure
                for (time in listOf(departure + 2_000, arrival - 15_000, arrival - 1)) {
                    val frame = route.at(time)
                    val view = JourneyCamera(route).frame(frame, null, 2, panel, true, 0)
                    val x = view.x(target.lng)
                    val y = view.y(target.lat)
                    val sx = view.x(frame.position.lng)
                    val sy = view.y(frame.position.lat)
                    for (home in listOf(false, true)) {
                        if (pole && home) continue
                        val atHome = if (home) badge else null
                        if (home) assertTrue(badge.place(x, y, panel, sx, sy, sx, sy))
                        val label = "leg $i at $time panel=$panel home=$home"
                        assertTrue(label, marker.place(x, y, pole, sx, sy, panel, home, atHome))
                        assertEquals(pole, marker.pole)
                        assertEquals(x, marker.anchorX, 0f)
                        assertEquals(y, marker.anchorY, 0f)
                        assertTrue(label, abs(marker.x - sx) >= marker.halfWidth + 82f ||
                            abs(marker.centerY - sy) >= marker.halfHeight + 82f)
                        if (home) assertTrue(label, abs(marker.x - badge.x) >= marker.halfWidth + 30f ||
                            abs(marker.centerY - badge.y) >= marker.halfHeight + 30f)
                    }
                }
            }
        }
    }

    @Test fun labelsAndVisitedPinsLeaveRoomForTheNextPin() {
        val marker = NextMarker()
        assertTrue(marker.place(1330f, 340f, false, 1015f, 440f, true, false, null))
        assertTrue(marker.overlaps(1330f, 335f, 1f))
        assertFalse(marker.overlaps(1400f, 335f, 1f))
        val space = LabelSpace()
        space.reset(true, 1015f, 440f, 1015f, 440f, next = marker)
        val pins = JourneyPins(route.mapPoints)
        assertFalse(space.place(1340f, 315f, 85f, pins))
        assertTrue(space.place(1340f, 400f, 85f, pins))
    }

    @Test fun offscreenTargetsAreHiddenAndNearbyTargetsStayOnTheirSide() {
        val marker = NextMarker()
        assertFalse(marker.place(200f, 380f, false, 1015f, 440f, true, false, null))
        assertFalse(marker.place(900f, -10f, false, 1015f, 440f, true, false, null))
        for (dx in listOf(-25f, 25f)) {
            assertTrue(marker.place(1015f + dx, 435f, false, 1015f, 440f, true, false, null))
            assertTrue((marker.x - 1015f) * dx > 0)
        }
    }
}
