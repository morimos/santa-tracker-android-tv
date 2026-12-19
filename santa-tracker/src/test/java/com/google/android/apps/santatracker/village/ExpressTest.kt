/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.Random

class ExpressTest {
    private val waves = File("src/main/assets/elfexpress/waves.txt").reader().use { ExpressWave.read(it) }
    private fun game(seed: Long = 19L) = ExpressGame(waves,true,Random(seed))
    private fun ExpressGame.ok() = key(ExpressKey.OK)
    private fun ExpressGame.practice() {
        ok()
        ok()
        ok()
        assertEquals(ExpressMode.PRACTICE,mode)
    }
    private fun shift(seed: Long = 19L) = game(seed).apply {
        practice()
        key(ExpressKey.BACK)
        repeat(3) { key(ExpressKey.DOWN) }
        ok()
        assertEquals(ExpressMode.PLAY,mode)
    }

    @Test fun eightOriginalLoadsAndLocalLayers() {
        assertEquals(listOf(8,11,15,21,23,24,26,30),waves.map { it.target })
        assertEquals(81,File("src/main/assets/elfexpress").listFiles()!!.count { it.extension == "webp" })
        assertEquals(6,File("src/main/res/raw").listFiles()!!.count { it.name.startsWith("express_") })
    }

    @Test fun pickSixElvesWithRemoteAndIgnoreRepeatedOk() {
        for (i in 0..5) with(game()) {
            repeat(i%3) { key(ExpressKey.RIGHT) }
            if (i >= 3) key(ExpressKey.DOWN)
            ok()
            key(ExpressKey.OK,1)
            assertEquals(ExpressMode.SELECT,mode)
            assertEquals(i,elf)
            ok()
            assertEquals(ExpressMode.WELCOME,mode)
        }
    }

    @Test fun downFromStartLeavesForTheWorkshopWithoutStartingAShift() = with(game()) {
        repeat(2) { key(ExpressKey.RIGHT) }
        repeat(2) { key(ExpressKey.DOWN) }
        assertEquals(5,elf)
        assertEquals(ExpressFocus.SHIFT,focus)
        key(ExpressKey.DOWN)
        assertEquals(ExpressFocus.WORKSHOP,focus)
        key(ExpressKey.DOWN,3)
        key(ExpressKey.OK,1)
        assertFalse(exit)
        ok()
        assertTrue(exit)
        assertEquals(ExpressMode.SELECT,mode)
    }

    @Test fun upFromWorkshopReturnsToStartAndTheChosenElf() = with(game()) {
        key(ExpressKey.RIGHT)
        ok()
        key(ExpressKey.DOWN)
        key(ExpressKey.UP)
        assertEquals(ExpressFocus.SHIFT,focus)
        key(ExpressKey.UP)
        assertEquals(ExpressFocus.ELF,focus)
        key(ExpressKey.RIGHT)
        assertEquals(2,elf)
        ok()
        key(ExpressKey.DOWN)
        key(ExpressKey.UP)
        ok()
        assertEquals(ExpressMode.WELCOME,mode)
        assertFalse(exit)
    }

    @Test fun workshopFocusSurvivesRecreation() {
        val original = game().apply {
            key(ExpressKey.RIGHT)
            ok()
            key(ExpressKey.DOWN)
        }
        with(game()) {
            restore(original.save())
            assertEquals(1,elf)
            assertEquals(ExpressFocus.WORKSHOP,focus)
            ok()
            assertTrue(exit)
        }
    }

    @Test fun backAndWorkshopButtonBothExitAfterWinningOrLosing() {
        val won = shift().also { playShift(it) }
        val lost = shift().apply { advance(90f) }
        assertEquals(ExpressMode.LOST,lost.mode)
        for (result in listOf(won,lost)) {
            val saved = result.save()
            assertEquals(ExpressFocus.SHIFT,result.focus)
            result.key(ExpressKey.DOWN)
            assertEquals(ExpressFocus.WORKSHOP,result.focus)
            result.ok()
            assertTrue(result.exit)
            with(game()) {
                restore(saved)
                key(ExpressKey.DOWN)
                key(ExpressKey.UP)
                ok()
                assertEquals(ExpressMode.SELECT,mode)
                assertEquals(ExpressFocus.ELF,focus)
                assertFalse(exit)
                key(ExpressKey.BACK)
                assertTrue(exit)
            }
            with(game()) {
                restore(saved)
                key(ExpressKey.BACK)
                assertTrue(exit)
            }
        }
    }

    @Test fun tutorialWithTwoDifferentToysAndRecyclingDemo() = with(game()) {
        practice()
        key(ExpressKey.LEFT)
        advance(.7f)
        assertEquals(listOf(1),bag.map { it.cat })
        key(ExpressKey.UP)
        key(ExpressKey.LEFT)
        advance(.7f)
        assertEquals(listOf(1,0),bag.map { it.cat })
        key(ExpressKey.RIGHT)
        advance(1f)
        assertEquals(listOf(0),bag.map { it.cat })
        assertEquals(398f,x,0f)
        assertEquals(0,recycled)
        key(ExpressKey.DOWN)
        key(ExpressKey.RIGHT)
        advance(1.6f)
        assertEquals(ExpressMode.RECYCLE,mode)
        advance(2f)
        assertEquals(2,recycled)
        ok()
        assertEquals(ExpressMode.PLAY,mode)
        assertTrue(score == 0 && recycled == 0 && bag.isEmpty())
    }

