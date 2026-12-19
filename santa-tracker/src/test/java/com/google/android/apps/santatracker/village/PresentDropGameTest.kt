/* Google Santa Tracker Present Drop, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.PresentDropKey.*
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test

class PresentDropGameTest {
    private val sound = mutableListOf<PresentDropCue>()
    private fun start() = PresentDropGame(false, 23, sound::add).apply { press(OK) }
    private fun PresentDropGame.press(key: PresentDropKey) {
        key(key)
        key(key,false)
    }

    @Test fun startWaitsForOkAndBackReturnsWithoutPlaying() {
        val game = PresentDropGame(true)
        game.press(DOWN)
        game.advance(20.0)
        assertEquals(60,game.seconds)
        assertEquals(PresentDropPhase.INTRO,game.phase)
        game.press(BACK)
        assertEquals(PresentDropPhase.EXIT,game.phase)
    }

    @Test fun horizontalMovementStopsOnReleaseAndClampsAtBothEnds() {
        val game = start()
        game.key(LEFT)
        game.advance(.25)
        assertEquals(350.0,game.x,1e-8)
        game.key(LEFT,false)
        game.advance(.6)
        assertEquals(350.0,game.x,1e-8)
        game.press(RIGHT)
        assertEquals(350 + 400.0/60,game.x,1e-8)
        game.key(RIGHT)
        game.advance(1.0)
        assertEquals(680.0,game.x,0.0)
        assertFalse(game.moving)
        game.key(LEFT)
        game.key(RIGHT,false)
        game.advance(2.0)
        assertEquals(225.0,game.x,0.0)
        assertFalse(game.moving)
    }

    @Test fun oneGiftPerPressWithHalfSecondCooldownAndIndependentGravity() {
        val game = start()
        assertTrue(game.gifts.isEmpty())
        game.key(OK)
        game.advance(29.0/60)
        game.press(DOWN)
        assertEquals(1,game.gifts.size)
        val first = game.gifts.single()
        assertEquals(440.0,first.left,0.0)
        assertEquals(102 + 2000.0*29*30/7200,first.y,1e-7)
        game.advance(1.0/60)
        game.key(OK,false)
        game.key(DOWN)
        assertEquals(2,game.gifts.size)
        game.advance(2.0)
        assertTrue(game.gifts.isEmpty())
        assertEquals(0,game.score)
        assertEquals(listOf(PresentDropCue.DROP,PresentDropCue.DROP,
            PresentDropCue.MISS,PresentDropCue.MISS),sound)
    }

    @Test fun bothLipWidthsAcceptPartialOverlapButExcludeOutsideAndLateGifts() {
        for (large in listOf(true,false)) {
            val train = PresentDropGame.Train(large,300.0)
            val lip = if (large) 497.0 else 524.0
            val radius = if (large) 55.0 else 45.0
            for (sign in listOf(1,-1)) {
                val gift = PresentDropGame.Gift(370 + sign * (radius-.1),lip+1)
                val outside = PresentDropGame.Gift(370 + sign * radius,lip+1)
                assertTrue(train.catches(gift,lip-1))
                assertFalse(train.catches(outside,lip-1))
                assertFalse(train.catches(gift,lip+1))
            }
        }
    }

    @Test fun repeatedHitsDoubleTheAwardAndAddOneSecondEach() {
        for (large in listOf(true,false)) {
            val game = start()
            val flight = if (large) 38 else 39
            val first = if (large) 20 else 40
            val train = PresentDropGame.Train(large,370.0+flight*2.5+37.5)
            game.trains.add(train)
            game.press(OK)
            game.advance(.5)
            game.press(DOWN)
            game.advance((flight-30)/60.0)
            assertEquals(first,game.score)
            assertEquals(36,train.flagTicks)
            assertEquals(61,game.seconds)
            game.advance(.5)
            assertEquals(3*first,game.score)
            assertEquals((2*first).toString(),train.flag)
            assertEquals(2,train.hits)
            assertEquals(61,game.seconds)
            game.advance(.6)
            assertEquals(0,train.flagTicks)
            assertEquals(first*4*7,train.hit(7))
        }
    }

    @Test fun seededSimulationDoesNotDependOnDisplayRefreshRate() {
        val slow = start()
        val fast = start()
        repeat(23*24) { slow.advance(1.0/24) }
        repeat(23*120) { fast.advance(1.0/120) }
        assertEquals(2,slow.level)
        assertEquals(180,slow.speed)
        assertEquals(slow.tick,fast.tick)
        assertEquals(slow.trains.map { it.large to it.x }, fast.trains.map { it.large to it.x })
    }

    @Test fun pauseAndRecreationPreserveFlightRandomSequenceAndClearHeldDirections() {
        val game = start()
        game.advance(3.0)
        game.press(OK)
        game.key(RIGHT)
        game.advance(.15)
        val restored = PresentDropGame(true)
        restored.restore(game.save())
        assertEquals(PresentDropPhase.PAUSE,restored.phase)
        assertFalse(restored.muted)
        game.pause()
        restored.advance(3.0)
        assertArrayEquals(game.save(),restored.save())
        game.press(BACK)
        restored.press(OK)
        assertFalse(restored.moving)
        restored.advance(9.0)
        game.advance(9.0)
        assertArrayEquals(game.save(),restored.save())
    }

    @Test fun pauseOffersSoundRestartAndExit() {
        val game = start()
        game.advance(24.0)
        game.press(MENU)
        game.press(DOWN)
        game.press(DOWN)
        game.press(OK)
        assertTrue(game.muted)
        assertEquals(PresentDropPhase.PAUSE,game.phase)
        game.press(UP)
        game.press(OK)
        assertEquals(0,game.tick)
        assertEquals(1,game.level)
        assertTrue(game.trains.isEmpty())
        assertTrue(game.muted)
        game.press(BACK)
        game.press(LEFT)
        game.press(OK)
        assertEquals(PresentDropPhase.EXIT,game.phase)
    }

    @Test fun timeoutStopsAtOneMinuteAndSupportsReplayOrExit() {
        val game = start()
        game.advance(65.0)
        assertEquals(3,game.level)
        assertEquals(0,game.seconds)
        assertFalse(game.won)
        assertEquals(PresentDropPhase.RESULT,game.phase)
        game.press(OK)
        assertTrue(game.active)
        assertEquals(60,game.seconds)
        game.advance(60.0)
        game.press(RIGHT)
        game.press(OK)
        assertEquals(PresentDropPhase.EXIT,game.phase)
    }

    @Test fun allTenLevelsAreWinnableUsingOnlySequentialRemoteKeys() {
        val game = start()
        // Aim the next shot half a second ahead. The sled can travel 200 px between drops.
        while (game.active) {
            var target = 680.0
            for (train in game.trains) {
                val arrival = if (train.large) 68 else 69
                val aim = train.x + 80 - game.speed * arrival / 60.0
                if (aim in 190.0..720.0 && abs(aim-game.x) <= 228) {
                    target = aim.coerceIn(225.0,680.0)
                    break
                }
            }
            val key = if (target > game.x) RIGHT else LEFT
            val ticks = (abs(target-game.x)*60/400).roundToInt().coerceAtMost(30)
            if (ticks > 0) {
                game.key(key)
                game.advance(ticks/60.0)
                game.key(key,false)
            }
            game.advance((30-ticks)/60.0)
            if (game.active) game.press(OK)
        }
        assertTrue("score="+game.score+", time="+game.tick,game.won)
        assertEquals(210*60,game.tick)
        assertEquals(10,game.level)
        assertEquals(420,game.speed)
        assertEquals(9,sound.count { it == PresentDropCue.LEVEL })
        assertTrue(sound.count { it == PresentDropCue.SCORE } >= 150)
        assertEquals(PresentDropPhase.RESULT,game.phase)
    }

    @Test fun requiredSheetsAndSoundsAreBundledOffline() {
        for (name in listOf("chimneys","environment","level-bg","level-fg","mountains","player-rails","player")) {
            assertTrue(name,File("src/main/assets/presentdrop/$name.png").length() > 0)
        }
        for (name in listOf("presentdrop_drop","presentdrop_pull","express_miss1","express_miss2",
            "express_pick1","express_pick2","express_pick3","gum_level","rail_game","rail_hurry","rail_end")) {
            assertTrue(name,File("src/main/res/raw/$name.ogg").length() > 0)
        }
    }
}
