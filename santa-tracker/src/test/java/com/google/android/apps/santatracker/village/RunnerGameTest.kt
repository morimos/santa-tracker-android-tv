/* Google Santa Tracker Runner, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class RunnerGameTest {
    private val sound = mutableListOf<RunnerCue>()
    // Numeric equivalent of the Web runner.spec.js seed "test1234" before fmix32.
    private val webSeed = -1179484726
    private fun start() = RunnerGame(false, webSeed, sound::add).apply { key(RunnerKey.OK) }
    private fun RunnerGame.insert(type: RunnerSprite, x: Double, y: Double) =
        RunnerPiece(type,x,y).also { track.pieces.add(it) }

    @Test fun startWaitsForOkAndBackReturnsWithoutPlaying() {
        val game = RunnerGame(true)
        game.key(RunnerKey.UP)
        game.advance(20.0)
        assertEquals(120, game.seconds)
        assertEquals(RunnerPhase.INTRO, game.phase)
        game.key(RunnerKey.BACK)
        assertEquals(RunnerPhase.EXIT, game.phase)
    }

    @Test fun upAndOkJumpTwiceButNeverThreeTimesBeforeLanding() {
        val game = start()
        game.key(RunnerKey.OK)
        game.advance(.1)
        val first = game.y
        game.key(RunnerKey.UP)
        game.advance(.1)
        assertTrue(game.y < first && first < 0)
        game.advance(.6)
        val falling = game.y
        game.key(RunnerKey.OK)
        game.advance(.1)
        assertTrue(game.y > falling && game.y < 0)
        assertEquals(listOf(RunnerCue.JUMP, RunnerCue.DOUBLE), sound)
        game.advance(.5)
        assertEquals(RunnerPose.RUN, game.pose)
        game.key(RunnerKey.UP)
        assertEquals(RunnerCue.JUMP, sound.last())
    }

    @Test fun slideFitsUnderTreeAndDownAlsoCutsAJumpShort() {
        val game = start()
        game.insert(RunnerSprite.TALL1,600.0,0.0)
        game.key(RunnerKey.DOWN)
        game.advance(1.0)
        assertEquals(RunnerPose.SLIDE, game.pose)
        game.key(RunnerKey.DOWN,false)
        assertEquals(RunnerPose.RUN, game.pose)
        game.key(RunnerKey.UP)
        game.advance(.15)
        game.key(RunnerKey.DOWN)
        game.advance(.75)
        assertEquals(0.0, game.y, 0.0)
    }

    @Test fun landingOnSuspendedPlatformResetsTheJumpCounter() {
        val game = start()
        game.insert(RunnerSprite.LOW2,770.0,0.0)
        game.key(RunnerKey.UP)
        game.advance(64.0 / 60)
        assertEquals(RunnerPose.RUN, game.pose)
        assertEquals(-270.0, game.y, 0.0)
        game.key(RunnerKey.OK)
        game.advance(.2)
        assertTrue(game.y < -270)
        assertEquals(RunnerCue.JUMP, sound.last())
    }

    @Test fun originalCourseCollisionRecoversAndPresentsScore() {
        val game = start()
        game.advance(4.0)
        assertEquals(RunnerPose.CRASH, game.pose)
        assertTrue(game.crash > 90)
        game.key(RunnerKey.UP)
        assertEquals(listOf(RunnerCue.HIT), sound)
        game.advance(2.5)
        assertEquals(RunnerPose.RUN, game.pose)
        game.advance(8.5)
        assertTrue(game.score > 0)
    }

    @Test fun originalCourseHasBothHighMagnetAndTimeBoost() {
        val course = RunnerTrack(webSeed)
        val boosts = linkedSetOf<Triple<RunnerSprite, Double, Double>>()
        for (x in 0..30500 step 10) {
            course.scroll(x.toDouble(),60900.0)
            for (p in course.pieces) if (p.sprite.boost) boosts.add(Triple(p.sprite,p.x,p.y))
        }
        assertTrue(Triple(RunnerSprite.MAGNET,11778.0,-589.0) in boosts)
        assertTrue(Triple(RunnerSprite.CLOCK,30278.0,-244.0) in boosts)
    }

    @Test fun lootIsCountedOnceAndTimeBonusMovesTheFinish() {
        val game = start()
        game.insert(RunnerSprite.PRESENT1,590.0,-75.0)
        game.insert(RunnerSprite.CANDY,620.0,-85.0)
        game.insert(RunnerSprite.CLOCK,640.0,-95.0)
        game.advance(.15)
        assertEquals(400, game.score)
        assertEquals(3,sound.count { it == RunnerCue.PRESENT })
        assertEquals(130,game.seconds)
        assertEquals(60900.0 + 6650,game.finish,0.0)
    }

    @Test fun magnetAttractsNearbyGiftsAndExpiresAfterTwentySeconds() {
        val game = start()
        game.insert(RunnerSprite.MAGNET,590.0,-100.0)
        game.insert(RunnerSprite.PRESENT2,840.0,-425.0)
        game.advance(.6)
        assertEquals(100, game.score)
        assertEquals(1165, game.magnet)
        game.advance(19.5)
        assertEquals(0, game.magnet)
    }

    @Test fun fixedStepRunUsesTheFourDesktopSpeedsAndShowsResults() {
        val game = start()
        for (speed in listOf(350,455,560,665)) {
            assertEquals(speed,game.speed)
            val from = game.distance
            game.advance(30.0)
            assertEquals(speed*30.0, game.distance-from, .001)
        }
        game.advance(120.0)
        assertEquals(RunnerPhase.RESULT,game.phase)
        assertEquals(game.finish,game.distance,.001)
        game.key(RunnerKey.OK)
        assertEquals(120,game.seconds)
        assertEquals(350,game.speed)
        assertEquals(0,game.score)
        game.advance(300.0)
        game.key(RunnerKey.DOWN)
        game.key(RunnerKey.OK)
        assertEquals(RunnerPhase.EXIT,game.phase)
    }

    @Test fun focusLossReleasesSlideAndMenusCanToggleSoundRestartAndExit() {
        val game = start()
        game.key(RunnerKey.DOWN)
        game.advance(.5)
        game.pause()
        game.advance(50.0)
        assertEquals(RunnerPose.RUN,game.pose)
        assertEquals(30,game.tick)
        game.key(RunnerKey.DOWN)
        game.key(RunnerKey.DOWN)
        game.key(RunnerKey.OK)
        assertTrue(game.muted)
        game.key(RunnerKey.UP)
        game.key(RunnerKey.OK)
        assertEquals(0,game.tick)
        game.key(RunnerKey.BACK)
        game.key(RunnerKey.UP)
        game.key(RunnerKey.OK)
        assertEquals(RunnerPhase.EXIT,game.phase)
    }

    @Test fun recreationPreservesTrajectoryTimerAndFutureCourseUntilResumed() {
        val game = start()
        game.advance(9.125)
        game.key(RunnerKey.OK)
        game.advance(.25)
        val restored = RunnerGame(true)
        restored.restore(game.save())
        assertEquals(RunnerPhase.PAUSE,restored.phase)
        restored.advance(20.0)
        assertEquals(game.tick, restored.tick)
        restored.key(RunnerKey.BACK)
        repeat(900) { restored.advance(1.0/30) }
        game.advance(30.0)
        assertArrayEquals(game.save(),restored.save())
    }

    @Test fun artworkExistsForEveryWeightedCourseSprite() {
        val dir = File("src/main/assets/runner")
        for (sprite in RunnerSprite.entries) {
            assertTrue(sprite.image, File(dir, sprite.image + ".webp").isFile)
        }
    }
}