    @Test fun pauseStopsClockAndRestoreKeepsBagAndPendingClimb() {
        val original = game().apply {
            practice()
            key(ExpressKey.LEFT)
            advance(.8f)
            key(ExpressKey.UP)
            advance(.18f)
        }
        val restored = game().apply { restore(original.save()) }
        assertEquals(ExpressMode.PAUSE,restored.mode)
        restored.advance(3f)
        assertEquals(original.height,restored.height,0f)
        assertSame(restored.bag.first(),restored.toys.first())
        restored.ok()
        restored.advance(.4f)
        assertEquals(112f,restored.height,0f)
        restored.ok()
        restored.advance(1.6f)
        assertEquals(1,restored.loaded)
    }

    @Test fun wrongChuteRecyclesAndTenMissesEndAShift() = with(shift()) {
        toys.add(ExpressToy(1,0,0,190f))
        key(ExpressKey.LEFT)
        advance(.25f)
        key(ExpressKey.RIGHT)
        advance(1.2f)
        assertEquals(1,recycled)
        assertEquals(0,score)
        advance(90f)
        assertEquals(ExpressMode.LOST,mode)
        assertEquals(10,recycled)
        ok()
        assertEquals(ExpressMode.SELECT,mode)
    }

    @Test fun sameCategoryDoublesAndFourthDeliveryRaisesMultiplier() = with(shift()) {
        repeat(2) {
            toys.add(ExpressToy(0,0,0,198f))
            toys.add(ExpressToy(0,0,0,146f))
            key(ExpressKey.LEFT)
            advance(.3f)
            assertEquals(1,bag.size)
            ok()
            assertEquals(2,bag.size)
            key(ExpressKey.RIGHT)
            advance(.25f)
            assertTrue(bag.isEmpty())
        }
        assertEquals(4,combo)
        assertEquals(500,score)
        assertTrue(loaded < 4)
    }

    @Test fun snowballSlowsTwoAndAHalfSecondsOfMovement() = with(shift()) {
        toys.add(ExpressToy(-1,0,0,198f))
        key(ExpressKey.LEFT)
        advance(.16f)
        assertTrue(slow > 2.4f && bag.isEmpty())
        key(ExpressKey.UP)
        advance(.2f)
        assertEquals(323f,x,.01f)
        advance(2.4f)
        assertTrue(slow > 1.8f)
        assertEquals(112f,height,0f)
        repeat(8) {
            key(if (it%2 == 0) ExpressKey.RIGHT else ExpressKey.LEFT)
            advance(.5f)
        }
        assertEquals(0f,slow,0f)
    }

    @Test fun pauseOptionsWorkWithDpadAndBack() = with(shift()) {
        key(ExpressKey.MENU)
        repeat(2) { key(ExpressKey.DOWN) }
        ok()
        assertFalse(muted)
        key(ExpressKey.BACK)
        assertEquals(ExpressMode.PLAY,mode)
        key(ExpressKey.BACK)
        repeat(3) { key(ExpressKey.DOWN) }
        ok()
        assertTrue(exit)
    }

    @Test fun pauseMenuDistinguishesRestartFromSkippingTheTutorial() = with(game()) {
        practice()
        key(ExpressKey.MENU)
        key(ExpressKey.DOWN)
        ok()
        assertEquals(ExpressMode.WELCOME,mode)
        key(ExpressKey.BACK)
        repeat(3) { key(ExpressKey.DOWN) }
        ok()
        assertEquals(ExpressMode.PLAY,mode)
        advance(1f)
        key(ExpressKey.BACK)
        key(ExpressKey.DOWN)
        ok()
        assertTrue(toys.isEmpty() && loaded == 0 && score == 0)
    }

    /** Complete seeded shifts exclusively via controller input, including the snow warning. */
    @Test fun remoteCanLoadAllEightSleighs() {
        for (seed in 15L..22L) playShift(shift(seed))
    }

    private fun playShift(game: ExpressGame) = with(game) {
        val played = mutableSetOf<Int>()
        var gustSeen = false
        var warning = false
        var variants = false
        var fullWorkshop = false
        var seconds = 0f
        while (seconds < 480 && mode != ExpressMode.WON && mode != ExpressMode.LOST) {
            if (mode == ExpressMode.SNOW) {
                warning = true
                ok()
            }
            if (mode == ExpressMode.PLAY) {
                played += index
                gustSeen = gustSeen || flow.gust > 0
                variants = variants || toys.any { it.icon == 1 }
                fullWorkshop = fullWorkshop || index == 1 && flow.floors == 5
                if (!moving) {
                    val toy = toys.filter { it.active && !it.snow }.maxByOrNull { it.x+it.time }
                    val next = bag.firstOrNull()?.cat ?: toy?.floor
                    when {
                        next == null -> Unit
                        next > floor -> key(ExpressKey.UP)
                        next < floor -> key(ExpressKey.DOWN)
                        bag.isNotEmpty() -> key(ExpressKey.RIGHT)
                        x != 203f -> key(ExpressKey.LEFT)
                        else -> ok()
                    }
                }
            }
            advance(.08f)
            seconds += .08f
        }
        assertEquals("Sleigh "+wave.number+" loaded "+loaded+" at "+seconds,ExpressMode.WON,mode)
        assertEquals(8,played.size)
        assertTrue(gustSeen && variants && fullWorkshop && warning)
        assertTrue(score >= 400*36 + waves.sumOf { it.target }*100)
        assertTrue(stars > 0)
    }
}
