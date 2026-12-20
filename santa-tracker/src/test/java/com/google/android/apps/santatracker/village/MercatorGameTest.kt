/* Google Santa Tracker Mercator, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.File
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class MercatorGameTest {
    private val levels = MercatorLevel.read(File("src/main/assets/mercator/levels.bin").inputStream())
    private val cues = mutableListOf<MercatorCue>()
    private fun start(seed: Long = 4L) = MercatorGame(levels,false,seed,cues::add).apply {
        tap(MercatorKey.OK)
    }
    private fun MercatorGame.tap(key: MercatorKey) {
        key(key)
        key(key,false)
    }

    /** Solve by nudging the real selector. No direct writes to position or score. */
    private fun MercatorGame.solve() {
        val piece = pieces[selected]
        assertFalse(piece.matched)
        tap(MercatorKey.OK)
        val dx = piece.shape.x-piece.x
        val dy = piece.shape.y-piece.y
        repeat((abs(dx)/9).roundToInt()) { tap(if (dx < 0) MercatorKey.LEFT else MercatorKey.RIGHT) }
        repeat((abs(dy)/9).roundToInt()) { tap(if (dy < 0) MercatorKey.UP else MercatorKey.DOWN) }
        tap(MercatorKey.OK)
        assertTrue("level $level, " + piece.shape.label, piece.matched)
        assertFalse(carried)
    }

    @Test fun leavingIntroBeforeStartHasNoSelectionToDrawEvenAfterRecreation() {
        for (key in listOf(MercatorKey.BACK,MercatorKey.MENU)) {
            val game = MercatorGame(levels,false)
            assertNull(game.drawableSelection)
            game.tap(key)
            assertEquals(MercatorPhase.EXIT,game.phase)
            assertTrue(game.pieces.isEmpty())
            assertNull(game.drawableSelection)

            val restored = MercatorGame(levels,false)
            restored.restore(game.save())
            assertEquals(MercatorPhase.EXIT,restored.phase)
            assertNull(restored.drawableSelection)
        }
    }

    @Test fun selectionIsDrawnDuringPlayAndResultsButHiddenOnPauseAndExit() {
        val game = start()
        game.tap(MercatorKey.RIGHT)
        val piece = game.pieces[game.selected]
        assertSame(piece,game.drawableSelection)
        game.tap(MercatorKey.BACK)
        assertNull(game.drawableSelection)
        game.tap(MercatorKey.OK)
        assertSame(piece,game.drawableSelection)
        game.advance(40.0)
        assertEquals(MercatorPhase.RESULT,game.phase)
        assertSame(piece,game.drawableSelection)
        game.tap(MercatorKey.BACK)
        assertEquals(MercatorPhase.EXIT,game.phase)
        assertNull(game.drawableSelection)
    }

    @Test fun allOriginalRingsCanBeMatched() {
        assertEquals(listOf(3,12,11,17,11,16,18,11,13,33),levels.map { it.shapes.size })
        val shapes = levels.flatMap { it.shapes }
        assertEquals(118,shapes.map { it.label }.distinct().size)
        for (shape in shapes) {
            assertTrue(shape.x in 28.0..1043.0 && shape.y in shape.minY..shape.maxY)
            assertTrue(shape.target.all { it.size >= 2 && it.size % 2 == 0 })
            val piece = MercatorPiece(shape,0)
            piece.position(shape.x,shape.y)
            assertTrue(shape.matches(piece.rings))
            for (i in piece.rings.indices) {
                assertArrayEquals(shape.target[i],piece.rings[i],.001f)
            }
            piece.position(shape.x+20,shape.y)
            assertTrue(shape.matches(piece.rings))
            piece.position(shape.x+21,shape.y)
            assertFalse(shape.matches(piece.rings))
        }
    }

    @Test fun geodesicFinaleChangesScaleAndAllWorldPiecesRemainPlayable() {
        val final = levels.last()
        for (shape in final.shapes) {
            val p = MercatorPiece(shape,0)
            p.position(shape.x,final.map.y(0.0))
            val width = p.rings.maxOf { ring -> ring.indices.step(2).maxOf { ring[it] } } -
                p.rings.minOf { ring -> ring.indices.step(2).minOf { ring[it] } }
            if (shape.label == "gl_country_name") assertTrue(width < (shape.right - shape.left)*.6)
            for (offset in listOf(-4.5,4.5)) {
                p.position(shape.x + offset, shape.y + offset)
                assertTrue(shape.label,shape.matches(p.rings))
                p.position(10.0,offset*1000)
                assertTrue(p.rings.all { ring -> ring.all { it.isFinite() } })
            }
        }
        assertTrue(final.shapes.any { it.label == "trivia_hard_009_answer2" })
        assertTrue(final.shapes.any { it.label == "trivia_beginner_095_answer1" })
    }

    @Test fun tenRoundsAndSixtyOnePlacementsWithOnlyTheRemote() {
        val game = start()
        for (level in 1..10) {
            assertEquals(level,game.level)
            assertEquals(40 + (level-1)*50,game.seconds)
            val count = when (level) { 1 -> 3; 10 -> 10; else -> 6 }
            assertEquals(count,game.pieces.size)
            assertEquals(count,game.pieces.map { it.shape.label }.distinct().size)
            assertTrue(game.pieces.none { it.shape.matches(it.rings) })
            repeat(count) { game.solve() }
            assertTrue(game.changing)
            game.tap(MercatorKey.OK)
            assertFalse(game.carried)
            game.advance(2.75)
        }
        assertEquals(61*250,game.score)
        assertEquals(61,cues.count { it == MercatorCue.MATCH })
        assertEquals(9,cues.count { it == MercatorCue.OPEN })
        assertTrue(game.won)
        game.tap(MercatorKey.DOWN)
        game.tap(MercatorKey.OK)
        assertEquals(MercatorPhase.EXIT,game.phase)
    }

    @Test fun focusMovesInBothAxesEvenWhenPiecesOverlap() {
        val game = start()
        for (p in game.pieces) p.position(500.0,360.0)
        game.tap(MercatorKey.LEFT)
        game.tap(MercatorKey.RIGHT)
        assertEquals(0,game.selected)
        for (key in listOf(MercatorKey.DOWN,MercatorKey.UP,MercatorKey.LEFT,MercatorKey.RIGHT)) {
            val seen = mutableSetOf<Int>()
            repeat(3) {
                game.tap(key)
                seen.add(game.selected)
            }
            assertEquals(3,seen.size)
        }
    }

    @Test fun timeSinceLevelStartAffectsAllThreeScoreBonuses() {
        for ((time,award) in listOf(2.99 to 250,3.0 to 200,6.0 to 150,9.0 to 100)) {
            val game = start()
            game.advance(time)
            game.solve()
            game.solve()
            assertEquals(award*2,game.score)
        }
    }

    @Test fun tapHoldReleaseCancelAndWrongDrop() {
        val game = start()
        val p = game.pieces[game.selected]
        val x = p.x
        val direction = if (x > 500) MercatorKey.LEFT else MercatorKey.RIGHT
        game.tap(MercatorKey.OK)
        game.tap(direction)
        assertEquals(9.0,abs(p.x-x),.001)
        game.key(direction)
        game.advance(.6)
        game.key(direction,false)
        val end = p.x
        assertTrue(abs(end-x)>100)
        game.advance(.3)
        assertEquals(end,p.x,.0)
        game.tap(MercatorKey.BACK)
        assertTrue(game.active)
        assertFalse(game.carried)
        assertEquals(x,p.x,.0)
        game.tap(MercatorKey.OK)
        game.tap(MercatorKey.OK)
        assertEquals(0,game.score)
        assertFalse(p.matched)
        assertEquals(MercatorCue.PLACE,cues.last())
    }

    @Test fun pauseAndRecreationPreserveEvenAPartialMove() {
        val game = start()
        game.solve()
        game.tap(MercatorKey.OK)
        game.key(MercatorKey.DOWN)
        game.advance(.25)
        val restored = start(99)
        restored.restore(game.save())
        game.pause()
        assertTrue(restored.carried)
        assertEquals(MercatorPhase.PAUSE,restored.phase)
        restored.advance(45.0)
        assertArrayEquals(game.save(),restored.save())
        repeat(2) { restored.tap(MercatorKey.DOWN) }
        restored.tap(MercatorKey.OK)
        assertTrue(restored.muted)
        restored.tap(MercatorKey.BACK)
        restored.tap(MercatorKey.BACK)
        assertFalse(restored.carried)
        assertTrue(restored.active)
        restored.tap(MercatorKey.MENU)
        restored.tap(MercatorKey.DOWN)
        restored.tap(MercatorKey.OK)
        assertEquals(0,restored.score)
        assertEquals(40,restored.seconds)
    }

    @Test fun pauseDuringLevelTransitionAndTimeoutRestart() {
        val game = start()
        repeat(3) { game.solve() }
        game.advance(1.25)
        game.tap(MercatorKey.BACK)
        game.advance(20.0)
        assertEquals(1,game.level)
        val again = start()
        again.restore(game.save())
        again.tap(MercatorKey.OK)
        again.advance(1.5)
        assertEquals(2,again.level)
        assertEquals(90,again.seconds)
        again.advance(90.0)
        assertFalse(again.won)
        assertEquals(MercatorPhase.RESULT,again.phase)
        again.tap(MercatorKey.OK)
        assertEquals(1,again.level)
        assertEquals(40,again.seconds)
        again.tap(MercatorKey.BACK)
        again.tap(MercatorKey.UP)
        again.tap(MercatorKey.OK)
        assertEquals(MercatorPhase.EXIT,again.phase)
    }
}
