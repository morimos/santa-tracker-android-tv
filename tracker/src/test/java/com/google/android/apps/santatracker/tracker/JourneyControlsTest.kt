// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import org.junit.Assert.*
import org.junit.Test

class JourneyControlsTest {
    private val flight = JourneyFrame(GeoPoint(0.0, 0.0), 30.0, 8, false, 0, 0.0, 1000, false)

    @Test fun onlyVisitedStopsCanBeInspected() {
        val controls = JourneyControls()
        controls.browse(flight, -1)
        assertEquals(7, controls.selected)
        controls.browse(flight, 1)
        assertEquals(7, controls.selected)
        controls.browse(flight.copy(visiting = true), 1)
        assertEquals(8, controls.selected)
        assertTrue(controls.follow())
        assertFalse(controls.follow())
        controls.browse(flight, 1)
        assertEquals(0, controls.selected)
        controls.browse(flight, -1)
        assertEquals(0, controls.selected)
    }

    @Test fun previousFromAStopSelectsThePriorCity() {
        val controls = JourneyControls()
        val stop = flight.copy(visiting = true)
        controls.browse(stop, -1)
        assertEquals(7, controls.selected)
        controls.browse(stop, 1)
        assertEquals(8, controls.selected)
    }

    @Test fun clockJumpsNeverRevealFutureStops() {
        val controls = JourneyControls(6)
        controls.reconcile(flight)
        assertEquals(6, controls.selected)
        controls.reconcile(flight.copy(stopIndex = 1))
        assertNull(controls.selected)
        controls.browse(flight.copy(stopIndex = 1), -1)
        assertEquals(0, controls.selected)
    }

    @Test fun zoomAndPanelSurviveBrowsingAndFollow() {
        val controls = JourneyControls(null, 9, false)
        assertEquals(4, controls.zoom)
        repeat(8) { controls.zoomBy(-1) }
        assertEquals(0, controls.zoom)
        controls.zoomBy(1)
        controls.browse(flight, -1)
        controls.follow()
        assertEquals(1, controls.zoom)
        assertFalse(controls.panel)
    }
}
