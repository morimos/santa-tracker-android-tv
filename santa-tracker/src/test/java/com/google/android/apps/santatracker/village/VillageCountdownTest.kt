package com.google.android.apps.santatracker.village

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class VillageCountdownTest {
    private fun at(utc: String) = VillageCountdown.at(Instant.parse(utc))

    @Test fun showsLastSecondRightUpToTakeoff() {
        val clock = at("2026-12-24T09:59:59.999Z")
        assertNull(clock.greeting)
        assertEquals(1L, clock.remainingMillis)
        assertEquals(listOf("00", "00", "00", "01"), countdown(clock.remainingMillis))
    }

    @Test fun departureIsTheSameInstantInEveryTimeZone() {
        val clock = at("2026-12-20T10:00:00Z")
        assertEquals(Instant.parse("2026-12-24T10:00:00Z"), clock.departure)
        assertTrue(clock.description(ZoneId.of("Europe/Berlin")).contains("24. Dezember 2026 um 11:00"))
        assertTrue(clock.description(ZoneOffset.ofHours(14)).contains("25. Dezember 2026 um 00:00"))
    }

    @Test fun departureKeepsVillageAvailableWithoutAStaleCountdown() {
        val clock = at("2026-12-24T10:00:00Z")
        assertEquals("Gute Reise!", clock.greeting)
        assertEquals(0L, clock.remainingMillis)
        assertEquals("Gute Reise!", at("2026-12-25T10:59:59.999Z").description(ZoneOffset.UTC))
    }

    @Test fun endOfJourneyShowsGreetingUntilNewYear() {
        assertEquals("Frohes Fest!", at("2026-12-25T11:00:00Z").greeting)
        assertEquals("Frohes Fest!", at("2026-12-31T23:59:59.999Z").greeting)
    }

    @Test fun newYearRecomputesDeadlineIncludingLeapDays() {
        val regular = at("2027-01-01T00:00:00Z")
        val leap = at("2028-01-01T00:00:00Z")
        assertNull(regular.greeting)
        assertNull(leap.greeting)
        assertEquals(Instant.parse("2027-12-24T10:00:00Z"), regular.departure)
        assertEquals(86_400_000L, leap.remainingMillis - regular.remainingMillis)
    }

    @Test fun changingTheSystemClockCanReturnToCountdown() {
        assertEquals("Gute Reise!", at("2026-12-24T15:00:00Z").greeting)
        val earlier = at("2026-12-24T09:00:00Z")
        assertNull(earlier.greeting)
        assertEquals(3_600_000L, earlier.remainingMillis)
    }
}
