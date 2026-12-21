/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.CanvasInput.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CanvasGameTest {
    private val dir = File("src/main/assets/canvas")
    private val catalog = CanvasCatalog(dir.resolve("catalog.tsv").inputStream())
    private val game = CanvasGame(catalog,true)
    private fun press(vararg sequence: CanvasInput): CanvasEffect = sequence.map(game::key).last()

    @Test fun everyOriginalToolHasAnOfflinePreviewAndAllFramesAreIndividuallyDecodableContainers() {
        assertEquals(20,catalog.colors.distinct().size)
        assertEquals(0xffe51c23.toInt(),catalog.colors[game.color])
        assertEquals(listOf(11,16,9,7,9,194,11,1),CanvasGroup.values().map { catalog.groups.getValue(it).size })
        for (tool in catalog.groups.values.flatten()) {
            for (color in catalog.colors.indices) assertTrue(tool,catalog.art(tool,color) in catalog.frames)
            if (tool.startsWith("roller-") || (tool.startsWith("scene-") && tool != "scene-none"))
                assertTrue(tool,tool in catalog.frames)
        }
        val sprays = dir.resolve("sprays.tsv").readLines().map { it.split('\t') }
        assertEquals(7,sprays.map { it[0] }.distinct().size)
        assertTrue(sprays.all { it[1] in catalog.frames && it[6].toInt() > 0 })
        val bytes = dir.resolve("art.bin").readBytes()
        var start = 0
        catalog.frames.forEach { (id,f) ->
            assertEquals(id,start,f.offset)
            assertTrue(id,f.width > 0 && f.height > 0 && f.length > 12)
            assertEquals("RIFF",String(bytes,f.offset,4,Charsets.US_ASCII))
            assertEquals("WEBP",String(bytes,f.offset+8,4,Charsets.US_ASCII))
            start += f.length
        }
        assertEquals(bytes.size,start)
    }

    @Test fun remoteCanReachEveryToolIncludingTheLastStickerAndTheEraser() {
        val visited = mutableSetOf<String>()
        for (group in CanvasGroup.values()) {
            assertEquals(group,game.group)
            press(OK)
            for (i in game.items.indices) {
                if (i%4 != 0) press(RIGHT)
                else if (i != 0) press(LEFT,LEFT,LEFT,DOWN)
                assertEquals(i,game.index)
                visited += game.selected
                val result = press(OK)
                if (group == CanvasGroup.SCENES) assertEquals(CanvasEffect.SCENE,result)
                else {
                    assertEquals(CanvasMode.DRAW,game.mode)
                    assertEquals(game.selected,game.tool)
                    assertEquals(if (game.single) CanvasEffect.STAMP else CanvasEffect.START,press(OK))
                    press(BACK)
                    assertFalse(game.active)
                }
                assertEquals(CanvasMode.GRID,game.mode)
            }
            press(BACK,DOWN)
        }
        assertEquals(258,visited.size)
    }

    @Test fun cursorToggleLimitsAndUnsavedExitConfirmation() {
        assertEquals(CanvasEffect.START,press(OK,OK,OK))
        game.move(3000f,-3000f)
        assertEquals(1600f,game.x,0f)
        assertEquals(0f,game.y,0f)
        assertEquals(CanvasEffect.STOP,press(OK))
        press(OK,MENU)
        assertFalse(game.active)
        assertEquals(CanvasMode.ACTION,game.mode)
        press(BACK,BACK)
        assertEquals(CanvasMode.LEAVE,game.mode)
        press(OK)
        assertEquals(CanvasMode.GROUP,game.mode)
        assertEquals(CanvasEffect.EXIT,press(BACK,RIGHT,OK))
    }

    @Test fun exactDuplicateLetsThePlayerLeaveAndNewStrokesRequireSavingAgain() {
        press(OK,OK,OK,MENU)
        assertTrue(game.dirty)
        game.exportFinished(PictureResult.DUPLICATE)
        assertEquals(CanvasEffect.EXIT,press(BACK,BACK))
        press(OK,OK,OK,MENU)
        assertTrue(game.dirty)
        press(BACK,BACK)
        assertEquals(CanvasMode.LEAVE,game.mode)
    }

    @Test fun failedOrBlockedExportsKeepTheExitWarning() {
        for (result in listOf(PictureResult.ERROR, PictureResult.UNAVAILABLE, PictureResult.LOW_SPACE,
            PictureResult.LIMIT)) {
            press(OK,OK,OK,MENU)
            game.exportFinished(result)
            press(BACK,BACK)
            assertEquals(result.name,CanvasMode.LEAVE,game.mode)
            press(BACK)
        }
    }

    @Test fun paletteChangesCanBeCancelledAndActionsAreReachableWithoutMenuKey() {
        val red = game.color
        press(LEFT,OK,RIGHT,BACK)
        assertEquals(red,game.color)
        assertEquals(CanvasEffect.COLOR,press(OK,RIGHT,OK))
        assertEquals(red+1,game.color)
        press(BACK,LEFT,DOWN,OK,RIGHT,OK)
        assertEquals(6,game.size)
        press(BACK,LEFT,DOWN,OK,LEFT,OK)
        assertEquals(315,game.angle)
        assertEquals(CanvasEffect.UNDO,press(BACK,LEFT,DOWN,OK))
        assertEquals(CanvasEffect.REDO,press(DOWN,OK))
        assertEquals(CanvasEffect.SNOW,press(DOWN,OK))
        assertEquals(CanvasEffect.SAVE,press(DOWN,OK))
        press(DOWN,OK,OK)
        assertEquals(CanvasMode.ACTION,game.mode)
        assertEquals(CanvasEffect.CLEAR,press(OK,RIGHT,OK))
        assertEquals(CanvasEffect.SOUND,press(DOWN,OK))
        assertFalse(game.muted)
        assertEquals(CanvasEffect.EXIT,press(DOWN,OK))
    }
}
