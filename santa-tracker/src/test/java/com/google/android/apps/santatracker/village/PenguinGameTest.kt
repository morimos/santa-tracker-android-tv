/* Google Santa Tracker Penguin Dash, Copyright 2015 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.PenguinKey.*
import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class PenguinGameTest {
    private val dir = File("src/main/assets/penguin")
    private val levels = PenguinLevel.read(File(dir,"levels.txt").inputStream())
    private val game = PenguinGame(levels,false,Random(9))
    private val sounds = mutableListOf<PenguinCue>()

    private fun start() {
        game.sound = { sounds.add(it) }
        game.key(OK)
        assertEquals(PenguinPhase.PLAY,game.phase)
    }
    private fun step(n: Int) = repeat(n) { game.step() }
    private fun release(key: PenguinKey) = game.key(key,false)
    private fun finishCourse() {
        game.x = game.level.goal.x
        game.y = game.level.goal.y
        game.vx = 0f
        game.vy = 0f
        game.step()
    }

    @Test fun activeCoursesAndAllReferencedSpritesAreBundled() {
        assertEquals(10,levels.size)
        assertEquals(534,levels.sumOf { it.items.size })
        assertEquals(13,levels.sumOf { it.platforms.size })
        for (course in levels) {
            assertTrue(course.snow.isNotEmpty())
            assertEquals(1,course.items.count { it.sprite == "start" })
            assertEquals(1,course.items.count { it.sprite == "finish" })
            val names = course.items.map { it.sprite } + course.ground.map { it.sprite + "-shadow" } +
                listOf("shadow","penguin","dust","wave1","wave2") + (1..6).map { "present$it" }
            for (name in names) assertTrue(name,File(dir,"$name.png").length() > 0)
            assertEquals((course.snow.size+course.fast.size)/2,course.gifts(Random(4)).size)
        }
    }

    @Test fun quickDpadTapRepeatsGlidingBrakingAndGateCollision() {
        start()
        game.key(DOWN)
        release(DOWN)
        game.step()
        assertEquals(10f,game.vy,.001f)
        game.step()
        assertEquals(9.8f,game.vy,.001f)
        game.key(UP)
        game.key(UP,true,2)
        game.step()
        release(UP)
        assertTrue(game.vy < 0f)
        game.key(LEFT)
        step(45)
        assertTrue(PenguinCue.BUMP in sounds)
        assertTrue(game.x >= 1063f)
        assertEquals(PenguinPhase.PLAY,game.phase)
    }

    @Test fun firstLevelIsTraversableWithOneButtonAndFastIce() {
        start()
        game.key(DOWN)
        repeat(300) { if (game.phase == PenguinPhase.PLAY) game.step() }
        assertEquals(PenguinPhase.NEXT,game.phase)
        assertTrue(PenguinCue.FAST in sounds)
        assertTrue(PenguinCue.NEXT in sounds)
        assertEquals(50+10*game.gifts.count { it.collected },game.score)
        step(110)
        assertEquals(1,game.page)
        assertEquals(PenguinPhase.PLAY,game.phase)
        assertEquals(0f,game.vy,.001f)
    }

    @Test fun fallingPenalizesElapsedTimeOnceAndPreservesCollectedGifts() {
        start()
        val gift = game.gifts.first()
        game.x = gift.x
        game.y = gift.y
        step(2)
        assertTrue(gift.collected)
        val before = game.score
        assertTrue(before >= 10)
        game.x = 100f
        game.y = 100f
        game.step()
        assertEquals(PenguinPhase.FALL,game.phase)
        step(31)
        assertTrue(PenguinCue.FREEZE in sounds)
        assertTrue(PenguinCue.FALL in sounds)
        game.key(BACK)
        step(200)
        assertEquals(31,game.elapsed)
        game.key(BACK)
        step(119)
        assertEquals(PenguinPhase.PLAY,game.phase)
        assertEquals(22,game.seconds)
        // Three initial ticks and 150 falling ticks, plus the 20-second penalty. No paused ticks.
        assertEquals(22_550,game.timeMs)
        assertEquals(1107.5f,game.x,0f)
        assertEquals(407.5f,game.y,0f)
        assertTrue(gift.collected)
        assertEquals(before,game.score)
    }

    @Test fun movingIceCarriesRiderThroughBothDirectionsAndStopsWhenPaused() {
        start()
        finishCourse()
        game.key(OK)
        val p = game.level.platforms.single()
        game.x = p.x+107.5f
        game.y = p.y+107.5f
        game.step()
        assertSame(p,game.platform)
        val relative = game.x-p.x
        step(118)
        assertEquals(650f,p.x,.01f)
        assertEquals(relative,game.x-p.x,.1f)
        game.pause()
        step(60)
        assertEquals(650f,p.x,.01f)
        game.key(OK)
        step(120)
        assertEquals(850f,p.x,.01f)
        assertEquals(relative,game.x-p.x,.1f)
        assertSame(p,game.platform)
    }

    @Test fun allTenGoalsAwardTransitionBonusOnlyBeforeFinalResult() {
        start()
        for (i in levels.indices) {
            assertEquals(i,game.page)
            assertEquals(game.level.start.x+107.5f,game.x,0f)
            assertEquals(game.level.start.y+107.5f,game.y,0f)
            finishCourse()
            if (i < levels.lastIndex) {
                assertEquals(PenguinPhase.NEXT,game.phase)
                game.key(OK)
            }
        }
        assertEquals(PenguinPhase.RESULT,game.phase)
        assertEquals(166,game.timeMs)
        step(120)
        assertEquals(166,game.timeMs)
        assertEquals(9,sounds.count { it == PenguinCue.NEXT })
        assertEquals(1,sounds.count { it == PenguinCue.WIN })
        assertEquals(450+10*sounds.count { it == PenguinCue.GIFT },game.score)
        game.key(OK)
        assertEquals(PenguinPhase.PLAY,game.phase)
        assertEquals(0,game.page)
        assertEquals(0,game.score)
        assertEquals(0,game.seconds)
        assertEquals(0,game.timeMs)
    }

    @Test fun remotePauseResumeRestartMuteAndReturn() {
        start()
        game.key(DOWN)
        step(64)
        game.key(OK)
        assertEquals(PenguinPhase.PAUSE,game.phase)
        val frozen = game.y
        step(120)
        assertEquals(frozen,game.y,0f)
        game.key(LEFT)
        game.key(UP)
        game.key(OK)
        assertTrue(game.muted)
        game.key(UP)
        game.key(OK)
        assertEquals(PenguinPhase.PLAY,game.phase)
        assertEquals(0,game.seconds)
        step(60)
        assertEquals(407.5f,game.y,0f)
        game.key(MENU)
        game.key(UP)
        game.key(OK)
        assertTrue(game.exit)
    }

    @Test fun restoredPlatformKeepsItsRiderAndFractionalClock() {
        start()
        finishCourse()
        game.key(OK)
        val p = game.level.platforms.single()
        game.x = p.x + 107.5f
        game.y = p.y + 107.5f
        step(87)
        game.pause()
        game.key(DOWN)
        game.key(DOWN)
        game.key(OK)
        val data = checkNotNull(game.save())
        val freshLevels = PenguinLevel.read(File(dir,"levels.txt").inputStream())
        val restored = checkNotNull(PenguinGame.restore(data, freshLevels))
        assertTrue(data.size < 4096)
        assertTrue(restored.muted)
        assertEquals(2, restored.menu)
        assertEquals(PenguinPhase.PAUSE, restored.phase)
        assertSame(freshLevels[1].platforms.single(), restored.platform)
        assertEquals(p.x, restored.platform!!.x, 0f)
        repeat(120) { restored.step() }
        assertArrayEquals(data, restored.save())
        restored.key(BACK)
        game.key(BACK)
        repeat(32) { game.step(); restored.step() }
        assertEquals(game.x, restored.x, 0f)
        assertEquals(game.timeMs, restored.timeMs)
    }

    @Test fun recoveredFallChargesExactlyOnceAndKeepsTheSameGifts() {
        start()
        game.x = game.gifts.first().x
        game.y = game.gifts.first().y
        step(2)
        game.x = 100f
        game.y = 100f
        step(32)
        val restored = checkNotNull(PenguinGame.restore(game.save(), levels))
        assertEquals(PenguinPhase.FALL, restored.visiblePhase)
        assertTrue(restored.gifts.first().collected)
        restored.key(BACK)
        repeat(119) { restored.step() }
        assertEquals(22_550, restored.timeMs)
        assertEquals(game.score, restored.score)
        assertTrue(restored.gifts.first().collected)
    }

    @Test fun interruptedCourseTransitionAdvancesOnceAndResultStaysFinished() {
        start()
        finishCourse()
        step(40)
        val next = checkNotNull(PenguinGame.restore(game.save(), levels))
        assertEquals(PenguinPhase.NEXT, next.visiblePhase)
        next.key(BACK)
        repeat(70) { next.step() }
        assertEquals(1, next.page)
        assertEquals(game.score, next.score)
        repeat(9) { game.key(OK); finishCourse() }
        val end = checkNotNull(PenguinGame.restore(game.save(), levels))
        assertEquals(PenguinPhase.RESULT, end.phase)
        assertEquals(game.timeMs, end.timeMs)
        assertEquals(game.score, end.score)
    }
}
