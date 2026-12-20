// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArrivalEstimateTest {
    private val minute = 60_000L
    private fun estimate(ms: Long?) = ArrivalEstimate.format(ms, "Soon", "About {{hours}} hours")

    @Test fun noCityOrAtMostTenMinutesShowsDistance() {
        assertNull(estimate(null))
        assertNull(estimate(-1))
        assertNull(estimate(0))
        assertNull(estimate(10 * minute))
        assertEquals("Soon", estimate(10 * minute + 1))
    }

    @Test fun theFirstNumericEstimateStartsAtNinetyMinutes() {
        assertEquals("Soon", estimate(90 * minute - 1))
        assertEquals("About 1½ hours", estimate(90 * minute))
    }

    @Test fun halfHourRoundingChangesJustAfterEachQuarterHourTie() {
        assertEquals("About 2 hours", estimate(135 * minute))
        assertEquals("About 2½ hours", estimate(135 * minute + 1))
        assertEquals("About 2½ hours", estimate(165 * minute))
        assertEquals("About 3 hours", estimate(165 * minute + 1))
    }

    @Test fun aLongFlightPreservesTheFullHoursAndLocalizedWordOrder() {
        assertEquals("24½ 時間", ArrivalEstimate.format(1470 * minute, "まもなく", "{{hours}} 時間"))
    }
}
