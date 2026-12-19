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
        assertEquals(0, MarkerMotion.direction(Double.NaN))
    }

    @Test fun deliveryFramesLoopOnTheOriginalSixTickInterval() {
        for (i in 0..7) {
            assertEquals(i, MarkerMotion.delivery(i * 102L))
            assertEquals(i, MarkerMotion.delivery(i * 102L + 101L))
            assertEquals(i, MarkerMotion.delivery(816L * 3_000_000_000L + i * 102L))
        }
        assertEquals(0, MarkerMotion.delivery(816L))
        assertEquals(7, MarkerMotion.delivery(-1L))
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
