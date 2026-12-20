// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.HomePhase
import com.google.android.apps.santatracker.tracker.JourneyForecast
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class NorthPoleDisplayTest {
    private val route = SantaRoute.read(File("../tracker/src/main/assets/tracker/route.tsv").inputStream())

    @Test fun theVillageClockKeepsDaysAndRoundsUpUntilTakeoff() {
        fun remaining(ms: Long) = countdown(route.at(-ms).remainingMs)
        assertEquals(listOf("300", "00", "00", "01"), remaining(300 * 86_400_000L + 1))
        assertEquals(listOf("01", "00", "00", "00"), remaining(86_400_000L))
        assertEquals(listOf("00", "00", "00", "11"), remaining(10_001L))
        assertEquals(listOf("00", "00", "00", "01"), remaining(1L))
    }

    @Test fun noApproachAnnouncementWhileTheSleighIsStillAtThePole() {
        val forecast = JourneyForecast(route)
        val oneMs = route.at(-1)
        val launch = route.at(0)
        for (city in 1 until route.stops.lastIndex) {
            val upcoming = forecast.forDisplay(city, -1, oneMs)
            assertEquals(HomePhase.UPCOMING, upcoming.phase)
            assertEquals(route.stops[city].arrival + 1, upcoming.remainingMs)
            assertEquals(forecast.at(city, 0, launch), forecast.forDisplay(city, 0, launch))
        }
        assertEquals(HomePhase.NEARBY, forecast.forDisplay(1, 0, launch).phase)
    }
}
