// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class CinemaPremiereTimingTest {
    private val cue = CinemaPremiereTiming

    @Test fun titleAndGreetingOnlyAppearOnClosedCurtains() {
        assertEquals(1f, cue.title(0), 0f)
        assertEquals(1f, cue.opening(CinemaReel.INTRO), 0f)
        assertEquals(1f, cue.closing(0), 0f)
        assertEquals(1f, cue.greeting(2300), 0f)
        assertEquals(0f, cue.greeting(CinemaReel.OUTRO), 0f)
        for (ms in 0L..CinemaReel.INTRO step 10) {
            assertEquals(0f, cue.opening(ms) * cue.title(ms), 0f)
            assertEquals(0f, cue.closing(ms) * cue.greeting(ms), 0f)
        }
    }

    @Test fun leaderCountsThreeTwoOneBeforeRevealingTheFirstPicture() {
        val ticks = listOf(0L, 1700L, 2699L, 2700L, 3699L, 3700L, 4699L, CinemaReel.INTRO)
        assertEquals(listOf(3, 3, 3, 2, 2, 1, 1, 1), ticks.map { 3 - (cue.leaderMs(it) / 1000).toInt() })
        assertEquals(0f, cue.iris(4700), 0f)
        assertEquals(.5f, cue.iris(4850), .001f)
        assertEquals(1f, cue.iris(CinemaReel.INTRO), 0f)
    }

    @Test fun dissolveNeverBlacksOutAndLeavesNoOutgoingEdges() {
        assertEquals(1f, cue.outgoing(0), 0f)
        assertEquals(0f, cue.incoming(0), 0f)
        for (ms in 0L..650L step 5) {
            val combined = cue.incoming(ms) + cue.outgoing(ms) * (1f - cue.incoming(ms))
            assertTrue(combined > .9f)
        }
        assertEquals(0f, cue.outgoing(650), 0f)
        assertEquals(1f, cue.incoming(650), 0f)
    }
}
