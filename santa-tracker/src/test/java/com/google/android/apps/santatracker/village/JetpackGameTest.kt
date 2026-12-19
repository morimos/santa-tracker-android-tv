/* Google Santa Tracker Wichtel-Jetpack, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.File
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class JetpackGameTest {
    private val sounds = mutableListOf<JetpackCue>()
    private fun start(seed: Long = 19L) = JetpackGame(false,seed,sounds::add).apply {
        assertEquals(JetpackPhase.INTRO,phase)
        key(JetpackKey.OK)
        assertEquals(JetpackPhase.FLIGHT,phase)
    }
    private fun JetpackGame.tap(key: JetpackKey) { key(key); key(key,false) }
    private fun JetpackGame.atPlayer(kind: JetpackKind, variant: Int = 0): JetpackItem {
        return JetpackItem(kind,variant,x,y,kind.speed(variant)).also { items.add(it) }
    }

    @Test fun remoteTapHoldDiagonalEdgesAndRelease() {
        val game = start()
        game.tap(JetpackKey.RIGHT)
        game.advance(.3)
        assertTrue(game.x > JetpackGame.WIDTH*.5 + 20)
        assertEquals(0.0,game.vx,.0001)
        game.key(JetpackKey.UP)
        game.key(JetpackKey.LEFT)
        game.advance(.3)
        assertEquals(1.0,hypot(game.vx,game.vy),.0001)
        game.advance(.8)
        assertTrue(sounds.contains(JetpackCue.OUT))
        assertTrue(game.x >= 42.0 && game.y >= 52.0)
        game.key(JetpackKey.UP,false)
        game.key(JetpackKey.LEFT,false)
        game.advance(1.0)
        assertEquals(0.0,game.vx,.0001)
        assertEquals(0.0,game.vy,.0001)
    }

    @Test fun prizesClocksCollisionsAndHitDuration() {
        val game = start()
        val remote = game.atPlayer(JetpackKind.CANDY)
        remote.x += 76.0
        game.atPlayer(JetpackKind.PRESENT)
        game.atPlayer(JetpackKind.PRESENT,2)
        game.atPlayer(JetpackKind.BALL)
        game.atPlayer(JetpackKind.CLOCK)
        game.atPlayer(JetpackKind.CLOCK,1)
        game.advance(.1)
        assertFalse(remote.hit)
        assertEquals(50+75+75,game.score)
        assertEquals(75,game.seconds)
        assertEquals(2,sounds.count { it == JetpackCue.CLOCK })
        game.atPlayer(JetpackKind.DANGER,1)
        game.advance(1.0/120)
        assertEquals(120,game.hit)
        assertTrue(game.score in 161..200)
        assertTrue(game.seconds in 61..75)
        assertEquals(JetpackCue.HIT,sounds.last())
        game.key(JetpackKey.RIGHT)
        game.advance(.5)
        assertEquals(0.0,game.vx,0.0)
        game.advance(.6)
        assertEquals(0,game.hit)
        assertTrue(game.vx > 0.0)
    }

    @Test fun levelScalingAndDangerBeginsAtThirdDisplayedStage() {
        val game = start()
        repeat(42) {
            game.items.clear()
            game.advance(1.0)
            assertFalse(game.items.any { it.kind == JetpackKind.DANGER })
        }
        assertEquals(3,game.level)
        game.atPlayer(JetpackKind.CANDY,1)
        val before = game.score
        game.advance(.02)
        assertEquals(before+225,game.score)
        val danger = game.items.single { it.kind == JetpackKind.DANGER }
        assertEquals(JetpackKind.DANGER.speed(danger.variant)*1.15*1.15,danger.speed,.0001)
    }

    @Test fun pauseResumeMuteRestoreAndLeave() {
        val game = start()
        game.key(JetpackKey.RIGHT)
        game.advance(.2)
        game.tap(JetpackKey.BACK)
        val saved = game.save()
        game.advance(5.0)
        assertArrayEquals(saved,game.save())
        val restored = JetpackGame(true)
        restored.restore(saved)
        assertEquals(JetpackPhase.PAUSE,restored.phase)
        assertArrayEquals(saved,restored.save())
        game.tap(JetpackKey.BACK)
        restored.tap(JetpackKey.OK)
        game.advance(15.0)
        repeat(450) { restored.advance(1.0/30) }
        assertEquals(game.x,restored.x,.0001)
        assertEquals(game.items.map { it.x },restored.items.map { it.x })
        assertEquals(game.items.map { it.y },restored.items.map { it.y })
        restored.tap(JetpackKey.OK)
        repeat(2) { restored.tap(JetpackKey.DOWN) }
        restored.tap(JetpackKey.OK)
        assertTrue(restored.muted)
        restored.tap(JetpackKey.UP)
        restored.tap(JetpackKey.OK)
        assertEquals(60,restored.seconds)
        assertEquals(1,restored.level)
        restored.tap(JetpackKey.MENU)
        restored.tap(JetpackKey.UP)
        restored.tap(JetpackKey.OK)
        assertEquals(JetpackPhase.EXIT,restored.phase)
    }

    @Test fun timeoutAndRestart() {
        val game = start()
        repeat(60) {
            game.items.clear()
            game.advance(1.0)
        }
        assertEquals(JetpackPhase.RESULT,game.phase)
        assertFalse(game.won)
        game.tap(JetpackKey.OK)
        assertEquals(JetpackPhase.FLIGHT,game.phase)
        assertEquals(60,game.seconds)
        assertEquals(0,game.score)
        assertTrue(game.items.isEmpty())
    }

    @Test fun tenLevelsThenGoalAndReturn() {
        val game = start()
        repeat(210) { sec ->
            assertEquals(1+sec/21,game.level)
            game.items.clear()
            if (sec%10 == 0) game.atPlayer(JetpackKind.CLOCK,1)
            game.advance(1.0)
        }
        assertTrue(game.won)
        assertEquals(JetpackPhase.FINISH,game.phase)
        val left = game.seconds
        game.advance(2.0)
        val restored = JetpackGame(true)
        restored.restore(game.save())
        assertEquals(JetpackPhase.PAUSE,restored.phase)
        restored.tap(JetpackKey.OK)
        restored.advance(1.4)
        assertEquals(JetpackPhase.FINISH,restored.phase)
        assertEquals(left,restored.seconds)
        restored.advance(.1)
        assertEquals(JetpackPhase.RESULT,restored.phase)
        restored.tap(JetpackKey.DOWN)
        restored.tap(JetpackKey.OK)
        assertEquals(JetpackPhase.EXIT,restored.phase)
    }

    @Test fun spriteAndAudioBundlesAvailableOffline() {
        val images = listOf("loading","player","player-hit","player-overlay","fire","items","clock",
            "clouds","danger","birds","levelclouds","goal")
        for (name in images) assertTrue(name,File("src/main/assets/jetpack/$name.png").length() > 0)
        val sounds = listOf("engine","wind","in","out","hit1","hit2","hit3","present","clock")
        for (name in sounds) assertTrue(name,File("src/main/res/raw/jetpack_$name.ogg").length() > 0)
    }
}
