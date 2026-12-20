// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.SantaRoute
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class VillageArrivalTest {
    private val route = SantaRoute.read(File("../tracker/src/main/assets/tracker/route.tsv").inputStream())
    private val berlin = route.stops.single { it.id == "2950159" }
    private val apia = route.stops.single { it.id == "4035413" }
    private val minute = 60_000L

    private fun preview(id: String?) = VillageArrival(route, id, "Soon", "About {{hours}} hours")
    private fun VillageArrival.at(time: Long) = estimate(time, route.at(time))

    @Test fun onlyConfirmedCitiesOnThisRouteCanReplaceTheDistance() {
        for (id in listOf(null, "", "unknown", route.stops.first().id, route.stops.last().id)) {
            assertNull(preview(id).at(0L))
        }
        val village = preview(berlin.id)
        assertNull(village.at(-1L))
        assertNull(village.at(route.stops.last().arrival))
    }

    @Test fun changingOrClearingTheCityAffectsTheNextPreviewAtTheSameInstant() {
        val now = apia.arrival
        assertTrue(route.at(now).visiting)
        assertTrue(route.at(now).remainingMs < minute)
        assertNull(preview(apia.id).at(now))
        assertEquals("About 9 hours", preview(berlin.id).at(now))
        assertNull(preview(null).at(now))
    }

    @Test fun selectedCityThresholdsSurviveExactTiesAndClockJumps() {
        val village = preview(berlin.id)
        fun before(remaining: Long) = village.at(berlin.arrival - remaining)
        assertEquals("About 2½ hours", before(135 * minute + 1))
        assertEquals("About 2 hours", before(135 * minute))
        assertEquals("About 1½ hours", before(90 * minute))
        assertEquals("Soon", before(90 * minute - 1))
        assertEquals("Soon", before(10 * minute + 1))
        assertNull(before(10 * minute))
        assertNull(before(0L))
        assertNull(village.at(berlin.departure))
        assertEquals("Soon", before(10 * minute + 1))
    }
}
