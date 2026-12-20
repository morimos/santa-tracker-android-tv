// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class CompactDashboardTest {
    private val metric = CompactMetric()

    private fun alpha(remaining: Long, now: Long, animate: Boolean = true, accelerated: Boolean = false) =
        metric.countdownAlpha(remaining, now, animate, accelerated)

    @Test fun remainingTimeSetsThePhaseEvenWhenOpeningMidwayThroughALeg() {
        assertEquals(255, alpha(10_000, 321))
        assertEquals(0, alpha(9_999, 322, animate = false))
        assertEquals(0, alpha(5_000, 5_321, animate = false))
        assertEquals(255, alpha(4_999, 5_322, animate = false))
        assertEquals(255, alpha(1, 10_320))
    }

    @Test fun aVisibleChangeCrossfadesInTwoHundredMillisecondsInEitherDirection() {
        assertEquals(255, alpha(10_000, 100))
        assertEquals(255, alpha(9_999, 101))
        assertEquals(128, alpha(9_899, 201))
        assertEquals(0, alpha(9_799, 301))
        assertEquals(0, alpha(5_000, 5_100))
        assertEquals(0, alpha(4_999, 5_101))
        assertEquals(127, alpha(4_899, 5_201))
        assertEquals(255, alpha(4_799, 5_301))
    }

    @Test fun acceleratedTravelShowsGiftsAndResumingDoesNotReplayMissedFades() {
        assertEquals(255, alpha(1, 0))
        for (i in 1L..20L) {
            assertEquals(0, alpha(100_000 - 5_000 * i, i * 5, accelerated = true))
        }
        assertEquals(255, alpha(2_000, 900))
        assertEquals(0, alpha(5_500, 300))
    }

    @Test fun finalSecondsOfEveryFlightAndStopShowTheCountdown() {
        val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
        for (stop in route.stops.drop(1)) {
            val arrival = route.at(stop.arrival - 1)
            assertEquals(255, alpha(arrival.remainingMs, stop.arrival - 1, animate = false))
            if (stop.departure > stop.arrival) {
                val leaving = route.at(stop.departure - 1)
                assertEquals(255, alpha(leaving.remainingMs, stop.departure - 1, animate = false))
            }
        }
    }
}
