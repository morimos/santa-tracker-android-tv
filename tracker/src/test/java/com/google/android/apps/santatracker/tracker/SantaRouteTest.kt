/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.tracker

import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class SantaRouteTest {
    private val table = File("src/main/assets/tracker/route.tsv")
    private val route = SantaRoute.read(table.inputStream())

    @Test fun scheduleUsesUtcEvenAcrossMidnightAndLeapYears() {
        val start = JourneySchedule.start(2026)
        assertEquals(Instant.parse("2026-12-24T10:00:00Z"), start)
        assertEquals(Instant.parse("2026-12-25T11:00:00Z"), start.plusMillis(JourneySchedule.DURATION_MS))
        assertEquals(LocalDateTime.parse("2026-12-24T11:00"), start.atZone(ZoneId.of("Europe/Berlin")).toLocalDateTime())
        assertEquals(LocalDateTime.parse("2026-12-25T00:00"), start.atOffset(ZoneOffset.ofHours(14)).toLocalDateTime())
        assertEquals(Instant.parse("2028-12-24T10:00:00Z"), JourneySchedule.start(2028))
    }

    @Test fun fixtureRetainsOnlyTheItineraryAndUsesLaunchRelativeMilliseconds() {
        val stops = route.stops
        assertEquals(366, stops.size)
        assertEquals(GeoPoint(84.6, 168.0), stops.first().location)
        assertEquals(RouteStop("sydney", "Sydney", "Australia", GeoPoint(-33.867139, 151.207114),
            11_280_000, 11_340_000, 146_084_997), stops[36])
        assertEquals("Hong Kong", stops.single { it.id == "kowloon" }.region)
        assertEquals("berlin", route.stops[route.at(47_280_000).stopIndex].id)
        assertEquals(4_672_056_352L, route.at(47_340_000).gifts)
        assertFalse(table.readText().contains("://"))
    }

    @Test fun takeoffAndLandingUseHalfOpenIntervals() {
        val waiting = route.at(-1)
        assertTrue(waiting.visiting)
        assertEquals(0, waiting.stopIndex)
        assertEquals(1L, waiting.remainingMs)

        val flight = route.at(0)
        assertEquals(1, flight.stopIndex)
        assertFalse(flight.visiting)
        assertEquals(waiting.position, flight.position)
        assertEquals(4_140_000L, flight.remainingMs)
        assertEquals(0L, flight.gifts)
        assertEquals(0.0, flight.distanceKm, 0.0)

        val end = JourneySchedule.DURATION_MS
        assertFalse(route.at(end - 1).finished)
        val home = route.at(end)
        assertTrue(home.finished)
        assertTrue(home.visiting)
        assertEquals(route.stops.lastIndex, home.stopIndex)
        assertEquals(waiting.position, home.position)
        assertEquals(0L, home.remainingMs)
        assertEquals(7_056_276_203L, home.gifts)
        assertEquals(338_708.44147, home.distanceKm, 0.00001)
        assertEquals(home, route.at(Long.MAX_VALUE))
        assertEquals(flight, route.at(0))
    }

    @Test fun markerAndTrailFollowTheShortGreatCircleAcrossTheDateLine() {
        val middle = route.at(2_070_000)
        assertEquals(74.63381848, middle.position.lat, 1E-7)
        assertEquals(-176.56155497, middle.position.lng, 1E-7)
        assertEquals(156.66882197, middle.heading, 1E-7)
        assertEquals(1_142.11536, middle.distanceKm, 0.00001)
        assertEquals(-177.85229938, route.at(4_260_000).position.lng, 1E-7)
        assertEquals(278.49694752, route.at(4_260_000).heading, 1E-7)
        assertEquals(-158.27197001, route.at(89_760_000).position.lng, 1E-7)
        val p = GeoPoint(0.0, 179.0)
        assertEquals(p, p.interpolate(p, 0.5))
        assertEquals(180.0, kotlin.math.abs(p.interpolate(GeoPoint(0.0, -179.0), 0.5).lng), 1E-9)
    }

    @Test fun deliversThirtyPercentInFlightAndSeventyAtTheStopEvenAfterSeeking() {
        val visit = route.at(4_170_000)
        assertEquals(30_170L, visit.gifts)
        assertEquals(30_000L, visit.remainingMs)
        assertTrue(visit.visiting)
        assertEquals(route.stops[1].location, visit.position)
        assertEquals(6_962L, route.at(2_070_000).gifts)
        assertEquals(13_925L, route.at(4_140_000).gifts)
        assertEquals(46_415L, route.at(4_200_000).gifts)
        assertEquals(visit, route.at(4_170_000))
    }

    @Test fun everyArrivalAndDepartureKeepsPositionDistanceAndGiftsContinuous() {
        for (i in 1 until route.stops.lastIndex) {
            val stop = route.stops[i]
            val before = route.at(stop.arrival - 1)
            val arrived = route.at(stop.arrival)
            val leaving = route.at(stop.departure - 1)
            val departed = route.at(stop.departure)
            assertEquals(i, before.stopIndex)
            assertFalse(before.visiting)
            assertEquals(1L, before.remainingMs)
            assertTrue(arrived.visiting && leaving.visiting)
            assertEquals(i, arrived.stopIndex)
            assertEquals(stop.departure - stop.arrival, arrived.remainingMs)
            assertEquals(1L, leaving.remainingMs)
            assertEquals(stop.location, arrived.position)
            assertEquals(stop.location, departed.position)
            assertEquals(arrived.distanceKm, departed.distanceKm, 1E-8)
            assertTrue(before.distanceKm <= arrived.distanceKm)
            assertTrue(before.gifts <= arrived.gifts && arrived.gifts <= leaving.gifts)
            assertTrue(leaving.gifts <= departed.gifts)
            assertEquals(stop.presents, departed.gifts)
            assertEquals(i + 1, departed.stopIndex)
            assertFalse(departed.visiting)
        }
    }

    @Test fun rejectsBadColumnsCoordinatesChronologyTotalsAndEndpoints() {
        val text = table.readText()
        fun invalid(bad: String) {
            assertNotEquals(text, bad)
            assertThrows(IllegalArgumentException::class.java) { SantaRoute.read(bad.byteInputStream()) }
        }
        invalid("")
        invalid(text.substringBefore('\n'))
        invalid(text.replaceFirst("Provideniya", ""))
        invalid(text.replaceFirst("Russia", "Russia\textra"))
        invalid(text.replaceFirst("provideniya", "anadyr"))
        invalid(text.replaceFirst("64.436249", "NaN"))
        invalid(text.replaceFirst("-173.233337", "-181"))
        invalid(text.replaceFirst("4140000", "0"))
        invalid(text.replaceFirst("4200000", "4140000"))
        invalid(text.replaceFirst("4200000", "4320000"))
        invalid(text.replaceFirst("46415", "999999"))
        invalid(text.replaceFirst("90000000", "90000001"))
        invalid(text.trimEnd().substringBeforeLast('\n'))
    }
}
