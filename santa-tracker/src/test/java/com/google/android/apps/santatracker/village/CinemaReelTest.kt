// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class CinemaReelTest {
    private val ids = (50L downTo 1L).toList()

    @Test fun premiereShowsEveryPictureBetweenCountdownAndGreeting() {
        val reel = CinemaReel(CinemaProgram.PREMIERE, ids.take(2), true)
        reel.advance(4999)
        assertEquals(1L, reel.introLeftMs)
        reel.advance(1)
        reel.advance(8000)
        assertEquals(49L, reel.id())
        assertEquals(50L, reel.id(-reel.direction))
        reel.advance(8000)
        assertTrue(reel.outroMs > 0)
        reel.advance(3999)
        assertEquals(50L, reel.id())
        assertEquals(5000L, reel.introLeftMs)
        assertEquals(0, reel.direction)
    }

    @Test fun pauseFreezesCountdownClockAndManualSelection() {
        val reel = CinemaReel(CinemaProgram.PREMIERE, ids, true)
        reel.paused = true
        reel.advance(12000)
        assertEquals(0L, reel.timeMs)
        assertEquals(5000L, reel.introLeftMs)
        reel.step(-1)
        assertEquals(0L, reel.introLeftMs)
        assertEquals(0, reel.direction)
        assertEquals(1L, reel.id())
        reel.advance(40000)
        assertEquals(1L, reel.id())
        reel.paused = false
        reel.step(1)
        assertEquals(50L, reel.id())
    }

    @Test fun onePictureAndReducedMotionNeedNoSpecialArtwork() {
        for (program in CinemaProgram.values()) {
            val reel = CinemaReel(program, listOf(7L), false)
            assertEquals(0L, reel.introLeftMs)
            reel.advance(reel.durationMs)
            assertEquals(0L, reel.outroMs)
            assertEquals(listOf(7L), reel.window())
            assertEquals(0, reel.direction)
        }
    }

    @Test fun shuffleKeepsAllIdsAndPreviousReallyGoesBack() {
        val shuffled = CinemaProgram.ELVES.order(ids, Random(42))
        assertEquals(ids.sorted(), shuffled.sorted())
        assertNotEquals(ids, shuffled)
        val reel = CinemaReel(CinemaProgram.ELVES, shuffled, true)
        repeat(50) {
            assertEquals(5, reel.window().size)
            val previous = reel.id()
            reel.step(1)
            assertEquals(previous, reel.id(-1))
        }
        assertEquals(shuffled.first(), reel.id())
        assertEquals(2, CinemaReel(CinemaProgram.ELVES, ids.take(2), true).window().size)
    }

    @Test fun fireplaceIntervalsWrapAndAllowAnEntireSnowboxLoop() {
        val reel = CinemaReel(CinemaProgram.HEARTH, ids, true)
        assertEquals(18000L, reel.durationMs)
        val intervals = List(5) { reel.nextInterval(); reel.interval }
        assertEquals(listOf(30, 5, 8, 12, 18), intervals)
        assertTrue(intervals.all { it * 1000 >= 3200 + 1000 })
        assertEquals(3, reel.window().size)
    }

    @Test fun badNeighboursPreserveSelectionTimingAndTheOriginalShuffle() {
        for (program in CinemaProgram.values()) {
            val order = program.order(ids.take(7), Random(42))
            val reel = CinemaReel(program, order, true, startId = order[3], seconds = 12)
            reel.advance(2500)
            reel.paused = true
            assertTrue(reel.skipUnavailable(order[2]))
            assertTrue(reel.skipUnavailable(order[4]))
            assertEquals(order - order[2] - order[4], reel.ids)
            assertEquals(order[3], reel.id())
            assertEquals(order[1], reel.id(-1))
            assertEquals(order[5], reel.id(1))
            assertEquals(2500L, reel.elapsedMs)
            assertEquals(12, reel.interval)
            assertTrue(reel.paused)
            reel.advance(12000)
            assertEquals(order[3], reel.id())
            reel.paused = false
            reel.advance(9500)
            assertEquals(order[5], reel.id())
        }
    }

    @Test fun consecutiveUnreadableSlidesAdvanceToTheNextGoodOneAndKeepPause() {
        for (program in CinemaProgram.values()) {
            val order = listOf(8L, 15L, 42L, 1L, 24L)
            val reel = CinemaReel(program, order, true, startId = 15L)
            reel.advance(1200)
            reel.paused = true
            assertTrue(reel.skipUnavailable(15L))
            assertTrue(reel.skipUnavailable(42L))
            assertEquals(1L, reel.id())
            assertEquals(0L, reel.elapsedMs)
            assertTrue(reel.paused)
            assertEquals(listOf(8L, 1L, 24L), reel.ids)
            reel.step(1)
            assertTrue(reel.skipUnavailable(24L))
            assertEquals(8L, reel.id())
            assertTrue(reel.skipUnavailable(8L))
            assertEquals(listOf(1L), reel.window())
            assertFalse(reel.skipUnavailable(1L))
        }
    }

    @Test fun browsingLeftSkipsBrokenPicturesInTheRequestedDirectionEvenWhenPaused() {
        val reel = CinemaReel(CinemaProgram.ELVES, listOf(5L, 7L, 1L, 3L), false, startId = 7L, paused = true)
        reel.step(-1)
        assertTrue(reel.skipUnavailable(5L))
        assertEquals(3L, reel.id())
        assertTrue(reel.skipUnavailable(3L))
        assertEquals(1L, reel.id())
        assertTrue(reel.paused)
        assertEquals(0, reel.direction)
    }

    @Test fun aFailedPreloadLeavesThePremiereCountdownAndCreditsIntact() {
        val reel = CinemaReel(CinemaProgram.PREMIERE, listOf(1L, 2L, 3L), true)
        reel.advance(2500)
        assertTrue(reel.skipUnavailable(2L))
        assertEquals(2500L, reel.introLeftMs)
        reel.advance(2500)
        reel.advance(reel.durationMs)
        assertEquals(3L, reel.id())
        reel.advance(reel.durationMs)
        assertTrue(reel.skipUnavailable(1L))
        assertEquals(1L, reel.outroMs)
        reel.advance(CinemaReel.OUTRO)
        assertEquals(CinemaReel.INTRO, reel.introLeftMs)
    }

    @Test fun restoringADeletedPictureReturnsToTheFirstAvailableOne() {
        val reel = CinemaReel(CinemaProgram.PREMIERE, ids, true, startId = 51L, seconds = -1)
        assertEquals(50L, reel.id())
        assertEquals(8, reel.interval)
        assertEquals(0L, reel.introLeftMs)
    }
}
