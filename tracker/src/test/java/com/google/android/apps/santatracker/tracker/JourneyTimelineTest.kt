// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import com.google.android.apps.santatracker.tracker.JournalKind.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class JourneyTimelineTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val ids = "us mx gt ca ar br fi is uk gh fr de gr kg kr ru lt ph au nz".split(" ").toSet()
    private val berlin = 218
    private val timeline = JourneyTimeline(route, ids, berlin)
    private val entries = timeline.entries

    @Test fun everyArrivalIsUniqueAndMatchesTheFactReader() {
        assertEquals(638, entries.size)
        assertEquals(entries.size, entries.map { it.key }.distinct().size)
        assertTrue(entries.zipWithNext().all { (a, b) -> a.at <= b.at })
        val cities = entries.filter { it.kind == CITY }
        assertEquals((1..600).toList(), cities.map { it.stop })
        val facts = JourneyFacts(route, ids)
        val cards = entries.filter { it.kind == FACT }
        assertEquals(20, cards.size)
        var known = 0
        for (city in cities) {
            assertEquals(route.stops[city.stop].arrival, city.at)
            facts.update(route.at(city.at), city.at, false)
            if (facts.count > known) {
                facts.show()
                assertEquals(JournalEntry(FACT, city.stop, city.at, facts.selected), cards[known++])
                facts.close()
            }
        }
        assertEquals(cards.size, known)
        assertEquals(listOf(CITY, FACT, HOME), entries.filter { it.at == route.stops[berlin].arrival }.map { it.kind })
    }

    @Test fun clockSeeksAndColdStartsIncludeAllTiesButNeverUnlockThePreview() {
        assertEquals(0, timeline.count(route.at(Long.MIN_VALUE)))
        assertEquals(JournalEntry(TAKEOFF, 0, 0L), entries.first())
        assertEquals(1, timeline.count(route.at(0)))
        val end = JourneySchedule.DURATION_MS
        assertEquals(JournalEntry(RETURN, route.stops.lastIndex, end), entries.last())
        assertEquals(entries.size, timeline.count(route.at(Long.MAX_VALUE)))
        // Check the two sides of every release, deliberately stepping backwards after each seek.
        var released = 0
        for ((time, simultaneous) in entries.groupBy { it.at }) {
            assertEquals(released + simultaneous.size, timeline.count(route.at(time)))
            assertEquals(released, timeline.count(route.at(time - 1)))
            released += simultaneous.size
        }
        assertEquals(entries, JourneyTimeline(route, ids, berlin).entries)
    }

    @Test fun geographicLandingsFollowTheRouteAcrossIslandsAndTranscontinentalCountries() {
        val cities = route.stops.subList(1, route.stops.lastIndex)
        for (city in cities) assertNotNull(city.city, city.continent())
        assertEquals("AS", route.stops[183].continent()) // Ankara
        assertEquals("EU", route.stops[184].continent()) // Istanbul
        assertEquals("AF", route.stops[428].continent()) // Las Palmas
        assertEquals("OC", route.stops[595].continent()) // Hilo
        assertEquals(listOf("London (Kiritimati)", "Petropavlovsk-Kamchatsky", "Istanbul", "Tunis",
            "Fortaleza", "Panama City"), entries.filter { it.kind == CONTINENT }.map { route.stops[it.stop].city })
        val last = entries.single { it.kind == LAST_STOP }
        assertEquals(600, last.stop)
        assertEquals(route.stops[600].arrival, last.at)
    }

    @Test fun milestonesAgreeWithTheDisplayedGiftTotalToTheMillisecond() {
        val milestones = entries.filter { it.kind == GIFTS }
        assertEquals((1L..7L).map { it * 1_000_000_000L }, milestones.map { it.gifts })
        for (event in milestones) {
            val frame = route.at(event.at)
            assertEquals(frame.stopIndex, event.stop)
            assertTrue(route.at(event.at - 1).gifts < event.gifts)
            assertTrue(frame.gifts >= event.gifts)
        }
    }

    @Test fun personalMessagesOnlyAppearForAValidHomeAndAfterTakeoff() {
        val generic = entries.filterNot { it.kind == NEARBY || it.kind == HOME }
        for (home in listOf(null, -1, 0, route.stops.lastIndex, Int.MAX_VALUE)) {
            assertEquals(generic, JourneyTimeline(route, ids, home).entries)
        }
        val nearby = entries.single { it.kind == NEARBY }
        assertEquals(route.stops[berlin].arrival - 30 * 60_000L, nearby.at)
        assertEquals(route.at(nearby.at).stopIndex, nearby.stop)
        assertTrue(nearby.stop < berlin)
        val early = JourneyTimeline(route, ids, 1).entries
        assertFalse(early.any { it.kind == NEARBY })
        assertEquals(JournalEntry(HOME, 1, route.stops[1].arrival), early.single { it.kind == HOME })
        val finalHome = JourneyTimeline(route, ids, 600).entries
        assertEquals(listOf(CITY, HOME, LAST_STOP), finalHome.filter { it.at == route.stops[600].arrival }.map { it.kind })
    }
}
