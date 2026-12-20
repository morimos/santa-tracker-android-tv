/* SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.tracker

import org.junit.Assert.assertEquals
import org.junit.Test

class SantaArtTest {
    @Test fun headingsChooseTheNearestOfEightClockwiseSprites() {
        for (i in 0..7) {
            for (turn in -2..2) {
                val angle = 45.0 * i + turn * 360.0
                assertEquals(i, MarkerMotion.direction(angle - 22.5))
                assertEquals(i, MarkerMotion.direction(angle))
                assertEquals(i, MarkerMotion.direction(angle + 22.49))
                assertEquals((i + 1) % 8, MarkerMotion.direction(angle + 22.5))
            }
        }
        assertEquals(4, MarkerMotion.direction(Double.NaN))
    }

    @Test fun deliveryUsesTheTwoWebChimneys() {
        assertEquals(0, MarkerMotion.chimney(0.0))
        assertEquals(1, MarkerMotion.chimney(-45.2))
        assertEquals(0, MarkerMotion.chimney(46.99))
        assertEquals(1, MarkerMotion.chimney(361.0))
    }

    @Test fun layersFollowTheSixSecondWebCycle() {
        for (start in listOf(0L, 6_000_000_000L, -6000L)) {
            assertEquals(0f, MarkerMotion.lift(start, true), .001f)
            assertEquals(-6f, MarkerMotion.lift(start + 3300, false), .001f)
            assertEquals(8f, MarkerMotion.lift(start + 3900, true), .001f)
            assertEquals(7f, MarkerMotion.lift(start + 3900, false), .001f)
            assertEquals(1.5f, MarkerMotion.lift(start + 5700, false), .001f)
            assertEquals(0f, MarkerMotion.lift(start + 6000, false), .001f)
        }
    }

    @Test fun bellsAndArrivalRequireBothAudibilityAndFocus() {
        for (visiting in listOf(false, true)) {
            assertEquals(TrackerCue.QUIET, TrackerCue.forState(false, false, visiting))
            assertEquals(TrackerCue.QUIET, TrackerCue.forState(false, true, visiting))
            assertEquals(TrackerCue.QUIET, TrackerCue.forState(true, false, visiting))
        }
        assertEquals(TrackerCue.FLIGHT, TrackerCue.forState(true, true, false))
        assertEquals(TrackerCue.ARRIVAL, TrackerCue.forState(true, true, true))
    }
}
