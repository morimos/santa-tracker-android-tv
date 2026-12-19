/* Google Santa Tracker Racer, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.File
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class RacerGameTest {
    private val sounds = mutableListOf<RacerCue>()
    private fun RacerGame.tap(key: RacerKey) {
        key(key)
        key(key,false)
    }
    private fun start(seed: Long = 0L) = RacerGame(false,seed,sounds::add).apply {
        assertEquals(RacerPhase.INTRO,phase)
        tap(RacerKey.OK)
        assertTrue(active)
        tap(RacerKey.UP)
    }

    @Test fun onlySleighStartsTheCountdown() {
        val game = RacerGame(true,0)
        game.tap(RacerKey.OK)
        game.advance(40.0)
        assertEquals(30,game.seconds)
        assertEquals(0,game.level)
        assertEquals(0.0,game.speed,0.0)
        game.tap(RacerKey.UP)
        repeat(300) {
            if (game.deer.y > game.line) game.advance(1.0/60)
        }
        assertTrue(game.deer.y <= game.line && game.sled.y > game.line)
        assertEquals(0,game.level)
        game.advance(.4)
        assertEquals(1,game.level)
        assertTrue(game.score >= 500)
        assertTrue(game.cruise)
    }

    @Test fun steerWithTapsAndHoldsWhileCruisingThenBrake() {
        val game = start()
        game.advance(1.5)
        val middle = game.deer.x
        game.tap(RacerKey.RIGHT)
        game.advance(.15)
        assertTrue(game.deer.x > middle)
        assertTrue(game.sled.x < game.deer.x)
        game.key(RacerKey.LEFT)
        game.advance(.6)
        assertTrue(game.deer.x < middle)
        assertTrue(game.cruise)
        assertEquals(.35,abs(game.deer.angle),.003)
        game.key(RacerKey.LEFT,false)
        game.tap(RacerKey.DOWN)
        game.advance(5.0)
        assertFalse(game.cruise)
        assertTrue(sounds.contains(RacerCue.BRAKE))
        assertEquals(0.0,game.speed,.001)
        assertEquals(0.0,game.deer.angle,.001)
    }

    @Test fun generatedBendsJoinAndLeaveARoute() {
        val course = RacerTrack(18)
        for (camera in 0..107000 step RacerTrack.CELL) {
            course.scroll(camera.toDouble())
            assertEquals(14,course.rows.size)
            val row = course.rows.last()
            val lower = course.rows[12]
            assertEquals(lower.left,row.lowerLeft)
            assertEquals(lower.right,row.lowerRight)
            assertTrue(row.right-row.left >= 192)
            assertTrue(abs(row.left-row.lowerLeft) <= 64)
            assertTrue(abs(row.right-row.lowerRight) <= 64)
            for (item in row.decorations) {
                val inside = item.x in row.left.toDouble()..row.right.toDouble()
                assertEquals(inside,item.gift)
            }
        }
    }

    @Test fun giftsAreCollectedOnceAndWallUsesDifferentRadii() {
        val game = start()
        game.advance(4.0)
        val row = game.track.rows.first { game.deer.y in it.y.toDouble()..it.y+64.0 }
        row.decorations.clear()
        row.decorations.add(RacerDecoration((game.deer.x/64).toInt(),true,1,game.deer.x,game.deer.y))
        val before = game.score
        game.advance(1.0/60)
        assertEquals(before+100,game.score)
        assertEquals(RacerCue.PICKUP,sounds.last())
        assertTrue(row.decorations.isEmpty())
        val track = RacerTrack(9)
        track.rows[0] = RacerRow(0,64,512,0,576)
        val body = RacerBody(25.0,32.0)
        body.x = 5.0
        track.collide(body)
        assertEquals(57.1,body.x,.001)
        assertEquals(PI/4,body.wallAngle!!,.001)
        val deer = RacerBody(0.0,32.0)
        deer.x = 5.0
        track.collide(deer)
        assertEquals(32.1,deer.x,.001)
    }

    @Test fun deterministicRaceAllTenStagesAndFinishLine() {
        val game = start()
        val lines = mutableListOf<Int>()
        val bonuses = mutableListOf<Int>()
        repeat(60*160) {
            val oldLevel = game.level
            val oldSeconds = game.seconds
            game.advance(1.0/60)
            if (game.level != oldLevel) {
                lines.add(game.line)
                bonuses.add(game.seconds-oldSeconds)
            }
        }
        assertEquals(listOf(-1000,-7000,-14000,-22000,-31000,-41000,-52000,-64000,-77000,-91000),lines)
        assertEquals(listOf(0,25,20,15,10,10,10,10,10,10),bonuses)
        assertEquals(10,sounds.count { it == RacerCue.LEVEL })
        assertTrue(sounds.contains(RacerCue.CRASH))
        assertTrue(sounds.contains(RacerCue.PICKUP))
        assertEquals(-106000,game.line)
        assertTrue(game.score > 8250)
        assertEquals(10,game.level)
        assertTrue(game.won)
        assertEquals(RacerPhase.RESULT,game.phase)
        game.tap(RacerKey.DOWN)
        game.tap(RacerKey.OK)
        assertEquals(RacerPhase.EXIT,game.phase)
    }

    @Test fun pauseResumeRecreationAndFrameRateIndependence() {
        val game = start()
        game.advance(12.0)
        game.tap(RacerKey.OK)
        assertEquals(RacerPhase.PAUSE,game.phase)
        val bytes = game.save()
        game.advance(5.0)
        assertArrayEquals(bytes,game.save())
        val restored = RacerGame(true)
        restored.restore(bytes)
        assertArrayEquals(bytes,restored.save())
        restored.tap(RacerKey.BACK)
        game.tap(RacerKey.OK)
        repeat(50*25) { restored.advance(1.0/50) }
        repeat(30*25) { game.advance(1.0/30) }
        assertEquals(game.tick,restored.tick)
        assertEquals(game.score,restored.score)
        assertEquals(game.deer.y,restored.deer.y,.001)
        assertEquals(game.track.rows.map { it.left },restored.track.rows.map { it.left })
        val background = RacerGame(true)
        background.restore(game.save())
        assertEquals(RacerPhase.PAUSE,background.phase)
        assertTrue(background.cruise)
        repeat(2) { background.tap(RacerKey.DOWN) }
        background.tap(RacerKey.OK)
        assertTrue(background.muted)
        background.tap(RacerKey.UP)
        background.tap(RacerKey.OK)
        assertEquals(0,background.score)
        assertEquals(-500,background.line)
        assertFalse(background.cruise)
        background.tap(RacerKey.MENU)
        background.tap(RacerKey.UP)
        background.tap(RacerKey.OK)
        assertEquals(RacerPhase.EXIT,background.phase)
    }

    @Test fun timeoutAndPlayAgain() {
        val game = start()
        game.advance(4.0)
        game.tap(RacerKey.DOWN)
        game.advance(32.0)
        assertEquals(0,game.seconds)
        assertEquals(RacerPhase.RESULT,game.phase)
        assertFalse(game.won)
        game.tap(RacerKey.OK)
        assertTrue(game.active)
        assertEquals(30,game.seconds)
        assertEquals(0,game.level)
        assertEquals(0,game.score)
    }

    @Test fun originalGraphicsAndAudioAreAvailableOffline() {
        val graphics = listOf("loading","surround","santa-sleigh","reindeer","tree","present")
        for (name in graphics) assertTrue(name,File("src/main/assets/racer/$name.png").length() > 0)
        val recordings = listOf("ride","brake") + listOf("pickup","crash","voice").flatMap {
            name -> (1..3).map { "$name$it" }
        }
        for (name in recordings) assertTrue(name,File("src/main/res/raw/racer_$name.ogg").length() > 0)
    }
}
