// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class JourneyFactsTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val firstLandings = mapOf(
        6 to "nz", 15 to "au", 39 to "ru", 52 to "kr", 72 to "ph",
        144 to "kg", 196 to "lt", 200 to "fi", 218 to "de", 261 to "uk",
        265 to "is", 285 to "fr", 334 to "gr", 412 to "gh", 430 to "br",
        443 to "ar", 485 to "gt", 487 to "mx", 508 to "ca", 516 to "us"
    )
    private val ids = firstLandings.values.toSet()
    private val facts = JourneyFacts(route, ids)
    private val auckland = route.stops[6].arrival
    private val berlin = route.stops[218].arrival

    @Test fun onlyFirstLandingsUnlockAndPreviewAcrossAllSixHundredCities() {
        assertEquals(20, facts.total)
        assertEquals(602, route.stops.size)
        var count = 0
        for (i in 1 until route.stops.lastIndex) {
            val stop = route.stops[i]
            facts.update(route.at(stop.arrival - 1), stop.arrival - 1, true)
            assertEquals(count, facts.count)
            assertNull(facts.preview(stop.arrival - 1))
            facts.update(route.at(stop.arrival), stop.arrival, true)
            val expected = firstLandings[i]
            if (expected != null) count++
            assertEquals("stop $i", expected, facts.preview(stop.arrival))
            assertEquals(count, facts.count)
            assertFalse(facts.open)
        }
        assertEquals(20, facts.count)
        assertEquals("GB", route.stops[261].region)
        assertEquals("GT", route.stops[485].region)
    }

    @Test fun coldStartAndReviewRestoreOnlyReachedCountriesInReverseTravelOrder() {
        facts.update(route.at(berlin - 1), 0L, false)
        facts.show("de")
        assertEquals(8, facts.count)
        assertEquals("fi", facts.selected)
        val recap = JourneyFacts(route, ids)
        recap.update(route.at(JourneySchedule.DURATION_MS), 0L, true)
        assertNull(recap.preview(0L))
        assertEquals(20, recap.count)
        recap.show()
        for ((i, id) in firstLandings.values.reversed().withIndex()) {
            assertEquals(id, recap.selected)
            assertEquals(i + 1, recap.position)
            recap.step(1)
        }
        assertEquals("us", recap.selected)
        recap.step(-1)
        assertEquals("nz", recap.selected)
        recap.show("gt")
        assertEquals(4, recap.position)
        recap.close()
        recap.step(-1)
        assertFalse(recap.open)
        assertNull(recap.selected)
        assertEquals(0, recap.position)
    }

    @Test fun openCollectionHandlesEmptyFirstArrivalInsertionAndRewindWithoutLosingFocus() {
        facts.update(route.at(-1), 0L, true)
        facts.show()
        facts.step(1)
        assertTrue(facts.open)
        assertNull(facts.selected)
        assertEquals(0, facts.position)
        facts.update(route.at(auckland - 10), 10L, true)
        facts.update(route.at(auckland), 20L, true)
        assertNull(facts.preview(20L))
        facts.step(-1)
        assertEquals("nz", facts.selected)
        facts.update(route.at(berlin), 30L, true)
        assertEquals("nz", facts.selected)
        assertEquals(9, facts.position)
        facts.step(1)
        assertEquals("de", facts.selected)
        facts.update(route.at(berlin - 1), 40L, true)
        assertEquals("fi", facts.selected)
        facts.update(route.at(0), 50L, true)
        assertEquals(0, facts.count)
        assertNull(facts.selected)
    }

    @Test fun previewUsesUptimeAndEndsBeforeTheFiveSecondPostcard() {
        facts.update(route.at(berlin - 33), 100L, true)
        facts.update(route.at(berlin), 133L, true)
        facts.update(route.at(berlin + 33), 166L, true)
        assertEquals("de", facts.preview(4_132L))
        assertNull(facts.preview(4_133L))
        facts.update(route.at(berlin + 5_000), 5_133L, true)
        assertNull(facts.preview(5_133L))
    }

    @Test fun joiningAtTouchdownCanPreviewButJoiningMidVisitCannot() {
        facts.update(route.at(berlin + 750), 100L, true)
        assertEquals("de", facts.preview(100L))
        assertNull(facts.preview(3_350L))
        val late = JourneyFacts(route, ids)
        late.update(route.at(berlin + 3_001), 0L, true)
        assertEquals(9, late.count)
        assertNull(late.preview(0L))
    }

    @Test fun slowFirstFrameOnlyShowsTheRemainingPartOfTheArrivalPreview() {
        facts.update(route.at(berlin + 2_400), 10_000L, true)
        assertEquals("de", facts.preview(10_000L))
        assertEquals("de", facts.preview(11_599L))
        assertNull(facts.preview(11_600L))
        val lastChance = JourneyFacts(route, ids)
        lastChance.update(route.at(berlin + 3_000), 0L, true)
        assertEquals("de", lastChance.preview(999L))
        assertNull(lastChance.preview(1_000L))
    }

    @Test fun hidingOrOpeningTheReaderConsumesThePreview() {
        facts.update(route.at(auckland), 0L, true)
        assertEquals("nz", facts.preview(0L))
        facts.update(route.at(auckland + 10), 10L, false)
        facts.update(route.at(auckland + 20), 20L, true)
        assertNull(facts.preview(20L))
        facts.update(route.at(berlin - 1), 30L, true)
        facts.update(route.at(berlin), 31L, true)
        assertEquals("de", facts.preview(31L))
        facts.show()
        facts.close()
        assertNull(facts.preview(31L))
    }

    @Test fun hiddenArrivalsSeeksAndClockCorrectionsNeverReplayMissedCards() {
        facts.update(route.at(auckland - 1), 1L, true)
        facts.update(route.at(auckland), 2L, false)
        facts.update(route.at(auckland + 10), 12L, true)
        assertNull(facts.preview(12L))
        facts.update(route.at(berlin), 13L, true)
        assertEquals(9, facts.count)
        assertNull(facts.preview(13L))
        facts.update(route.at(berlin - 1), 14L, true)
        facts.update(route.at(berlin), 15L, true)
        assertNull(facts.preview(15L))
        val uk = route.stops[261].arrival
        facts.update(route.at(uk - 1), 20L, true)
        facts.update(route.at(uk), 5_020L, true)
        assertNull(facts.preview(5_020L))
        assertEquals(10, facts.count)
    }
}
