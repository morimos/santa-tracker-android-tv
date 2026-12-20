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

    @Test fun itineraryContainsSixHundredDistinctDestinationsBetweenTheTwoPolarStops() {
        val stops = route.stops
        assertEquals(602, stops.size)
        assertEquals(GeoPoint(90.0, 0.0), stops.first().location)
        assertEquals(stops.first().location, stops.last().location)
        val cities = stops.subList(1, stops.lastIndex)
        assertEquals(600, cities.map { it.id.toLong() }.toSet().size)
        assertEquals(217, cities.map { it.region }.toSet().size)
        cities.forEach { ZoneId.of(it.zone) }
        assertEquals("4030939", stops[1].id)
        assertEquals("1850147", stops[46].id)
        assertEquals("Tokyo", stops[46].city)
        assertEquals("Tokio", stops[46].cityDe)
        assertEquals(9_830_000L, stops[46].arrival)
        assertEquals("5128581", stops[521].id)
        assertEquals(74_290_000L, stops[521].arrival)
        assertEquals("5881576", stops[600].id)
        assertEquals(88_975_000L, stops[600].arrival)
        assertEquals(89_005_000L, stops[600].departure)
        assertFalse(table.readText().contains("://"))
    }

    @Test fun germanyRunsFromBerlinToAachenAtTheSameLocalTimeEveryChristmas() {
        val germany = route.stops.filter { it.region == "DE" }
        assertEquals(route.stops.subList(218, 254), germany)
        assertTrue(germany.all { it.zone == "Europe/Berlin" })
        val berlin = germany.first()
        val aachen = germany.last()
        assertEquals("2950159", berlin.id)
        assertEquals(GeoPoint(52.52437, 13.41053), berlin.location)
        assertEquals(90_000L, route.at(34_200_000).remainingMs)
        assertEquals(218, route.at(34_200_000).stopIndex)
        assertEquals("München", route.stops[234].cityDe)
        assertEquals("3247449", aachen.id)
        for (year in listOf(2026, 2027, 2028)) {
            val start = JourneySchedule.start(year).atZone(ZoneId.of(berlin.zone))
            assertEquals(LocalDateTime.of(year, 12, 24, 20, 30),
                start.plusSeconds(berlin.arrival / 1000).toLocalDateTime())
            assertEquals(LocalDateTime.of(year, 12, 24, 21, 39, 20),
                start.plusSeconds(aachen.departure / 1000).toLocalDateTime())
        }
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
        assertEquals(900_000L, flight.remainingMs)
        assertEquals(0L, flight.gifts)
        assertEquals(0.0, flight.distanceKm, 0.0)

        val end = JourneySchedule.DURATION_MS
        assertFalse(route.at(end - 1).finished)
        val home = route.at(end)
        assertTrue(home.finished)
        assertTrue(home.visiting)
        assertEquals(route.stops.lastIndex, home.stopIndex)
        assertEquals(90.0, home.position.lat, 0.0)
        assertEquals(0L, home.remainingMs)
        assertEquals(8_000_000_000L, home.gifts)
        assertEquals(home.gifts, route.at(89_005_000).gifts)
        assertEquals(298_222.50264, home.distanceKm, 0.00001)
        assertEquals(home, route.at(Long.MAX_VALUE))
        assertEquals(flight, route.at(0))
    }

    @Test fun markerAndTrailFollowTheShortGreatCircleAcrossTheDateLine() {
        val middle = route.at(1_660_000)
        assertEquals("Suva", route.stops[middle.stopIndex].city)
        assertEquals(-19.66490936, middle.position.lat, 1E-7)
        assertEquals(-178.41772092, middle.position.lng, 1E-7)
        assertEquals(295.45553704, middle.heading, 1E-7)
        val p = GeoPoint(0.0, 179.0)
        assertEquals(p, p.interpolate(p, 0.5))
        assertEquals(180.0, kotlin.math.abs(p.interpolate(GeoPoint(0.0, -179.0), 0.5).lng), 1E-9)
    }

    @Test fun deliversThirtyPercentInFlightAndSeventyAtTheStopEvenAfterSeeking() {
        val visit = route.at(915_000)
        assertEquals(350_897L, visit.gifts)
        assertEquals(15_000L, visit.remainingMs)
        assertTrue(visit.visiting)
        assertEquals(route.stops[1].location, visit.position)
        assertEquals(80_976L, route.at(450_000).gifts)
        assertEquals(161_952L, route.at(900_000).gifts)
        assertEquals(539_841L, route.at(930_000).gifts)
        assertEquals(visit, route.at(915_000))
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

    @Test fun everyFlightIsHalfwayAlongItsArcAtHalfTime() {
        for ((start, end) in route.stops.zipWithNext()) {
            val middle = route.at((start.departure + end.arrival) / 2)
            assertFalse(middle.visiting)
            assertTrue(middle.heading >= 0.0 && middle.heading < 360.0)
            val halfDistance = start.location.distanceTo(end.location) / 2
            assertEquals(halfDistance, start.location.distanceTo(middle.position), 1E-7)
            assertEquals(halfDistance, middle.position.distanceTo(end.location), 1E-7)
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
        fun corrupt(row: Int, column: String, value: String) {
            val lines = text.lines().toMutableList()
            val fields = lines[row + 1].split('\t').toMutableList()
            fields[lines.first().split('\t').indexOf(column)] = value
            lines[row + 1] = fields.joinToString("\t")
            invalid(lines.joinToString("\n"))
        }
        corrupt(0, "lng", "1")
        corrupt(1, "id", route.stops[2].id)
        corrupt(1, "id", "kiritimati")
        corrupt(1, "city", "London\textra")
        corrupt(1, "cityDe", "")
        corrupt(1, "region", "ki")
        corrupt(1, "zone", "Pacific")
        corrupt(1, "lat", "NaN")
        corrupt(1, "lat", "90")
        corrupt(1, "lng", "-181")
        corrupt(1, "arrivalMs", "0")
        corrupt(1, "departureMs", "900000")
        corrupt(1, "departureMs", "1295000")
        corrupt(1, "presents", route.stops[2].presents.toString())
        corrupt(600, "departureMs", "90000000")
        corrupt(601, "arrivalMs", "90000001")
        corrupt(601, "presents", "8000000001")
        invalid(text.trimEnd().substringBeforeLast('\n'))
    }
}
