// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import com.google.android.apps.santatracker.tracker.JourneyCameraMode.*
import org.junit.Assert.*
import org.junit.Test

class JourneyCameraModeTest {
    @Test fun anUpgradeKeepsTheOldSwitchUntilANewChoiceIsSaved() {
        assertEquals(CLASSIC, JourneyCameraMode.fromSaved(null))
        assertEquals(CLASSIC, JourneyCameraMode.fromSaved(null, true))
        assertEquals(OFF, JourneyCameraMode.fromSaved(null, false))
        assertEquals(OFF, JourneyCameraMode.fromSaved("unknown", false))
        for (old in listOf(false, true)) {
            assertEquals(OFF, JourneyCameraMode.fromSaved("off", old))
            assertEquals(CLASSIC, JourneyCameraMode.fromSaved("classic", old))
            assertEquals(DYNAMIC, JourneyCameraMode.fromSaved("dynamic", old))
        }
    }

    @Test fun switchingToFixedZoomKeepsTheDisplayedLevelWithoutCompoundingStopZoom() {
        val controls = JourneyControls(zoom = 2)
        assertEquals(CLASSIC, controls.cameraMode)
        assertFalse(controls.dynamicFollowing)
        repeat(3) {
            controls.selectCamera(DYNAMIC, displayedZoom = 3)
            assertEquals(2, controls.zoom)
            assertTrue(controls.dynamicFollowing)
            controls.selectCamera(OFF, displayedZoom = 4)
            assertFalse(controls.automatic)
            assertFalse(controls.dynamicFollowing)
            assertEquals(4, controls.zoom)
            controls.selectCamera(CLASSIC)
            assertTrue(controls.autoFollowing)
            assertEquals(2, controls.zoom)
        }
    }

    @Test fun changingStyleDuringManualZoomKeepsTheOriginalIdleDeadline() {
        val controls = JourneyControls()
        controls.interact(100, 3)
        controls.zoomBy(1)
        controls.updateIdle(17_100, true)
        controls.selectCamera(DYNAMIC)
        assertEquals(4, controls.zoom)
        assertFalse(controls.dynamicFollowing)
        assertEquals(3, controls.countdownSeconds)
        controls.updateIdle(20_100, true)
        assertEquals(2, controls.zoom)
        assertTrue(controls.dynamicFollowing)
    }

    @Test fun theManualOrbitOwnsBothZeroBearingAndTheRestOfTheTurn() {
        val controls = JourneyControls(zoom = 0, waiting = true)
        controls.selectCamera(DYNAMIC)
        assertFalse(controls.dynamicFollowing)
        controls.takeOff()
        assertTrue(controls.dynamicFollowing)
        controls.requestOrbit()
        assertFalse(controls.dynamicFollowing)
        assertTrue(controls.updateOrbit(100, true))
        assertEquals(0f, controls.bearing, 0f)
        assertFalse(controls.dynamicFollowing)
        controls.updateOrbit(2_100, true)
        assertFalse(controls.dynamicFollowing)
        controls.updateOrbit(4_100, true)
        assertTrue(controls.dynamicFollowing)
    }

    @Test fun changingModeOnTheFreeMapKeepsTheReticleAndWaitsForTheGlide() {
        val controls = JourneyControls(selected = 3, zoom = 2)
        controls.selectCamera(DYNAMIC)
        assertFalse(controls.dynamicFollowing)
        controls.explore(0, 4)
        controls.selectCamera(OFF)
        controls.updateIdle(60_000, true)
        assertTrue(controls.exploring)
        controls.selectCamera(DYNAMIC)
        assertFalse(controls.dynamicFollowing)
        assertEquals(4, controls.zoom)
        assertTrue(controls.follow())
        assertEquals(2, controls.zoom)
        assertTrue(controls.autoFollowing)
        assertFalse(controls.dynamicFollowing)
        val view = JourneyProjection(120.0, 20.0, 16f, 800f)
        controls.returning!!.frame(view, view, 0L)
        controls.returning!!.frame(view, view, 2_000L)
        assertTrue(controls.dynamicFollowing)
    }
}
