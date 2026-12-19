/* Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GumballTest {
    private val levels = File("src/main/assets/gumball/levels.txt").reader().use { GumLevel.read(it) }
    // Only the subpixel jitter at the dispenser is fixed for the recorded input.
    private val midpoint = object : Random() {
        override fun nextBits(bitCount: Int) = if (bitCount == 0) 0 else 1 shl (bitCount-1)
        override fun nextFloat() = .5f
    }
    private val game = GumballGame(levels,random = midpoint)

    private fun steer(key: Char) {
        game.key(GumKey.LEFT,false)
        game.key(GumKey.RIGHT,false)
        if (key == 'L') game.key(GumKey.LEFT)
        if (key == 'R') game.key(GumKey.RIGHT)
    }
    private fun advance(n: Int) = repeat(n) { game.tick() }

    @Test fun activeBoardsMatchTheWebSequence() {
        assertEquals(17,levels.size)
        assertEquals(10,levels.map { it.name }.distinct().size)
        assertEquals(53,levels.distinctBy { it.name }.sumOf { it.canes.size })
        assertEquals(59,levels.sumOf { it.spawn.size })
        assertEquals(listOf(1,2,9,2,3,2,1,3,6,5,3,4,1,6,4,2,5),levels.map { it.spawn.size })
        assertEquals(listOf(-230,-270,250,250,250),levels.last().spawn)
        assertEquals("slideTight",levels[6].name)
    }

    @Test fun playAllSeventeenLevelsWithOnlyDirectionsAndRelease() {
        // Each character holds a direction or releases both for up to 20 ticks.
        // On the last catch release the D-pad until the next board loads.
        val controls = listOf(
            "---RRRRRLLLL----RRLLLLLLRRRRRRL",
            "RRRR----RRRR--LLLLLL-RR--RRRR",
            "-RRRRRRRR---LLLLL------R----LLLRRRRRLLLLLLLLLLRRRRRR",
            "LLLLL-----LLLLLRLLLLLRRRRRRRR",
            "LLLLLLRRRRR-RRLLLLLLLL---RRR-----",
            "RRRRLLR---LLRRRRRRLLLRRRRRRRRRR",
            "LLLLLLLLLRRRRRRRRR------LL",
            "RR---LLLL---RRRRRLLLLLLL-",
            "---LLLL---RLRRRRRR----------RRRR----LL-RRRRRR-LLRRRRRLLLLLLL-LLLLLRRRRRRRRR-------LLLL-",
            "---------RRR---RRRRLLLLR------LLLL",
            "-----RRRRRRR------RRRRRRR----RRRLLRRRR---RRRRRRL------R-RRRLRRLLRR-RRRRR------RRRRR------" +
                "-RRRRRR-----R----LLLLL--LLLLLLLLLL---L--RRR----LLL---LL---LLLLLLRLR--RL----RRRR-RRRLLLLLL" +
                "LRLLLLLLRRRRRR--LLLLLLRRL-LLLLLLLLL",
            "------LLLRRLLLLLRRRRRRRRLLLLLLRRRRRR------------LLLL--------RRRRRL------RRRL----LLLLR--R-" +
                "-LLLL-L---RRRR-RRLL------RRRRRRRLLLLLLLRR",
            "------RLRR-LRLLLLLRRRRRR----",
            "RRRLLLRRRRRR--R-L--RRR-R---RRRRLLLLL-----RRRRRRR---LLLLLLRRRRRRRRR",
            "-------LLRRRRRRRRRRRRRRLLLLLLR-",
            "RRRRRRLLLRRRLLLLLRLLLLLLLLLLLLLLLLLL------LLLLLLLLLLLLLLLL-RLLLLLL",
            "L----L------RRLLLLLLLLLLLLLLLLR--LLRRRRR------L-R---R--LLL-R--------------LLLLLL-LL-RRRRR" +
                "RLLLLLLLLLLLLLRLLRRLLL------LL-LLLLLLLLL----------RRRRLRRLLLLLLLLLLLLLLL"
        )
        for ((index,path) in controls.withIndex()) {
            assertEquals(index+1,game.level)
            for (key in path) {
                steer(key)
                for (i in 1..20) {
                    if (game.transition == 1 || game.mode == GumMode.OVER) break
                    game.tick()
                }
            }
            assertEquals("Level "+game.level,game.current.spawn.size,game.collected)
            if (index != levels.lastIndex) {
                assertEquals(1,game.transition)
                val before = game.remaining
                steer('-')
                advance(29)
                assertEquals(before+20*GUM_HZ-29,game.remaining)
            }
        }
        assertEquals(GumMode.OVER,game.mode)
        assertTrue(game.complete)
        assertEquals(25150,game.score)
        assertEquals(17,game.seconds)
        game.key(GumKey.OK)
        assertEquals(1,game.level)
        assertEquals(0,game.score)
        assertEquals(60,game.seconds)
    }

    @Test fun shortRemoteTapTiltsEvenIfBothEdgesArriveBetweenFrames() {
        game.key(GumKey.RIGHT)
        game.key(GumKey.RIGHT,false)
        advance(6)
        assertTrue(game.world.angle > 1f)
        advance(60)
        assertEquals(0f,game.world.angle,.05f)
    }

    @Test fun tiltHasInertiaAndCentringAndCancelsOppositeDirections() {
        steer('R')
        advance(2)
        assertTrue(game.world.angle in .05f..1f)
        advance(40)
        assertEquals(9f,game.world.angle,.05f)
        game.key(GumKey.LEFT)
        advance(55)
        assertEquals(0f,game.world.angle,.05f)
        game.key(GumKey.RIGHT,false)
        advance(55)
        assertEquals(-9f,game.world.angle,.05f)
        steer('-')
        advance(55)
        assertEquals(0f,game.world.angle,.05f)
    }

    @Test fun pipeMovesBeforeDroppingAndSpacesBallsAtTheSameOutlet() {
        val g = GumballGame(listOf(levels[10]),random=midpoint)
        repeat(59) { g.tick() }
        assertEquals(0f,g.pipe,0f)
        repeat(53) { g.tick() }
        assertEquals(-265f,g.pipe,.01f)
        assertTrue(g.world.balls.none { it.body.isActive })
        g.tick()
        assertTrue(g.world.balls[0].body.isActive)
        repeat(41) { g.tick() }
        assertFalse(g.world.balls[1].body.isActive)
        g.tick()
        assertTrue(g.world.balls[1].body.isActive)
    }

    @Test fun ballOnTheFloorRespawnsAtItsOriginalOutlet() {
        val game = GumballGame(listOf(GumLevel("floor",listOf(-300),emptyList())),random=midpoint)
        val ball = game.world.balls.single()
        repeat(210) { game.tick() }
        assertTrue(ball.floorTicks in 1..210)
        repeat(210) { game.tick() }
        assertEquals(1,ball.respawns)
        assertTrue(ball.body.isActive)
        assertEquals(-299.5f,ball.x,.1f)
        assertEquals(0,game.score)
    }

    @Test fun targetScoresOnceAndFreezesFinalState() {
        val game = GumballGame(listOf(GumLevel("straight",listOf(0),emptyList())),random=midpoint)
        repeat(160) { game.tick() }
        assertTrue(game.complete)
        assertEquals(50,game.score)
        val frozen = game.save()
        repeat(900) { game.tick() }
        assertArrayEquals(frozen,game.save())
        game.key(GumKey.BACK)
        assertTrue(game.exit)
    }

    @Test fun timeoutOffersReplayAndReturnWithoutAScore() {
        advance(3600)
        assertEquals(0,game.seconds)
        assertEquals(GumMode.OVER,game.mode)
        assertFalse(game.complete)
        game.key(GumKey.DOWN)
        game.key(GumKey.OK)
        assertTrue(game.exit)
    }

    @Test fun pauseSilencesControlsFreezesClockAndDoesNotStickOnResume() {
        steer('R')
        advance(181)
        game.key(GumKey.OK)
        val frozen = game.save()
        advance(500)
        assertArrayEquals(frozen,game.save())
        assertEquals(0,game.direction)
        game.key(GumKey.BACK)
        assertEquals(GumMode.PLAY,game.mode)
        advance(50)
        assertEquals(0f,game.world.angle,.05f)
    }

    @Test fun menuRestartMuteAndExitAreAccessibleWithStandardKeys() {
        advance(137)
        game.key(GumKey.BACK)
        repeat(2) { game.key(GumKey.DOWN) }
        game.key(GumKey.OK)
        assertFalse(game.muted)
        game.key(GumKey.UP)
        game.key(GumKey.OK)
        assertEquals(60,game.seconds)
        assertFalse(game.muted)
        assertEquals(0f,game.pipe,0f)
        game.key(GumKey.BACK)
        repeat(3) { game.key(GumKey.DOWN) }
        game.key(GumKey.OK)
        assertTrue(game.exit)
    }

    @Test fun recreationPreservesActiveAndQueuedBallsAndResumesPaused() {
        val game = GumballGame(listOf(levels[2]),muted=false,random=midpoint)
        game.key(GumKey.LEFT)
        repeat(200) { game.tick() }
        val copy = GumballGame(game.levels,random=midpoint)
        copy.restore(game.save())
        assertEquals(GumMode.PAUSED,copy.mode)
        assertFalse(copy.muted)
        assertEquals(0,copy.direction)
        assertEquals(game.remaining,copy.remaining)
        assertEquals(game.pipe,copy.pipe,.01f)
        assertEquals(game.world.angle,copy.world.angle,.01f)
        assertEquals(game.world.balls.map { it.x },copy.world.balls.map { it.x })
        val before = copy.world.balls.count { it.body.isActive }
        copy.key(GumKey.PLAY)
        repeat(46) { copy.tick() }
        assertTrue(copy.world.balls.count { it.body.isActive } > before)
    }

    @Test fun muteSuppressesEventsAndUnmuteEnablesScoringCues() {
        val audio = mutableListOf<GumCue>()
        val game = GumballGame(listOf(GumLevel("straight",listOf(0),emptyList())),random=midpoint)
        game.sound = { audio.add(it) }
        repeat(80) { game.tick() }
        assertTrue(audio.isEmpty())
        game.muted = false
        repeat(80) { game.tick() }
        assertEquals(listOf(GumCue.GOAL),audio)
    }
}
