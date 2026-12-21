/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.GivingInput.*
import java.io.File
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GivingGameTest {
    private val dir = File("src/main/assets/giving")
    private val catalog = GivingCatalog(dir.resolve("catalog.tsv").inputStream())
    private val game = GivingGame(catalog,true,Random(14875))
    private fun press(vararg sequence: GivingInput) = sequence.map(game::key).last()

    @Test fun offlineCatalogMatchesFiveOriginalOrnamentsAndTheActualWebTools() {
        assertEquals(listOf("khan-academy","libraries-without-borders","code","donors-choose","pratham-books"),
            catalog.motifs)
        assertEquals(12,catalog.pens.size)
        assertEquals(10,catalog.colors.take(10).distinct().size)
        assertEquals(listOf("rainbow","eraser"),catalog.pens.takeLast(2))
        val bytes = dir.resolve("art.bin").readBytes()
        var start = 0
        for ((key,f) in catalog.frames) {
            assertEquals(key,start,f.offset)
            assertTrue(key,f.length > 12 && f.w > 0 && f.h > 0)
            assertEquals("RIFF",String(bytes,f.offset,4,Charsets.US_ASCII))
            assertEquals("WEBP",String(bytes,f.offset+8,4,Charsets.US_ASCII))
            start += f.length
        }
        assertEquals(bytes.size,start)
        for (id in catalog.motifs) {
            assertTrue("hover-$id" in catalog.frames)
            val guide = catalog.frames.getValue(id)
            assertEquals(guide.w,guide.h)
        }
        assertTrue(catalog.pens.all { it in catalog.frames })
        assertFalse(catalog.frames.keys.any { it.contains("logo") || it.contains("print") })
    }

    @Test fun arrowKeysReachAllPensAndThicknessesWithoutMenuKey() {
        for (row in 0..3) {
            for (col in 0..2) {
                val g = GivingGame(catalog,true)
                g.key(OK)
                g.key(BACK)
                repeat(row) { g.key(DOWN) }
                repeat(col) { g.key(RIGHT) }
                g.key(OK)
                assertEquals(GivingMode.DRAW,g.mode)
                assertEquals(3*row+col,g.pen)
                assertEquals(GivingEffect.START,g.key(OK))
                if (g.pen != 10) assertEquals(catalog.colors[g.pen],g.ink)
                assertEquals(g.pen == 11,g.erasing)
                if (g.erasing) assertEquals(-1,g.ink)
                g.key(BACK)
                assertFalse(g.drawing)
            }
        }
        press(OK)
        assertEquals(40f,game.strokeWidth,0f)
        for (size in 1..4) {
            press(BACK,UP,LEFT,LEFT,LEFT)
            repeat(size-1) { press(RIGHT) }
            press(OK)
            assertEquals(size*10f,game.strokeWidth,0f)
        }
    }

    @Test fun rainbowChangesBetweenStrokesAndNeverDuringOne() {
        press(OK,BACK,DOWN,DOWN,DOWN,RIGHT,OK)
        assertEquals(10,game.pen)
        val seen = mutableSetOf<Int>()
        repeat(8) {
            assertEquals(GivingEffect.START,press(OK))
            val ink = game.ink
            seen += ink
            game.move(10000f,-13000f)
            assertEquals(280f,hypot(game.x,game.y),.001f)
            press(LEFT,DOWN)
            assertEquals(ink,game.ink)
            assertEquals(GivingEffect.STOP,press(OK))
        }
        assertTrue(seen.size > 1)
    }

    @Test fun changingAndClearingOneDrawingDoesNotDiscardTheOtherFour() {
        repeat(5) {
            assertEquals(it,game.index)
            press(OK,OK,RIGHT,BACK,BACK,RIGHT)
            assertEquals(GivingMode.GALLERY,game.mode)
            assertFalse(game.drawing)
        }
        assertEquals(0,game.index)
        press(OK,BACK,LEFT)
        assertEquals(GivingAction.ORNAMENT,game.action)
        press(LEFT)
        assertEquals(4,game.index)
        press(DOWN,DOWN,DOWN,OK)
        assertEquals(GivingMode.CLEAR,game.mode)
        assertFalse(game.confirm)
        assertEquals(GivingEffect.CLICK,press(OK))
        assertEquals(GivingEffect.CLEAR,press(OK,RIGHT,OK))
        assertTrue(game.unsaved)
        press(BACK)
        repeat(4) {
            press(RIGHT)
            assertTrue(game.unsaved)
            game.saved()
        }
        assertFalse(game.unsaved)
        assertEquals(GivingEffect.EXIT,press(BACK))
    }

    @Test fun duplicateClearsOnlyTheExportedOrnament() {
        press(OK,OK,BACK,BACK,RIGHT,OK,OK,BACK,BACK)
        assertEquals(1,game.index)
        game.exportFinished(0,PictureResult.DUPLICATE)
        game.exportFinished(1,PictureResult.LIMIT)
        assertTrue(game.unsaved)
        press(BACK)
        assertEquals(GivingMode.LEAVE,game.mode)
        press(BACK)
        game.exportFinished(1,PictureResult.DUPLICATE)
        assertFalse(game.unsaved)
        assertEquals(GivingEffect.EXIT,press(BACK))
    }

    @Test fun infoSoundExportAndSafeExitRemainReachableFromTheRemote() {
        press(OK,OK,BACK,LEFT,DOWN,OK)
        assertEquals(GivingMode.INFO,game.mode)
        assertEquals(GivingEffect.SCROLL,press(DOWN))
        assertEquals(GivingEffect.SAVE,press(BACK,DOWN,OK))
        assertTrue(game.unsaved) // The save request alone cannot clear unsaved work.
        assertEquals(GivingEffect.SOUND,press(DOWN,DOWN,OK))
        assertFalse(game.muted)
        press(DOWN,OK,BACK)
        assertEquals(GivingMode.LEAVE,game.mode)
        assertFalse(game.confirm)
        press(OK)
        assertEquals(GivingMode.GALLERY,game.mode)
        assertTrue(game.unsaved)
        assertEquals(GivingEffect.EXIT,press(BACK,RIGHT,OK))
    }
}
