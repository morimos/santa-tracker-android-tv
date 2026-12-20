// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class HomecomingTest {
    private val landing = Instant.parse("2026-12-25T11:00:00Z")
    private val clock = VillageCountdown.at(landing)
    private val departure = clock.departure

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
