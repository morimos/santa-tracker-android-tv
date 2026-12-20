// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class JourneyReturnTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())

    @Test fun explorerAndPinShowFiveSecondsThenReturnAtTwenty() {
        for (explore in listOf(true, false)) {
            val controls = JourneyControls(zoom = 2)
            controls.interact(100, 3)
            controls.browse(route.at(route.stops[5].arrival), -1)
            if (explore) controls.explore(100, 3)
            assertEquals(explore, controls.selected == null)
            for ((offset, seconds) in listOf(14_999 to 0, 15_000 to 5, 15_999 to 5,
                    16_000 to 4, 17_000 to 3, 18_000 to 2, 19_000 to 1, 19_999 to 1)) {
                controls.updateIdle(100L + offset, true)
                assertEquals(seconds, controls.countdownSeconds)
                assertEquals(explore, controls.exploring)
                assertFalse(controls.autoFollowing)
                assertNull(controls.returning)
            }
            controls.updateIdle(20_100, true)
            assertFalse(controls.exploring)
            assertNull(controls.selected)
            assertEquals(2, controls.zoom)
            assertEquals(0, controls.countdownSeconds)
            assertTrue(controls.autoFollowing)
            assertNotNull(controls.returning)
        }
    }

    @Test fun pausingHidesAndFreezesCountdownAndInteractionRestartsIt() {
        val controls = JourneyControls()
        controls.explore(0, 4)
        controls.updateIdle(18_000, false)
        assertEquals(0, controls.countdownSeconds)
        controls.updateIdle(90_000, true)
        assertEquals(2, controls.countdownSeconds)
        controls.interact(91_999)
        controls.zoomBy(-1)
        assertEquals(0, controls.countdownSeconds)
        controls.updateIdle(111_998, true)
        assertEquals(1, controls.countdownSeconds)
        assertEquals(3, controls.zoom)
        controls.updateIdle(111_999, true)
        assertFalse(controls.exploring)
    }

    @Test fun manualCameraRestoresItsZoomAndNeverTimesOut() {
        val controls = JourneyControls(zoom = 1, panel = false)
        controls.automatic = false
        controls.zoomBy(1)
        controls.explore(0, 4)
        controls.updateIdle(90_000, true)
        assertTrue(controls.exploring)
        assertEquals(0, controls.countdownSeconds)
        assertEquals(2, controls.baseZoom)
        assertEquals(4, controls.zoom)
        controls.automatic = true
        controls.updateIdle(91_000, true)
        controls.updateIdle(110_000, true)
        assertEquals(1, controls.countdownSeconds)
        controls.automatic = false
        assertEquals(0, controls.countdownSeconds)
        assertEquals(4, controls.zoom)
        assertTrue(controls.follow())
        assertEquals(2, controls.zoom)
        assertFalse(controls.panel)
        assertFalse(controls.exploring)
        assertNotNull(controls.returning)
        controls.interact(111_000)
        assertNull(controls.returning)
    }

    @Test fun takeoffDoesNotInheritAnExplorerOrReturn() {
        val controls = JourneyControls(waiting = true)
        controls.explore(0, 4)
        assertFalse(controls.exploring)
        controls.takeOff()
        assertTrue(controls.autoFollowing)
        assertNull(controls.returning)
    }

    @Test fun glideJoinsTheMovingCameraExactlyAtTwoSeconds() {
        val controls = JourneyControls()
        val camera = JourneyCamera(route)
        val reference = JourneyCamera(route)
        val start = GeoPoint(-48.0, 0.0)
        val first = camera.frame(route.at(29_967), null, 4, false, false, 0, start)
        controls.explore(0, 4)
        assertTrue(controls.follow())
        for (t in 0L..2_100L step 50L) {
            val frame = route.at(30_000 + t)
            val actual = camera.frame(frame, null, controls.zoom, true, controls.autoFollowing, 33 + t,
                returning = controls.returning)
            val live = reference.frame(frame, null, 2, true, true, 33 + t)
            if (t == 0L) assertEquals(first, actual)
            if (t == 1_000L) {
                assertTrue(actual.scale < minOf(first.scale, live.scale))
                assertEquals((first.lat + live.lat) / 2, actual.lat, .001)
            }
            if (t < 2_000L) assertNotNull(controls.returning) else {
                assertNull(controls.returning)
                assertEquals(live, actual)
            }
        }
    }

    @Test fun dateLineAndMovingAntipodeKeepTheShortInitialDirection() {
        fun view(lng: Double) = JourneyProjection(lng, 10.0, 8f, 800f)
        val across = JourneyReturn()
        across.frame(view(179.0), view(-179.0), 0)
        val mid = across.frame(view(179.0), view(-179.0), 1_000)
        assertEquals(180.0, mid.lng, .001)
        assertEquals(8f, mid.scale, .001f)
        val opposite = JourneyReturn()
        opposite.frame(view(0.0), view(179.0), 0)
        assertEquals(90.5, opposite.frame(view(0.0), view(-179.0), 1_000).lng, .001)
    }

    @Test fun cancelOrReopenDuringReturnDoesNotPullMapAwayFromNewFocus() {
        val controls = JourneyControls()
        val camera = JourneyCamera(route)
        val flight = route.at(60_000)
        val start = GeoPoint(89.0, -30.0)
        controls.explore(0, 4)
        camera.frame(flight, null, 4, false, false, 0, start)
        controls.follow()
        controls.cancelReturn()
        assertEquals(JourneyProjection.follow(flight.position, 2, true),
            camera.frame(flight, null, 2, true, false, 33, returning = controls.returning))
        controls.explore(100, 3)
        camera.frame(flight, null, 3, false, false, 100, start)
        controls.follow()
        camera.frame(flight, null, 2, true, true, 133, returning = controls.returning)
        controls.explore(200, 1)
        assertNull(controls.returning)
        val point = GeoPoint(0.0, 130.0)
        assertEquals(JourneyProjection.explore(point, 1),
            camera.frame(flight, null, 1, false, false, 200, point, controls.returning))
    }
}
