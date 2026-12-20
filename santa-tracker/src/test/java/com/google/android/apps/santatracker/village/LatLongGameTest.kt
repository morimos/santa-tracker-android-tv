/* Google Santa Tracker Present Delivery, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.LatLongKey.*
import org.junit.Assert.*
import org.junit.Test

class LatLongGameTest {
    private val sounds = mutableListOf<LatLongCue>()
    private fun start() = LatLongGame(false, 23, sounds::add).apply { key(OK) }

    private fun LatLongGame.select(address: Int) {
        while (cell / 5 < address / 5) key(RIGHT)
        while (cell / 5 > address / 5) key(LEFT)
        while (cell % 5 < address % 5) key(DOWN)
        while (cell % 5 > address % 5) key(UP)
    }

    private fun LatLongGame.secondLevel() {
        for (gift in gifts) {
            select(gift.cell)
            key(OK)
        }
        advance(2.5 + 1.75)
        assertEquals(2, level)
        assertEquals(0, transition)
    }

    @Test fun introWaitsForOkAndAllTwentyFiveAddressesAreReachableWithoutWrapping() {
        val intro = LatLongGame(true)
        intro.advance(90.0)
        assertEquals(LatLongPhase.INTRO, intro.phase)
        intro.key(BACK)
        assertEquals(LatLongPhase.EXIT, intro.phase)
        val game = start()
        assertEquals(80, game.seconds)
        assertEquals(12, game.cell)
        repeat(8) { game.key(LEFT); game.key(UP) }
        assertEquals(0, game.cell)
        for (id in 0 until 25) {
            game.select(id)
            assertEquals(id, game.cell)
        }
        game.key(RIGHT)
        game.key(DOWN)
        assertEquals(24, game.cell)
    }

    @Test fun wrongCellIsFeedbackOnlyAndEitherStaticParcelCanBeDeliveredFirst() {
        val game = start()
        assertEquals(2, game.gifts.map { it.cell }.distinct().size)
        assertEquals(listOf(648f, 800f), game.gifts.map(game::left))
        game.select((0 until 25).first { cell -> game.gifts.none { it.cell == cell } })
        game.key(OK)
        assertEquals(LatLongCue.FAILURE, sounds.last())
        assertEquals(game.cell, game.wrongCell)
        assertEquals(80, game.seconds)
        assertEquals(0, game.score)
        val second = game.gifts.last()
        game.select(second.cell)
        game.key(OK)
        assertEquals(listOf(LatLongCue.SUCCESS, LatLongCue.JETPACK), sounds.takeLast(2))
        assertTrue(game.flying(second))
        assertFalse(game.visible(second))
        game.key(OK)
        assertEquals(10, game.score)
        assertEquals(83, game.seconds)
        game.advance(1.0)
        assertEquals(0, game.wrongTicks)
        game.select(game.gifts.first().cell)
        game.key(OK)
        game.advance(149.0 / 60)
        assertEquals(0, game.transition)
        game.advance(1.0 / 60)
        assertEquals(LatLongGame.TRANSITION, game.transition)
        assertEquals(LatLongCue.CLOSE, sounds.last())
        game.advance(.5)
        assertEquals(2, game.level)
        assertEquals(102, game.seconds)
        game.advance(1.25)
        assertEquals(LatLongCue.OPEN, sounds.last())
    }

    @Test fun movingBeltAcceptsPartialOverlapAndRejectsFutureParcels() {
        val game = start()
        game.secondLevel()
        val second = game.gifts[1]
        assertEquals(1712f, game.left(second), .001f)
        game.select(second.cell)
        game.advance(3.5)
        assertEquals(1600f, game.left(second), .001f)
        game.key(OK)
        assertEquals(20, game.score)
        game.advance(1.0 / 60)
        assertTrue(game.visible(second))
        game.key(OK)
        assertEquals(30, game.score)
        assertTrue(game.visible(game.gifts.first()))
        assertEquals(3, game.gifts.count(game::visible) + game.gifts.count { game.left(it) >= 1600f })
    }

    @Test fun eachMissCostsExactlySixSecondsAndACompletedLevelCanIncludeMisses() {
        val game = start()
        game.secondLevel()
        game.advance(52.8) // 54.05 seconds on this belt, less than one pixel of overlap.
        assertTrue(game.visible(game.gifts.first()))
        assertEquals(49, game.seconds)
        game.advance(1.0 / 60)
        assertEquals(43, game.seconds)
        assertEquals(60, game.missTicks)
        assertFalse(game.visible(game.gifts.first()))
        game.advance(1.0)
        assertEquals(42, game.seconds)
        assertEquals(0, game.missTicks)
        game.advance(14.0)
        assertEquals(3, game.level)
        assertEquals(20, game.score)
    }

    @Test fun allFiveLevelsUseTheOriginalBeltAndNeverRepeatAnAllocatedAddress() {
        val game = start()
        val speeds = mutableListOf<Int>()
        val delivered = IntArray(5)
        repeat(2000) {
            if (game.active) {
                if (game.level > speeds.size) speeds.add(game.speed)
                assertEquals(game.gifts.size, game.gifts.map { it.cell }.distinct().size)
                if (game.transition == 0) {
                    for (gift in game.gifts) if (game.visible(gift)) {
                        game.select(gift.cell)
                        game.key(OK)
                        delivered[game.level - 1]++
                    }
                }
                game.advance(.1)
            }
        }
        assertEquals(listOf(0, 32, 50, 64, 96), speeds)
        assertArrayEquals(intArrayOf(2, 4, 8, 16, 50), delivered)
        assertEquals(800, game.score)
        assertEquals(LatLongPhase.RESULT, game.phase)
        assertTrue(game.won)
        assertEquals(4, sounds.count { it == LatLongCue.CLOSE })
        assertEquals(4, sounds.count { it == LatLongCue.OPEN })
        game.key(BACK)
        assertEquals(LatLongPhase.EXIT, game.phase)
    }

    @Test fun identicalFrameTimesAcrossRefreshRatesAndPauseRestoresMidDelivery() {
        val game = start()
        val fast = start()
        for (g in listOf(game, fast)) {
            g.secondLevel()
            g.select(g.gifts.first().cell)
            g.key(OK)
        }
        repeat(24) { game.advance(1.0 / 24) }
        repeat(120) { fast.advance(1.0 / 120) }
        assertEquals(fast.tick, game.tick)
        assertEquals(fast.distance, game.distance, 0f)
        val copy = LatLongGame(true)
        copy.restore(game.save())
        assertEquals(LatLongPhase.PAUSE, copy.phase)
        assertFalse(copy.muted)
        game.pause()
        copy.advance(8.0)
        assertArrayEquals(game.save(), copy.save())
        copy.key(OK)
        game.key(BACK)
        game.advance(70.0)
        copy.advance(70.0)
        assertArrayEquals(game.save(), copy.save())
    }

    @Test fun pauseCanToggleSoundRestartAndExitWithoutChangingTheVillagePreference() {
        val game = start()
        game.secondLevel()
        game.key(MENU)
        game.key(DOWN)
        game.key(DOWN)
        game.key(OK)
        assertTrue(game.muted)
        game.key(UP)
        game.key(OK)
        assertTrue(game.active)
        assertEquals(0, game.score)
        assertEquals(80, game.seconds)
        assertEquals(1, game.level)
        assertTrue(game.muted)
        game.key(BACK)
        game.key(UP)
        game.key(OK)
        assertEquals(LatLongPhase.EXIT, game.phase)
    }

    @Test fun timeoutStopsTheClockAndReplayStartsWithTwoFreshParcels() {
        val game = start()
        game.advance(85.0)
        assertEquals(LatLongPhase.RESULT, game.phase)
        assertEquals(0, game.seconds)
        assertFalse(game.won)
        game.key(OK)
        assertTrue(game.active)
        assertEquals(2, game.gifts.count(game::visible))
        assertEquals(80, game.seconds)
    }
}
