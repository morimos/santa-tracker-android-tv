// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchFinaleTest {
    private fun at(ms: Long) = launchMoment(ms, fromClock = true, animate = true)

    @Test fun occupiesExactlyTheTenSecondsBeforeTheUtcDeparture() {
        val start = Instant.parse("2026-12-24T10:00:00Z")
        fun village(ms: Long) = at(VillageCountdown.at(start.minusMillis(ms)).remainingMillis)
        assertNull(village(10_001))
        assertEquals(10, village(10_000)!!.seconds)
        assertEquals(1, village(1)!!.seconds)
        assertNull(village(0))
        assertNull(at(-1))
    }

    @Test fun neverShowsZeroOrElevenAndRoundsExactlyLikeTheSmallClock() {
        for (second in 1..10) {
            val boundary = second * 1_000L
            for (ms in listOf(boundary, boundary - 1, boundary - 999)) {
                assertEquals(second, at(ms)!!.seconds)
                assertEquals(countdown(ms).last().toInt(), at(ms)!!.seconds)
            }
        }
        assertEquals(1f, at(10_000)!!.roll, 0f)
    }

    @Test fun entryDurationsDependOnOriginAndMotionPreference() {
        assertEquals(0f, at(10_000)!!.entrance, 0f)
        assertEquals(.5f, at(9_710)!!.entrance, 0f)
        assertEquals(1f, at(9_420)!!.entrance, 0f)
        assertEquals(.5f, launchMoment(9_775, fromClock = false, animate = true)!!.entrance, 0f)
        assertEquals(1f, launchMoment(9_550, fromClock = false, animate = true)!!.entrance, 0f)
        assertEquals(.5f, launchMoment(9_925, fromClock = true, animate = false)!!.entrance, 0f)
        assertEquals(1f, launchMoment(9_850, fromClock = true, animate = false)!!.entrance, 0f)
    }

    @Test fun skippedFramesAndClockChangesRejoinTheCurrentRollWithoutReplayingEntry() {
        assertEquals(LaunchMoment(9, 1f, 0f), at(9_000))
        assertEquals(LaunchMoment(2, 1f, .5f), at(1_700))
        assertEquals(LaunchMoment(1, 1f, 1f), at(400))
        assertEquals(LaunchMoment(7, 1f, .5f), at(6_700))
        assertEquals(LaunchMoment(7, 1f, 1f), launchMoment(6_700, fromClock = true, animate = false))
    }
}
