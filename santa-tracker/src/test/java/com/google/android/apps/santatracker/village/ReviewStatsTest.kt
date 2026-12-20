// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.JourneySchedule
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewStatsTest {
    private val data = File("../tracker/src/main/assets/tracker")
    private val route = SantaRoute.read(data.resolve("route.tsv").inputStream())

    @Test fun germanTotalsIncludeTheFlightHomeAndCountEachDestinationOnce() {
        val mail = JourneyMailbox(route, data.resolve("postcards/index.tsv").inputStream())
        mail.update(route.at(JourneySchedule.DURATION_MS))
        val stats = ReviewStats(route, mail, JourneySchedule.start(2026), Locale.GERMAN, "Std.")
        assertEquals("2026", stats.year)
        assertEquals("600", stats.cities)
        assertEquals("8.000.000.000", stats.gifts)
        assertEquals("298.223 km", stats.distance)
        assertEquals("25 Std.", stats.duration)
        assertEquals("190", stats.cards)
        assertEquals("410", stats.notes)
    }

    @Test fun yearAndMailBreakdownFollowTheSelectedJourneyAndPostcardIndex() {
        val mail = JourneyMailbox(route, "id\tcity\tregion\tpostcard\n".byteInputStream())
        mail.update(route.at(JourneySchedule.DURATION_MS))
        val stats = ReviewStats(route, mail, JourneySchedule.start(2028), Locale.ENGLISH, "Hrs")
        assertEquals("2028", stats.year)
        assertEquals("8,000,000,000", stats.gifts)
        assertEquals("298,223 km", stats.distance)
        assertEquals("25 Hrs", stats.duration)
        assertEquals("0", stats.cards)
        assertEquals(stats.cities, stats.notes)
    }
}
