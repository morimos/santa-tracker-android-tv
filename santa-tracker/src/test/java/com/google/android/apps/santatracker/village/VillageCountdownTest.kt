package com.google.android.apps.santatracker.village

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class VillageCountdownTest {
    private fun at(utc: String) = VillageCountdown.at(Instant.parse(utc))

    @Test fun polePreviewBeginsOnDecemberFirstInTheTvTimeZone() {
        for (zone in listOf(ZoneId.of("Europe/Berlin"), ZoneOffset.ofHours(-12), ZoneOffset.ofHours(14))) {
            val midnight = java.time.LocalDate.of(2026, 12, 1).atStartOfDay(zone).toInstant()
            val earlier = VillageCountdown.at(midnight.minusMillis(1), zone)
            assertTrue(earlier.waiting)
            assertFalse(earlier.polePreview)
            val start = VillageCountdown.at(midnight, zone)
            assertTrue(start.polePreview)
            assertEquals(earlier.departure, start.departure)
            assertEquals(earlier.remainingMillis - 1, start.remainingMillis)
            assertTrue(VillageCountdown.at(start.departure.minusMillis(1), zone).polePreview)
            assertFalse(VillageCountdown.at(start.departure, zone).polePreview)
        }
    }

    @Test fun localDecemberDoesNotOpenNextSeasonsPreviewAfterTheUtcYearChange() {
        val zone = ZoneOffset.ofHours(-12)
        assertFalse(VillageCountdown.at(Instant.parse("2026-12-31T23:59:59Z"), zone).polePreview)
        val newYear = VillageCountdown.at(Instant.parse("2027-01-01T00:00:00Z"), zone)
        assertTrue(newYear.waiting)
        assertFalse(newYear.polePreview)
        assertTrue(VillageCountdown.at(Instant.parse("2027-12-01T12:00:00Z"), zone).polePreview)
    }

    @Test fun showsLastSecondRightUpToTakeoff() {
        val clock = at("2026-12-24T09:59:59.999Z")
        assertNull(clock.greetingKey)
        assertEquals(1L, clock.remainingMillis)
        assertEquals(listOf("00", "00", "00", "01"), countdown(clock.remainingMillis))
    }

    @Test fun departureIsTheSameInstantInEveryTimeZone() {
        val clock = at("2026-12-20T10:00:00Z")
        assertEquals(Instant.parse("2026-12-24T10:00:00Z"), clock.departure)
        assertTrue(clock.departureDate(ZoneId.of("Europe/Berlin"), java.util.Locale.GERMAN).contains("24. Dezember 2026 um 11:00"))
        assertTrue(clock.departureDate(ZoneOffset.ofHours(14), java.util.Locale.GERMAN).contains("25. Dezember 2026 um 00:00"))
    }

    @Test fun departureKeepsVillageAvailableWithoutAStaleCountdown() {
        val clock = at("2026-12-24T10:00:00Z")
        assertEquals("voyage", clock.greetingKey)
        assertEquals(0L, clock.remainingMillis)
        assertEquals("voyage", at("2026-12-25T10:59:59.999Z").greetingKey)
    }

    @Test fun endOfJourneyShowsGreetingUntilNewYear() {
        assertEquals("holidays", at("2026-12-25T11:00:00Z").greetingKey)
        assertEquals("holidays", at("2026-12-31T23:59:59.999Z").greetingKey)
    }

    @Test fun newYearRecomputesDeadlineIncludingLeapDays() {
        val regular = at("2027-01-01T00:00:00Z")
        val leap = at("2028-01-01T00:00:00Z")
        assertNull(regular.greetingKey)
        assertNull(leap.greetingKey)
        assertEquals(Instant.parse("2027-12-24T10:00:00Z"), regular.departure)
        assertEquals(86_400_000L, leap.remainingMillis - regular.remainingMillis)
    }

    @Test fun changingTheSystemClockCanReturnToCountdown() {
        assertEquals("voyage", at("2026-12-24T15:00:00Z").greetingKey)
        val earlier = at("2026-12-24T09:00:00Z")
        assertNull(earlier.greetingKey)
        assertEquals(3_600_000L, earlier.remainingMillis)
    }
}
