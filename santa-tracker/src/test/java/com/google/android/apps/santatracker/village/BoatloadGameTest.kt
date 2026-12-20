/* Google Santa Tracker Boatload, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.BoatloadGame.*
import com.google.android.apps.santatracker.village.BoatloadKey.*
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test

class BoatloadGameTest {
    private val sounds = mutableListOf<BoatloadCue>()
    private fun start() = BoatloadGame(false, 23, sounds::add).apply { press(OK) }
    private fun BoatloadGame.press(button: BoatloadKey) {
        key(button)
        key(button, false)
    }
    private fun BoatloadGame.frames(count: Int) = advance(count / 60.0)

    @Test fun startWaitsForOkAndNeverFiresOnTheStartRelease() {
        val game = BoatloadGame(true)
        game.press(RIGHT)
        game.advance(20.0)
        assertEquals(BoatloadPhase.INTRO, game.phase)
        game.press(BACK)
        assertEquals(BoatloadPhase.EXIT, game.phase)
        val running = start()
        running.advance(1.0)
        assertTrue(running.gifts.isEmpty())
        assertFalse(running.stretching)
        assertTrue(sounds.isEmpty())
    }

    @Test fun verticalMotionClampsAndStopsEvenOnFastOrCanceledTaps() {
        val game = start()
        game.press(UP)
        assertEquals(437.5, game.y, 0.0)
        game.key(UP)
        game.key(UP, false, canceled = true)
        game.advance(.2)
        assertEquals(437.5, game.y, 0.0)
        game.key(DOWN)
        game.advance(1.0)
        assertEquals(BoatloadGame.MAX_Y, game.y, 0.0)
        game.key(UP)
        game.key(DOWN, false)
        game.advance(1.0)
        assertEquals(BoatloadGame.MIN_Y, game.y, 0.0)
        game.key(UP, false)
        game.press(DOWN)
        game.advance(1.0)
        assertEquals(BoatloadGame.MIN_Y + 12.5, game.y, 0.0)
    }

    @Test fun windingUsesTheActualHoldTimeAndAZeroTickTapUsesTheFallbackVelocity() {
        for ((ms, speed) in listOf(0L to 400.0 / 3, 10L to 17.5, 100L to 175.0, 200L to 350.0, 900L to 350.0)) {
            val game = start()
            game.key(OK)
            game.key(OK, false, ms)
            game.frames(23)
            assertTrue(game.gifts.isEmpty())
            game.frames(1)
            assertEquals(speed, game.gifts.single().speed, 1e-8)
            assertEquals(30, game.reload)
        }
    }

    @Test fun oneShotPerReleaseAndHoldingRightAcrossReloadPreparesTheNextGift() {
        val game = start()
        game.key(RIGHT)
        game.frames(21)
        game.key(RIGHT)
        game.key(OK, false)
        assertTrue(game.gifts.isEmpty())
        assertEquals(3f, game.pull, 1e-5f)
        game.key(RIGHT, false)
        game.frames(6)
        assertEquals(350.0, game.gifts.single().speed, 0.0)
        game.press(OK)
        game.frames(29)
        assertEquals(1, game.reload)
        game.key(OK)
        game.frames(19)
        assertTrue(game.stretching)
        game.key(OK, false)
        game.frames(6)
        assertEquals(2, game.gifts.size)
        assertEquals(listOf(BoatloadCue.SHOT, BoatloadCue.SHOT), sounds)
    }

    @Test fun canceledAndOrphanedReleasesCannotFireOnResume() {
        val game = start()
        game.key(OK)
        game.frames(21)
        game.key(OK, false, canceled = true)
        assertEquals(0f, game.pull, 0f)
        game.key(RIGHT)
        game.frames(30)
        game.pause()
        game.press(OK)
        game.key(RIGHT, false)
        game.advance(1.0)
        assertTrue(game.gifts.isEmpty())
        assertFalse(game.stretching)
        assertTrue(sounds.isEmpty())
    }

    @Test fun originalHitWindowsHaveOpenLeadingEdgesAndVerticalTolerance() {
        val boat = Boat(Vessel.RED, 200.0)
        val gift = Gift(820.0, 190.0, 0.0, 0)
        assertFalse(boat.catches(gift))
        gift.x += .01
        assertTrue(boat.catches(gift))
        gift.y = 354.0
        assertTrue(boat.catches(gift))
        gift.y += .01
        assertFalse(boat.catches(gift))
        val ice = Iceberg(Floe.SMALL, 400.0, 357.0)
        gift.x = 419.5
        gift.y = 300.0
        assertTrue(ice.catches(gift))
        gift.y = 337.01
        assertFalse(ice.catches(gift))
    }

    @Test fun repeatedHitsCapTheMultiplierAndEachBoatHasItsOwnTimeBonus() {
        val game = start()
        val boat = Boat(Vessel.YELLOW, 300.0)
        game.boats.add(boat)
        fun hit(y: Double) {
            game.gifts.add(Gift(821.0, y, 350.0, 0))
            game.frames(1)
        }
        hit(400.0)
        assertEquals(100, game.score)
        assertEquals(62, game.seconds)
        hit(400.0)
        hit(400.0)
        hit(400.0)
        assertEquals(1100, game.score)
        assertEquals(65, game.seconds)
        assertEquals(4, boat.hits)
        game.boats.add(Boat(Vessel.FAST, 600.0))
        hit(675.0)
        assertEquals(1200, game.score)
        assertEquals(67, game.seconds)
        assertEquals(BoatloadCue.RED, sounds.last())
        game.advance(21.0)
        game.boats.clear()
        game.boats.add(Boat(Vessel.RED, 300.0))
        hit(400.0)
        assertEquals(1400, game.score)
    }

    @Test fun iceCarriesThePackageAndWaterMissesFadeWithoutPenalties() {
        val game = start()
        val ice = Iceberg(Floe.TALL, 450.0, 500.0)
        val gift = Gift(480.0, 440.0, 350.0, 2)
        game.icebergs.add(ice)
        game.gifts.add(gift)
        game.frames(1)
        assertTrue(game.gifts.isEmpty())
        assertSame(gift, ice.cargo.single())
        game.advance(.5)
        assertEquals(467.0, gift.y, 1e-8)
        game.gifts.add(Gift(829.0, 235.0, 350.0, 1))
        game.frames(2)
        assertEquals(0, game.impacts.single().points)
        assertEquals(listOf(BoatloadCue.ICE, BoatloadCue.WATER), sounds)
        game.frames(36)
        assertTrue(game.impacts.isEmpty())
        assertEquals(0, game.score)
        assertEquals(59, game.seconds)
    }

    @Test fun pauseCancelsUnreleasedInputAndRecreationPreservesCommittedFlights() {
        val game = start()
        game.advance(4.0)
        game.press(RIGHT)
        game.frames(8)
        val restored = BoatloadGame(true)
        restored.restore(game.save())
        game.pause()
        assertEquals(BoatloadPhase.PAUSE, restored.phase)
        assertFalse(restored.muted)
        restored.advance(3.0)
        assertArrayEquals(game.save(), restored.save())
        game.press(BACK)
        restored.press(OK)
        game.frames(60)
        restored.frames(60)
        assertEquals(1, restored.gifts.size)
        game.key(UP)
        game.key(OK)
        game.frames(12)
        restored.frames(12)
        restored.restore(game.save())
        game.pause()
        val position = restored.y
        restored.press(BACK)
        game.press(BACK)
        restored.advance(12.0)
        game.advance(12.0)
        assertEquals(position, restored.y, 0.0)
        assertArrayEquals(game.save(), restored.save())
        assertEquals(1, sounds.count { it == BoatloadCue.SHOT })
    }

    @Test fun restorationKeepsTheBoatBonusIceCargoImpactsAndReloadTime() {
        val game = start()
        game.press(RIGHT)
        game.frames(24)
        game.boats.add(Boat(Vessel.YELLOW, 250.0))
        game.icebergs.add(Iceberg(Floe.TALL, 450.0, 500.0))
        game.gifts.add(Gift(821.0, 300.0, 175.0, 1))
        game.gifts.add(Gift(480.0, 440.0, 350.0, 2))
        game.frames(1)
        val restored = BoatloadGame(true)
        restored.restore(game.save())
        assertEquals(29, restored.reload)
        assertEquals(100, restored.impacts.single().points)
        assertEquals(1, restored.boats.last().hits)
        assertEquals(2, restored.icebergs.last().cargo.single().color)
        assertEquals(1, restored.gifts.size)
        game.pause()
        assertArrayEquals(game.save(), restored.save())
    }

    @Test fun seededSimulationAndSpawningAreIndependentOfDisplayRefresh() {
        val slow = start()
        val fast = start()
        repeat(23 * 24) { slow.advance(1.0 / 24) }
        repeat(23 * 120) { fast.advance(1.0 / 120) }
        assertEquals(2, slow.level)
        assertEquals(60, slow.boatSpeed)
        assertEquals(65, slow.iceSpeed)
        assertTrue(slow.boats.isNotEmpty())
        assertTrue(slow.icebergs.all { it.left in 375.0..625.0 })
        assertEquals(slow.boats.map { it.kind to it.top }, fast.boats.map { it.kind to it.top })
        assertEquals(slow.icebergs.map { it.left to it.bottom }, fast.icebergs.map { it.left to it.bottom })
    }

    @Test fun pauseOffersSoundRestartAndExitAndTimeUpOffersReplay() {
        val game = start()
        game.advance(23.0)
        game.press(MENU)
        game.press(DOWN)
        game.press(DOWN)
        game.press(OK)
        assertTrue(game.muted)
        game.press(UP)
        game.press(OK)
        assertEquals(0, game.tick)
        assertEquals(60, game.seconds)
        assertTrue(game.boats.isEmpty())
        game.advance(65.0)
        assertEquals(BoatloadPhase.RESULT, game.phase)
        assertEquals(3, game.level)
        assertEquals(0, game.seconds)
        assertFalse(game.won)
        game.press(OK)
        assertTrue(game.active)
        game.press(BACK)
        game.press(LEFT)
        game.press(OK)
        assertEquals(BoatloadPhase.EXIT, game.phase)
    }

    @Test fun aRemoteCanFinishAllTenLevelsWithoutSimultaneousKeys() {
        val game = start()
        game.frames(1)
        while (game.active) {
            // Aim during the 30 reload ticks, then allow 24 to launch and 112 to cross.
            val target = game.boats.firstOrNull {
                it.bottom - game.boatSpeed * it.kind.speed * 166 / 60 > BoatloadGame.MIN_Y
            }
            val aim = if (target == null) BoatloadGame.MAX_Y else
                target.top + target.kind.height / 2 - game.boatSpeed * target.kind.speed * 166 / 60
            val key = if (aim > game.y) DOWN else UP
            val move = (abs(aim - game.y) / 12.5).roundToInt().coerceAtMost(30)
            if (move > 0) {
                game.key(key)
                game.frames(move)
                game.key(key, false)
            }
            game.frames(30 - move)
            if (!game.active) break
            game.key(OK)
            game.frames(18)
            game.key(OK, false)
            game.frames(6)
        }
        assertTrue("score=" + game.score + ", tick=" + game.tick, game.won)
        assertEquals(210 * 60, game.tick)
        assertEquals(10, game.level)
        assertEquals(140, game.boatSpeed)
        assertEquals(105, game.iceSpeed)
        assertEquals(BoatloadPhase.RESULT, game.phase)
    }

    @Test fun riverArtAndAudioAreBundledOffline() {
        val sprites = listOf("player-elf", "player-crossbow", "trees-left", "trees-right", "trees-top", "trees-bottom") +
            (1..3).map { "boat" + it } + (1..6).map { "iceberg" + it }
        for (sprite in sprites) assertTrue(sprite, File("src/main/assets/boatload/$sprite.webp").length() > 0)
        assertTrue(File("src/main/assets/boatload/rail.png").length() > 0)
        for (clip in listOf("boatload_ice", "boatload_water", "boatload_yellow", "boatload_rope",
                "boatload_shoot1", "boatload_shoot2", "rail_ambient", "rail_score", "rail_game", "rail_end", "rail_hurry")) {
            assertTrue(clip, File("src/main/res/raw/$clip.ogg").length() > 0)
        }
    }
}
