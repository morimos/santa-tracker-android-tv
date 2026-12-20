// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import org.junit.Assert.*
import org.junit.Test

class JourneyOrbitControlsTest {
    @Test fun startWaitsForMenuDismissalAndDoesNotRepeat() {
        val controls = JourneyControls()
        controls.requestOrbit()
        assertFalse(controls.updateOrbit(1_000, false))
        assertFalse(controls.orbiting)
        assertTrue(controls.updateOrbit(3_000, true))
        assertTrue(controls.orbiting)
        controls.requestOrbit()
        assertFalse(controls.updateOrbit(5_000, true))
        assertEquals(180f, controls.bearing, 0f)
        assertFalse(controls.updateOrbit(7_000, true))
        assertFalse(controls.orbiting)
        assertEquals(0f, controls.bearing, 0f)
        assertTrue(controls.autoFollowing)
    }

    @Test fun aTurnNeverOverridesAnotherMapMode() {
        val explorer = JourneyControls().apply { explore(0, 3) }
        val returning = JourneyControls(selected = 2).apply { follow() }
        for (c in listOf(explorer, returning, JourneyControls(waiting = true), JourneyControls(selected = 0))) {
            assertFalse(c.canOrbit)
            c.requestOrbit()
            assertFalse(c.updateOrbit(2_000, true))
            assertFalse(c.orbiting)
        }
    }

    @Test fun manualZoomDoesNotExpireDuringATurnAndArrowsCancelImmediately() {
        val controls = JourneyControls()
        controls.interact(0)
        controls.zoomBy(1)
        controls.updateIdle(19_500, true)
        controls.requestOrbit()
        assertTrue(controls.updateOrbit(19_550, true))
        controls.updateIdle(21_550, true)
        controls.updateOrbit(21_550, true)
        assertEquals(3, controls.zoom)
        assertEquals(0, controls.countdownSeconds)
        assertTrue(controls.orbiting)
        controls.interact(21_600)
        controls.zoomBy(1)
        assertFalse(controls.orbiting)
        assertEquals(0f, controls.bearing, 0f)
        assertEquals(4, controls.zoom)
    }

    @Test fun backAndFocusLossDoNotReplayAGreetingOrChangeSettings() {
        val controls = JourneyControls(zoom = 1, panel = false).apply { automatic = false }
        controls.requestOrbit()
        controls.cancelOrbit()
        assertFalse(controls.updateOrbit(0, true))
        for (back in listOf(true, false)) {
            controls.requestOrbit()
            assertTrue(controls.updateOrbit(1_000, true))
            controls.updateOrbit(2_000, true)
            if (back) controls.cancelOrbit() else controls.updateOrbit(2_100, false)
            assertFalse(controls.updateOrbit(2_200, true))
            assertFalse(controls.orbiting)
            assertEquals(0f, controls.bearing, 0f)
            assertEquals(1, controls.zoom)
            assertFalse(controls.automatic)
            assertFalse(controls.panel)
        }
    }
}
