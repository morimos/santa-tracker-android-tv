// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import org.junit.Assert.*
import org.junit.Test

class JourneyCameraControlsTest {
    private val flight = JourneyFrame(GeoPoint(0.0, 0.0), 30.0, 8, false, 0, 0.0, 1000, false)

    @Test fun firstManualStepUsesTheDisplayedZoomAndResetsAtTwentySeconds() {
        val controls = JourneyControls(zoom = 2, panel = false)
        assertTrue(controls.automatic)
        assertTrue(controls.autoFollowing)
        assertFalse(controls.follow())
        controls.interact(100, displayedZoom = 3)
        assertFalse(controls.autoFollowing)
        controls.zoomBy(1)
        assertEquals(4, controls.zoom)
        assertEquals(2, controls.baseZoom)
        controls.updateIdle(20_099, true)
        assertEquals(4, controls.zoom)
        controls.updateIdle(20_100, true)
        assertEquals(2, controls.zoom)
        assertTrue(controls.autoFollowing)
        assertFalse(controls.panel)
        assertFalse(controls.follow())
    }

    @Test fun evenRepeatsAtTheBoundaryExtendAnInspectionAndKeepItsZoom() {
        val controls = JourneyControls()
        controls.interact(0, displayedZoom = 1)
        controls.browse(flight, 1)
        assertEquals(0, controls.selected)
        controls.interact(19_999, displayedZoom = 3)
        controls.browse(flight, -1)
        assertEquals(1, controls.zoom)
        controls.updateIdle(39_998, true)
        assertEquals(0, controls.selected)
        assertFalse(controls.autoFollowing)
        controls.updateIdle(39_999, true)
        assertNull(controls.selected)
        assertEquals(2, controls.zoom)
        assertTrue(controls.autoFollowing)
    }

    @Test fun inactiveWindowsDoNotCountAgainstTheDeadline() {
        val controls = JourneyControls(zoom = 0)
        controls.interact(0)
        controls.browse(flight, -1)
        controls.zoomBy(2)
        // Same gate for an options dialog, postcard, city picker and background activity.
        var now = 0L
        repeat(4) {
            now += 4_000L
            controls.updateIdle(now, false)
            controls.updateIdle(now + 60_000L, false)
            now += 150_000L
            controls.updateIdle(now, true)
        }
        controls.updateIdle(now + 3_999L, true)
        assertEquals(7, controls.selected)
        assertEquals(2, controls.zoom)
        controls.updateIdle(now + 4_000L, true)
        assertTrue(controls.autoFollowing)
        assertEquals(0, controls.zoom)
    }

    @Test fun restoredInspectionStartsTimingOnTheFirstActiveFrame() {
        val controls = JourneyControls(selected = 5, zoom = 3)
        assertFalse(controls.autoFollowing)
        controls.updateIdle(500, false)
        controls.updateIdle(90_000, true)
        controls.updateIdle(109_999, true)
        assertEquals(5, controls.selected)
        controls.updateIdle(110_000, true)
        assertEquals(3, controls.zoom)
        assertTrue(controls.autoFollowing)
    }

    @Test fun backImmediatelyClearsZoomAloneOrTogetherWithAnInspectedPin() {
        val controls = JourneyControls()
        controls.interact(0)
        controls.zoomBy(-1)
        assertTrue(controls.follow())
        assertTrue(controls.autoFollowing)
        assertEquals(2, controls.zoom)
        assertFalse(controls.follow())
        controls.interact(10_000, displayedZoom = 8)
        controls.browse(flight, -1)
        assertEquals(4, controls.zoom)
        assertTrue(controls.follow())
        assertNull(controls.selected)
        assertEquals(2, controls.zoom)
        assertFalse(controls.follow())
    }

    @Test fun manualModeRetainsFixedZoomAndNeverTimesOut() {
        val controls = JourneyControls()
        controls.automatic = false
        controls.interact(0, displayedZoom = 4)
        controls.zoomBy(-1)
        assertEquals(1, controls.zoom)
        assertFalse(controls.follow())
        controls.browse(flight, -1)
        controls.updateIdle(100_000, true)
        controls.updateIdle(200_000, true)
        assertEquals(7, controls.selected)
        assertTrue(controls.follow())
        assertEquals(1, controls.zoom)
        assertFalse(controls.autoFollowing)
    }

    @Test fun switchingOffKeepsTheCurrentZoomAndTurningOnRestartsTheDeadline() {
        val controls = JourneyControls()
        controls.interact(0)
        controls.browse(flight, -1)
        controls.zoomBy(1)
        controls.updateIdle(19_000, true)
        controls.automatic = false
        assertEquals(3, controls.baseZoom)
        controls.updateIdle(60_000, true)
        controls.automatic = true
        controls.updateIdle(60_000, true)
        controls.updateIdle(79_999, true)
        assertEquals(7, controls.selected)
        controls.updateIdle(80_000, true)
        assertTrue(controls.autoFollowing)
        assertEquals(2, controls.zoom)
    }

    @Test fun togglingAtAStopDoesNotCompoundTheVisitZoom() {
        val controls = JourneyControls()
        repeat(3) {
            controls.interact(0, displayedZoom = 3)
            controls.automatic = false
            assertEquals(3, controls.zoom)
            controls.automatic = true
            assertEquals(2, controls.zoom)
        }
    }

    @Test fun clockRewindDropsInvalidInspectionsAndRestoresTheBaseZoom() {
        val controls = JourneyControls()
        controls.interact(100, displayedZoom = 3)
        controls.browse(flight, -1)
        controls.reconcile(flight.copy(stopIndex = 1))
        assertTrue(controls.autoFollowing)
        assertEquals(2, controls.zoom)
    }
}
