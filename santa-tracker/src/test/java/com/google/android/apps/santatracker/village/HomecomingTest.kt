// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class HomecomingTest {
    private val landing = Instant.parse("2026-12-25T11:00:00Z")
    private val clock = VillageCountdown.at(landing)
    private val departure = clock.departure

    private fun restore(at: Instant, waiting: Boolean = false, review: Boolean = false,
                        sameSession: Boolean = true) =
        VillageCountdown.at(at).restoreTracker(departure.epochSecond, sameSession, waiting, review)

    @Test fun aRecreatedFlightEntersTheTimedFinaleOnlyOnce() {
        assertEquals(TrackerRestore.KEEP, restore(landing.minusMillis(1)))
        assertEquals(TrackerRestore.LAND, restore(landing))
        assertEquals(TrackerRestore.LAND, restore(landing.plusSeconds(30)))
        assertEquals(TrackerRestore.LAND, restore(landing, waiting = true))
        // A saved recap keeps its existing deadline, including no deadline after OK.
        assertEquals(TrackerRestore.KEEP, restore(landing, review = true))
        assertEquals(TrackerRestore.KEEP, restore(landing.plusSeconds(30), review = true))
    }

    @Test fun recreationNeverRestoresAnotherSeasonOrSession() {
        val january = Instant.parse("2027-01-01T00:00:00Z")
        assertEquals(TrackerRestore.KEEP, restore(january.minusMillis(1), review = true))
        assertEquals(TrackerRestore.EXIT, restore(january, review = true))
        assertEquals(TrackerRestore.EXIT, restore(january))
        assertEquals(TrackerRestore.EXIT, restore(Instant.parse("2027-12-25T11:00:00Z"), review = true))
        assertEquals(TrackerRestore.EXIT, restore(landing, sameSession = false))
    }

    @Test fun previewCanTakeOffButRewindsCloseTheOldMap() {
        assertEquals(TrackerRestore.KEEP, restore(departure.minusMillis(1), waiting = true))
        assertEquals(TrackerRestore.TAKE_OFF, restore(departure, waiting = true))
        assertEquals(TrackerRestore.KEEP, restore(departure))
        assertEquals(TrackerRestore.EXIT, restore(departure.minusMillis(1)))
        assertEquals(TrackerRestore.EXIT, restore(landing.minusMillis(1), review = true))
    }

    @Test fun reviewIsAvailableFromLandingUntilTheUtcYearChanges() {
        val recap = Homecoming()
        fun closed(time: Instant) = recap.shouldClose(VillageCountdown.at(time), departure, 0)
        assertTrue(closed(landing.minusMillis(1)))
        assertFalse(closed(landing))
        assertFalse(closed(Instant.parse("2026-12-31T23:59:59.999Z")))
        assertTrue(closed(Instant.parse("2027-01-01T00:00:00Z")))
        assertTrue(closed(Instant.parse("2027-12-25T11:00:00Z")))
    }

    @Test fun landingUsesElapsedTimeEvenWhenSimulatedTimeStops() {
        val recap = Homecoming(500L)
        assertTrue(recap.automatic)
        assertEquals(0f, recap.progress(500, true), 0f)
        assertEquals(0.5f, recap.progress(2_000, true), 0f)
        assertEquals(1f, recap.progress(3_500, true), 0f)
        assertEquals(1f, recap.progress(500, false), 0f)
        assertFalse(recap.shouldClose(clock, departure, 13_499))
        val restored = Homecoming(recap.startedAt)
        assertTrue(restored.shouldClose(clock, departure, 13_500))
        assertTrue(restored.shouldClose(clock, departure, 499))
    }

    @Test fun stayingAndReopeningSkipTheAnimationAndCancelTheDeadline() {
        for (recap in listOf(Homecoming(500L).apply { stay() }, Homecoming())) {
            assertFalse(recap.automatic)
            assertEquals(1f, recap.progress(501, true), 0f)
            assertFalse(recap.shouldClose(clock, departure, 500_000))
            assertTrue(recap.shouldClose(VillageCountdown.at(departure), departure, 500_000))
        }
    }
}
