// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class JourneyForecastTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val forecast = JourneyForecast(route)
    private val departure = JourneySchedule.start(2026)

    @Test fun prefersTheNamedCityOverOtherArrivalsInTheSameZone() {
        val expected = mapOf(
            "Europe/Berlin" to "Berlin", "Asia/Tokyo" to "Tokyo", "America/New_York" to "New York City",
            "Europe/Zurich" to "Zürich", "Europe/London" to "London",
            "America/Argentina/Cordoba" to "Córdoba (Argentina)", "Asia/Ho_Chi_Minh" to "Ho Chi Minh City",
            "Europe/Kiev" to "Kyiv", "Asia/Calcutta" to "Kolkata", "Pacific/Fiji" to "Nadi"
        )
        for ((zone, city) in expected) {
            val index = forecast.suggest(ZoneId.of(zone), departure)
            assertEquals(zone, city, route.stops[index].city)
        }
    }

    @Test fun everyNamedRouteZoneSelectsOneOfItsOwnCities() {
        for (zone in route.stops.map { it.zone }.toSet() - "UTC") {
            val index = forecast.suggest(ZoneId.of(zone), departure)
            assertTrue(index in 1..600)
            assertEquals(zone, route.stops[index].zone)
        }
    }

    @Test fun fixedOffsetsUseTheClosestOffsetThenLocalChristmasMidnight() {
        for (year in listOf(2026, 2028)) {
            val start = JourneySchedule.start(year)
            fun suggest(offset: String) = forecast.suggest(ZoneOffset.of(offset), start)
            assertEquals(1, suggest("+14:00"))
            assertEquals(600, suggest("-12:00"))
            assertEquals("Bari", route.stops[suggest("+01:00")].city)
            assertEquals("São Tomé", route.stops[suggest("Z")].city)
            assertEquals("Dili", route.stops[suggest("+08:45")].city)
        }
    }

    @Test fun unknownRouteZonesDoNotWinAndTiesKeepTravelOrder() {
        val custom = listOf(
            "id\tcity\tcityDe\tregion\tzone\tlat\tlng\tarrivalMs\tdepartureMs\tpresents",
            "takeoff\tPole\tPol\tZZ\tUTC\t90\t0\t0\t0\t0",
            "1\tA\tA\tGH\tAfrica/Accra\t5\t0\t50370000\t50380000\t1",
            "2\tB\tB\tGH\tUnknown/Newer\t6\t0\t50400000\t50410000\t2",
            "3\tC\tC\tGH\tAfrica/Accra\t7\t0\t50430000\t50440000\t3",
            "landing\tPole\tPol\tZZ\tUTC\t90\t0\t90000000\t90000000\t3"
        ).joinToString("\n")
        val sample = JourneyForecast(SantaRoute.read(custom.byteInputStream()))
        assertEquals(1, sample.suggest(ZoneOffset.UTC, departure))
        assertEquals(1, sample.suggest(ZoneId.of("Africa/Accra"), departure))
    }

    @Test fun savedChoicesResolveOnlyExactGeoNamesIdsOfCities() {
        for (i in 1..600) assertEquals(i, forecast.find(route.stops[i].id))
        for (id in listOf(null, "", "takeoff", "landing", "0", "Berlin", "2950159 ", "02950159", "-1")) {
            assertNull(forecast.find(id))
        }
        for (index in listOf(-1, 0, 601, 602)) {
            assertThrows(IllegalArgumentException::class.java) { forecast.at(index, 0, route.at(0)) }
        }
    }

    @Test fun phaseAndCountdownAreExactAtEveryBoundaryAndAfterSeekingBackwards() {
        val stop = route.stops[218]
        fun at(ms: Long) = forecast.at(218, ms, route.at(ms))
        assertEquals(HomePhase.UPCOMING, at(stop.arrival - 1_800_001).phase)
        val nearby = at(stop.arrival - 1_800_000)
        assertEquals(HomePhase.NEARBY, nearby.phase)
        assertEquals(1_800_000L, nearby.remainingMs)
        assertEquals(1L, at(stop.arrival - 1).remainingMs)
        assertEquals(HomeArrival(0.0, 0, HomePhase.HERE), at(stop.arrival))
        assertEquals(HomePhase.HERE, at(stop.departure - 1).phase)
        assertEquals(HomeArrival(0.0, 0, HomePhase.VISITED), at(stop.departure))
        assertEquals(0L, at(Long.MAX_VALUE).remainingMs)
        assertEquals(Long.MAX_VALUE, at(Long.MIN_VALUE).remainingMs)
        assertEquals(nearby, at(stop.arrival - 1_800_000))
    }

    @Test fun distanceTracksTheLivePositionAcrossTheDateLineAndAfterAVisit() {
        fun km(i: Int, ms: Long) = forecast.at(i, ms, route.at(ms)).distanceKm
        assertEquals(4_167.105815, km(218, 0), 1E-6)
        assertEquals(746.076114, km(4, route.stops[3].arrival), 1E-6)
        assertEquals(373.038057, km(4, 1_660_000), 1E-6)
        assertEquals(0.0, km(4, route.stops[4].arrival), 0.0)
        assertEquals(27.215742, km(218, route.stops[219].arrival), 1E-6)
    }
}
