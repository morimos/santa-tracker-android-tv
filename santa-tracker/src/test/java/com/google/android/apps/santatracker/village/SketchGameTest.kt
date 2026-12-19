/* Google Santa Tracker Speed Sketch, Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class SketchGameTest {
    private fun SketchGame.tap(key: SketchKey) {
        key(key)
        key(key,false)
    }
    private fun drawing(word: String = "present"): SketchGame {
        val game = SketchGame(true, deck = { listOf(word) + SketchMatcher.words.filter { it != word } })
        game.tap(SketchKey.OK)
        assertEquals(SketchPhase.TASK,game.phase)
        game.advance(20f)
        assertEquals(30f,game.remaining,0f)
        game.tap(SketchKey.OK)
        return game
    }

    @Test fun allGooglePromptsHaveBundledDrawingsAndFourDistinctRounds() {
        assertEquals(31,SketchMatcher.words.size)
        val directory = File("src/main/assets/sketch/drawings")
        assertEquals(directory.list()!!.toSet(),SketchMatcher.words.map { it.replace(' ','-')+".png" }.toSet())
        val game = SketchGame(true)
        game.tap(SketchKey.OK)
        assertEquals(4,game.rounds.map { it.word }.toSet().size)
    }

    @Test fun classifyByGeometryIgnoringPositionScaleStrokeDirectionAndOrder() {
        fun line(vararg points: Int) = points.toList().chunked(2).map { SketchPoint(it[0].toFloat(),it[1].toFloat()) }
        val present = listOf(line(250,300,250,450),line(175,302,325,300,325,449,175,450,175,302),
            line(325,375,175,375))
        val smaller = present.reversed().map { path -> path.reversed().map { SketchPoint(it.x/5,it.y/5) } }
        assertEquals("present",SketchMatcher.classify(present).first().word)
        assertEquals("present",SketchMatcher.classify(smaller).first().word)
        val tree = listOf(line(50,5,0,85,90,85,50,5),line(45,85,45,95,55,95,55,85))
        assertEquals("tree",SketchMatcher.classify(tree).first().word)
        assertTrue(SketchMatcher.classify(listOf(line(1,1,1,90))).isEmpty())
        assertTrue(SketchMatcher.classify(emptyList()).isEmpty())
    }

    @Test fun identicalRemoteStrokesScoreOnlyAgainstMatchingPrompt() {
        fun cross(word: String): SketchGame {
            val game = drawing(word)
            game.tap(SketchKey.OK)
            repeat(10) { game.tap(SketchKey.RIGHT) }
            game.tap(SketchKey.OK)
            repeat(5) { game.tap(SketchKey.LEFT); game.tap(SketchKey.UP) }
            game.tap(SketchKey.OK)
            repeat(10) { game.tap(SketchKey.DOWN) }
            game.tap(SketchKey.OK)
            game.advance(1f)
            return game
        }
        val yes = cross("snowflake")
        val no = cross("tree")
        assertEquals(yes.current.guesses,no.current.guesses)
        assertEquals("snowflake",yes.current.guesses.first().word)
        assertEquals(SketchPhase.FEEDBACK,yes.phase)
        assertEquals(1,yes.score)
        assertEquals(SketchPhase.DRAW,no.phase)
        assertEquals(0,no.score)
    }

    @Test fun holdReleasePauseRestoreEraseRestartAndExit() {
        val game = drawing()
        game.tap(SketchKey.OK)
        game.key(SketchKey.RIGHT)
        repeat(40) { game.advance(.1f) }
        assertEquals(SketchGame.WIDTH,game.cursor.x,0f)
        game.key(SketchKey.RIGHT,false)
        assertFalse(game.moving)
        game.key(SketchKey.LEFT)
        game.tap(SketchKey.BACK)
        val remaining = game.remaining
        assertFalse(game.moving)
        game.advance(20f)
        val restored = SketchGame(false)
        restored.restore(game.save())
        assertTrue(restored.muted)
        assertEquals(SketchPhase.PAUSE,restored.phase)
        assertEquals(remaining,restored.remaining,0f)
        assertEquals(game.current.ink,restored.current.ink)
        restored.tap(SketchKey.DOWN)
        restored.tap(SketchKey.OK)
        assertEquals(SketchPhase.DRAW,restored.phase)
        assertTrue(restored.current.ink.isEmpty())
        assertFalse(restored.drawing)
        restored.tap(SketchKey.BACK)
        repeat(3) { restored.tap(SketchKey.DOWN) }
        restored.tap(SketchKey.OK)
        assertFalse(restored.muted)
        restored.tap(SketchKey.UP)
        restored.tap(SketchKey.OK)
        assertEquals(SketchPhase.TASK,restored.phase)
        assertEquals(30f,restored.remaining,0f)
        restored.tap(SketchKey.OK)
        restored.tap(SketchKey.BACK)
        restored.tap(SketchKey.UP)
        restored.tap(SketchKey.OK)
        assertEquals(SketchPhase.EXIT,restored.phase)
    }

    @Test fun fourTimeoutsDetailsBackAndPlayAgain() {
        val game = drawing()
        repeat(4) { i ->
            if (i > 0) game.tap(SketchKey.OK)
            assertEquals(i,game.index)
            game.advance(29.9f)
            assertEquals(SketchPhase.DRAW,game.phase)
            game.advance(.2f)
            assertEquals(SketchPhase.FEEDBACK,game.phase)
            game.advance(3f)
        }
        assertEquals(0,game.score)
        assertEquals(SketchPhase.RESULTS,game.phase)
        game.tap(SketchKey.UP)
        game.tap(SketchKey.OK)
        assertEquals(SketchPhase.DETAIL,game.phase)
        game.tap(SketchKey.LEFT)
        assertEquals(3,game.focus)
        game.tap(SketchKey.BACK)
        game.tap(SketchKey.DOWN)
        game.tap(SketchKey.OK)
        assertEquals(SketchPhase.TASK,game.phase)
        assertEquals(0,game.index)
    }
}
