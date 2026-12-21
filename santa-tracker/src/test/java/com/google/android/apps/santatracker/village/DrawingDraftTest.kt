// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DrawingDraftTest {
    @get:Rule val folder = TemporaryFolder()
    private val cache get() = File(folder.root,"canvas-v1.draft")
    private val draft get() = DrawingDraft(cache,this) { 1_000_000_000L }

    @Test fun onlyTheSuspendedTaskRecoversItsOwnCompleteLayer() {
        val first = draft
        val ink = ByteArray(1600*900*4) { (it % 127).toByte() }
        first.save { it.write(ink) }
        val token = checkNotNull(first.token)
        val reopened = draft
        assertNull(reopened.restore(null) { it.readInt() })
        assertNull(reopened.restore("different task") { it.readInt() })
        assertArrayEquals(ink,reopened.restore(token) { input ->
            ByteArray(ink.size).also(input::readFully)
        })
        assertTrue(cache.length() in 1..DrawingDraft.LIMIT.toLong())
        // Even a truncated checksum, after the last pixel, must reject the entire layer.
        RandomAccessFile(cache,"rw").use { it.setLength(it.length()-1) }
        assertNull(reopened.restore(token) { input -> ByteArray(ink.size).also(input::readFully) })
        reopened.clear()
        assertNull(reopened.restore(token) { it.readInt() })
        assertFalse(cache.exists())
    }

    @Test fun overwritingInterruptedOrOversizeDraftsNeverExposesAnOlderPicture() {
        val current = draft
        current.save { it.writeInt(7) }
        val first = current.token
        assertEquals(7,current.restore(first) { it.readInt() })
        current.save { it.writeInt(9) }
        assertNull(current.restore(first) { it.readInt() })
        assertEquals(9,current.restore(current.token) { it.readInt() })
        current.save { it.writeInt(10); throw IOException("interrupted") }
        assertNull(current.restore(current.token) { it.readInt() })
        assertFalse(cache.exists())
        current.save { it.write(Random(42).nextBytes(DrawingDraft.LIMIT + 100_000)) }
        assertNull(current.restore(current.token) { it.readInt() })
        assertFalse(cache.exists())
    }

    @Test fun reserveAlsoAppliesToPrivateDrafts() {
        val current = DrawingDraft(cache,this) { PicturePolicy.RESERVE_BYTES + DrawingDraft.LIMIT - 1 }
        current.save { it.writeInt(42) }
        assertNull(current.restore(current.token) { it.readInt() })
        assertFalse(cache.exists())
    }

    @Test fun canvasResumesWithTheSelectedToolAndNoActiveStroke() {
        val catalog = CanvasCatalog(File("src/main/assets/canvas/catalog.tsv").inputStream())
        val canvas = CanvasGame(catalog,true)
        listOf(CanvasInput.OK, CanvasInput.RIGHT, CanvasInput.OK, CanvasInput.OK, CanvasInput.LEFT)
            .forEach { canvas.key(it) }
        assertTrue(canvas.active)
        val current = draft
        current.save(canvas::saveControls)
        val restored = checkNotNull(current.restore(current.token) {
            CanvasGame(catalog,false).apply { restoreControls(it) }
        })
        assertFalse(restored.active)
        assertTrue(restored.muted && restored.dirty)
        assertEquals(CanvasMode.DRAW, restored.mode)
        assertEquals(canvas.tool, restored.tool)
        assertEquals(canvas.index, restored.index)
        assertEquals(canvas.x, restored.x,0f)
        listOf(CanvasInput.BACK, CanvasInput.BACK, CanvasInput.BACK, CanvasInput.RIGHT)
            .forEach { restored.key(it) }
        assertEquals(CanvasMode.LEAVE,restored.mode)
        current.save(restored::saveControls)
        val again = checkNotNull(current.restore(current.token) {
            CanvasGame(catalog,false).apply { restoreControls(it) }
        })
        assertEquals(0,again.choice)
        assertNotEquals(CanvasEffect.EXIT,again.key(CanvasInput.OK))
    }

    @Test fun givingKeepsEachUnsavedFlagAndTheCurrentOrnament() {
        val catalog = GivingCatalog(File("src/main/assets/giving/catalog.tsv").inputStream())
        val game = GivingGame(catalog,true)
        repeat(5) {
            listOf(GivingInput.OK,GivingInput.OK,GivingInput.LEFT,GivingInput.BACK,
                GivingInput.BACK,GivingInput.RIGHT).forEach { key -> game.key(key) }
        }
        game.saved(2)
        listOf(GivingInput.LEFT,GivingInput.OK,GivingInput.OK,GivingInput.UP).forEach { game.key(it) }
        val current = draft
        current.save(game::saveControls)
        val restored = checkNotNull(current.restore(current.token) {
            GivingGame(catalog,false).apply { restoreControls(it) }
        })
        assertEquals(GivingMode.DRAW,restored.mode)
        assertTrue(restored.muted && restored.unsaved)
        assertFalse(restored.drawing)
        assertEquals(game.y,restored.y,0f)
        assertEquals(4,restored.index)
        listOf(0,1,3).forEach(restored::saved)
        assertTrue(restored.unsaved)
        restored.saved()
        assertFalse(restored.unsaved)
    }
}
