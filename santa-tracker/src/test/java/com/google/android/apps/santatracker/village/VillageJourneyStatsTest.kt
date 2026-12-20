// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class VillageJourneyStatsTest {
    @Test fun iconAndCityFitTogetherWithoutReachingTheCountdown() {
        for (phase in VillageJourneyPhase.values()) {
            for (width in listOf(14f, 85.75f, phase.cityWidth)) {
                val left = phase.iconLeft(width)
                val right = phase.cityCenter + width / 2f
                assertTrue(left >= 485f)
                assertTrue(right <= 815f)
                assertEquals(650f, (left + right) / 2f, .01f)
                assertEquals(10f, phase.cityCenter - width / 2f - left - phase.iconWidth, .01f)
            }
        }
    }

    @Test fun eachSymbolPairsTheStopWithTheCorrectTimer() {
        assertEquals("tracker_next_stop", VillageJourneyPhase.FLIGHT.heading)
        assertEquals("tracker_arriving_in", VillageJourneyPhase.FLIGHT.countdown)
        assertEquals("tracker_current_stop", VillageJourneyPhase.STOP.heading)
        assertEquals("tracker_departing_in", VillageJourneyPhase.STOP.countdown)
    }
}
