/* Google Santa Tracker Elf Ski, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.SkiKey.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SkiGameTest {
    private val dir = File("src/main/assets/ski")
    private val noise = SkiNoise(File(dir,"noise.bin").readBytes())
    private val game = SkiGame(noise,false,Random(0))
    private fun step(n: Int) = repeat(n) { game.step() }
    private fun key(key: SkiKey,ticks: Int = 0) {
        game.key(key)
        step(ticks)
        game.key(key,false)
    }

    @Test fun offlineGeometryAndNoiseMatchThePinnedInput() {
        for ((mesh,vertices) in listOf("elf" to 2964,"present" to 36)) {
            val bytes = File(dir,"$mesh.bin").readBytes()
            assertEquals(vertices*32,bytes.size)
            val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            while (data.hasRemaining()) assertTrue(data.get().isFinite())
        }
        for (png in listOf("tiles","elf","logo","loading","gameover")) {
            assertTrue(File(dir,"$png.png").length()>0)
        }
        assertEquals(256,File(dir,"noise.bin").readBytes().toSet().size)
        assertEquals(.362060546875,noise(1.25,-2.5),1e-12)
        assertEquals(noise(1.25,-2.5),noise(257.25,253.5),1e-12)
    }

    @Test fun downStartsSteeringRetainsHeadingAndCountersteeringCanBrake() {
        key(DOWN)
        assertEquals(SkiPhase.RUN,game.phase)
        step(30)
        assertEquals(.25,game.speed,1e-8)
        assertEquals(0.0,game.x,1e-8)
        key(LEFT,9)
        assertTrue(game.x<0)
        val heading = game.angle
        step(4)
        assertEquals(heading,game.angle,1e-8)
        key(DOWN,20)
        assertTrue(abs(game.angle)<abs(heading))
        key(RIGHT,150)
        assertEquals(0.0,game.speed,1e-8)
        assertEquals(PI/2,game.angle,.001)
        key(DOWN,15)
        assertTrue(game.speed>0.0)
    }

    @Test fun tapsAndDiagonalInputsMatchKeyboardSemantics() {
        key(OK)
        key(LEFT)
        step(1)
        assertTrue(game.angle<0)
        game.key(DOWN)
        game.key(RIGHT)
        step(36)
        assertEquals(PI/4,game.angle,.06)
        game.pause()
        key(BACK)
        val heading = game.angle
        step(1)
        assertEquals(heading,game.angle,1e-8)
    }

    @Test fun slopeStreamsOnlyNearbyCellsAndCollectsEachPresentOnce() {
        val slope = game.slope
        slope.follow(0.0,2800.0)
        val gift = slope.gifts.first { it.y in 2600.0..3400.0 }
        assertTrue(slope.trees.all { it.tile in 0..5 })
        assertTrue(slope.take(gift.x,gift.y,50)>=1)
        slope.follow(0.0,2896.0)
        assertEquals(0,slope.take(gift.x,gift.y,54))
        assertEquals(50,slope.gifts.single { it.x == gift.x && it.y == gift.y }.pickup)
        for (i in 1..100) {
            slope.follow(200.0*i,10000.0*i)
            assertTrue(slope.trees.size<=380)
            assertTrue(slope.gifts.size<=380)
        }
    }

    @Test fun speedGatesTreeImpactsAndScoreUsesOnlyDownhillDistanceAndGifts() {
        val slope = game.slope
        slope.follow(0.0,3000.0)
        val tree = slope.trees.first { slope.hit(it.x,it.y,1.0) }
        assertFalse(slope.hit(tree.x,tree.y,.5))
        assertTrue(slope.hit(tree.x,tree.y,.5001))
        assertEquals(0,SkiGame.points(800.0,0))
        assertEquals(0,SkiGame.points(949.99,0))
        assertEquals(1,SkiGame.points(950.0,0))
        assertEquals(52,SkiGame.points(1050.0,2))
    }

    @Test fun downhillCollectsGiftsAndPreservesLastValidScoreDuringThreeSecondCrash() {
        val cues = mutableListOf<SkiCue>()
        game.sound = { cues.add(it) }
        key(OK)
        var previous = 0
        while (game.tick<1800 && game.phase==SkiPhase.RUN) {
            previous = game.score
            game.step()
            assertTrue(game.speed<=SkiGame.MAX_SPEED)
        }
        assertEquals(SkiPhase.CRASH,game.phase)
        assertTrue(game.collected>0)
        assertEquals(previous,game.score)
        assertTrue(SkiCue.PICKUP in cues)
        assertEquals(1,cues.count { it==SkiCue.CRASH })
        step(120)
        assertTrue(game.y>game.crashY)
        val stopped = game.y
        key(BACK)
        step(120)
        assertEquals(120,game.crashTicks)
        key(OK)
        step(59)
        assertEquals(SkiPhase.CRASH,game.phase)
        game.step()
        assertEquals(SkiPhase.RESULT,game.phase)
        assertEquals(stopped,game.y,1e-8)
        assertEquals(previous,game.score)
        key(OK)
        assertEquals(SkiPhase.RUN,game.phase)
        assertEquals(0,game.tick)
        assertEquals(0,game.score)
        assertEquals(0,game.collected)
    }

    @Test fun pauseMenuMuteResumeRestartAndReturnAreRemoteOnly() {
        key(OK)
        step(24)
        key(MENU)
        step(90)
        assertEquals(24,game.tick)
        key(DOWN)
        key(DOWN)
        key(OK)
        assertTrue(game.muted)
        key(BACK)
        assertEquals(SkiPhase.RUN,game.phase)
        key(OK)
        key(DOWN)
        key(OK)
        assertEquals(0,game.tick)
        assertTrue(game.muted)
        key(BACK)
        key(UP)
        key(OK)
        assertTrue(game.exit)
    }

    @Test fun resumeRetainsTheSameSlopeTracksAndCollectedGifts() {
        key(OK)
        while (game.tick < 1800 && game.phase == SkiPhase.RUN && game.collected == 0) game.step()
        assertTrue(game.collected > 0)
        game.key(LEFT)
        game.pause()
        key(DOWN)
        key(DOWN)
        key(OK)
        val data = checkNotNull(game.save())
        assertTrue(data.size < 4096)
        val restored = checkNotNull(SkiGame.restore(data, noise))
        assertEquals(SkiPhase.PAUSE, restored.phase)
        assertTrue(restored.muted)
        assertEquals(2, restored.menu)
        assertEquals(game.slope.trees, restored.slope.trees)
        assertEquals(game.slope.gifts, restored.slope.gifts)
        assertTrue(restored.slope.gifts.any { it.pickup >= 0 })
        assertArrayEquals(data, restored.save())
        restored.key(BACK)
        key(BACK)
        repeat(20) { restored.step(); game.step() }
        assertEquals(game.score, restored.score)
        assertEquals(game.x, restored.x, 0.0)
        assertEquals(game.y, restored.y, 0.0)
        assertEquals(game.collected, restored.collected)
    }

    @Test fun crashKeepsItsOwnTimingAndAResultRemainsFinal() {
        key(OK)
        while (game.tick < 1800 && game.phase == SkiPhase.RUN) game.step()
        step(137)
        val restored = checkNotNull(SkiGame.restore(game.save(), noise))
        assertEquals(SkiPhase.PAUSE, restored.phase)
        assertEquals(137, restored.crashTicks)
        restored.key(OK)
        repeat(43) { restored.step() }
        assertEquals(SkiPhase.RESULT, restored.phase)
        restored.key(DOWN)
        val result = checkNotNull(SkiGame.restore(restored.save(), noise))
        assertEquals(SkiPhase.RESULT, result.phase)
        assertEquals(game.score, result.score)
        assertEquals(1, result.menu)
    }
}
