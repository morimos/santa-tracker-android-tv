/* SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerSoundTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val events = JourneySoundEvents(route)
    private val first = route.stops[1]

    private fun step(ms: Long, visible: Boolean = true, muted: Boolean = false, focused: Boolean = true) =
        events.update(visible, muted, focused, route.at(ms), ms)

    @Test fun oneGreetingPerDepartureAndCityArrivalAcrossTheWholeRoute() {
        assertFalse(step(-1))
        assertEquals(TrackerCue.QUIET, events.cue)
        assertTrue(step(0))
        assertEquals(TrackerCue.FLIGHT, events.cue)
        assertFalse(step(33))
        for (i in 1 until route.stops.lastIndex) {
            val stop = route.stops[i]
            assertFalse(step(stop.arrival - 1))
            assertTrue(step(stop.arrival))
            assertEquals(TrackerCue.ARRIVAL, events.cue)
            assertFalse(step(stop.arrival + 33))
            assertFalse(step(stop.departure - 1))
            assertTrue(step(stop.departure))
            assertEquals(TrackerCue.FLIGHT, events.cue)
            assertFalse(step(stop.departure + 33))
        }
        assertFalse(step(JourneySchedule.DURATION_MS - 1))
        assertFalse(step(JourneySchedule.DURATION_MS))
        assertEquals(TrackerCue.QUIET, events.cue)
    }

    @Test fun launchCanWaitBrieflyForTheFirstWindowButNeverReplay() {
        assertFalse(step(0, visible = false, focused = false))
        assertTrue(step(3_000))
        assertFalse(step(3_000, visible = false))
        assertFalse(step(3_000))
        assertEquals(TrackerCue.FLIGHT, events.cue)
    }

    @Test fun joiningMidFlightOrMidVisitDoesNotTriggerAGreeting() {
        assertFalse(step(3_001))
        assertEquals(TrackerCue.FLIGHT, events.cue)
        assertFalse(events.update(false, false, false, null, 0L))
        assertEquals(TrackerCue.QUIET, events.cue)
        assertFalse(step(first.arrival))
        assertEquals(TrackerCue.ARRIVAL, events.cue)
        assertFalse(step(first.arrival + 33))
    }

    @Test fun mutingOpeningMenusAndLosingFocusConsumeMissedEvents() {
        assertFalse(step(0, muted = true))
        assertFalse(step(50))
        assertEquals(TrackerCue.FLIGHT, events.cue)
        assertFalse(step(first.arrival - 10))
        assertFalse(step(first.arrival, visible = false))
        assertEquals(TrackerCue.QUIET, events.cue)
        assertFalse(step(first.arrival + 33))
        assertFalse(step(first.departure - 10))
        events.interrupt()
        assertEquals(TrackerCue.QUIET, events.cue)
        assertFalse(step(first.departure))
        assertEquals(TrackerCue.FLIGHT, events.cue)
        assertFalse(step(route.stops[2].arrival - 10))
        assertFalse(step(route.stops[2].arrival, focused = false))
        assertFalse(step(route.stops[2].arrival + 33))
    }

    @Test fun briefStallsAreToleratedButSeeksAndClockCorrectionsAreSilent() {
        assertFalse(step(first.arrival - 1_500))
        assertTrue(step(first.arrival))
        assertFalse(step(first.arrival - 1))
        assertFalse(step(first.arrival))
        assertFalse(step(first.departure - 1_501))
        assertFalse(step(first.departure))
        assertFalse(step(route.stops[100].arrival))
        assertFalse(step(route.stops[100].departure - 33))
        assertTrue(step(route.stops[100].departure))
    }

    @Test fun acceleratedPreviewWithVisibilityGateClosedStaysSilent() {
        for (stop in route.stops) {
            assertFalse(step(stop.arrival, visible = false))
            assertFalse(step(stop.departure, visible = false))
            assertEquals(TrackerCue.QUIET, events.cue)
        }
    }
}
