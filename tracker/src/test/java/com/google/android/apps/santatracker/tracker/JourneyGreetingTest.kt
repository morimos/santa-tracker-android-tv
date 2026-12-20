// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneyGreetingTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val events = JourneySoundEvents(route)
    private val first = route.stops[1]

    private fun step(ms: Long, manual: Boolean = false, playing: Boolean = false,
                     visible: Boolean = true, muted: Boolean = false, focused: Boolean = true) =
        events.update(visible, muted, focused, route.at(ms), ms, manual, playing)

    @Test fun firstVisibleFrameAfterMenuCanGreetInFlightAndAtAStop() {
        for ((time, cue) in listOf(10_000L to TrackerCue.FLIGHT,
                first.arrival + 1_000L to TrackerCue.ARRIVAL)) {
            assertFalse(step(time, visible = false))
            assertTrue(step(time + 33, manual = true))
            assertEquals(cue, events.cue)
            assertFalse(step(time + 66, manual = true, playing = true))
            assertFalse(step(time + 4_000))
            assertEquals(cue, events.cue)
            assertTrue(step(time + 5_000, manual = true))
        }
    }

    @Test fun crossingArrivalOrDepartureDuringALaughOnlySwitchesBells() {
        for ((time, cue) in listOf(first.arrival to TrackerCue.ARRIVAL,
                first.departure to TrackerCue.FLIGHT)) {
            assertTrue(step(time - 33, manual = true))
            assertFalse(step(time, playing = true))
            assertEquals(cue, events.cue)
            assertFalse(step(time + 33))
        }
    }

    @Test fun simultaneousManualAndScheduledRequestsConsumeOneBoundary() {
        assertTrue(step(0, manual = true))
        assertFalse(step(33))
        assertFalse(step(first.arrival - 33))
        assertTrue(step(first.arrival, manual = true))
        assertFalse(step(first.arrival + 33))
        assertFalse(step(first.departure - 33))
        assertTrue(step(first.departure))
    }

    @Test fun mutedHiddenAndUnfocusedRequestsNeverReplay() {
        assertFalse(step(5_000, manual = true, muted = true))
        assertFalse(step(5_033))
        assertFalse(step(5_066, manual = true, visible = false))
        assertFalse(step(5_099))
        events.interrupt()
        assertFalse(step(5_132, manual = true, focused = false))
        assertEquals(TrackerCue.QUIET, events.cue)
        assertFalse(step(5_165))
        assertEquals(TrackerCue.FLIGHT, events.cue)
    }

    @Test fun noManualGreetingAtThePoleOrWithoutAnActiveJourney() {
        assertFalse(step(-1, manual = true))
        assertFalse(events.update(true, false, true, null, 0, manualGreeting = true))
        assertFalse(step(JourneySchedule.DURATION_MS, manual = true))
        assertEquals(TrackerCue.QUIET, events.cue)
    }
}
