/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.DataInputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostcardStudioTest {
    @Test fun all64PicturesAreAvailableAndBothBeltsWrap() {
        val studio = PostcardStudio(true)
        val seen = mutableSetOf<Pair<Int, Int>>()
        repeat(8) { figure ->
            repeat(8) { scene ->
                assertEquals(scene, studio.background)
                assertEquals(figure, studio.character)
                assertTrue(seen.add(studio.background to studio.character))
                assertEquals(StudioAction.MOVE, studio.press(StudioKey.RIGHT, 0))
            }
            studio.press(StudioKey.DOWN, 0)
        }
        assertEquals(64, seen.size)
        assertEquals(0 to 0, studio.background to studio.character)
        studio.press(StudioKey.UP, 0)
        studio.press(StudioKey.LEFT, 0)
        assertEquals(7 to 7, studio.background to studio.character)
        assertEquals(StudioAction.EXIT, studio.press(StudioKey.BACK, 0))
    }

    @Test fun onlyHeldArrowsWaitForTheHalfSecondTransition() {
        val studio = PostcardStudio(false)
        studio.press(StudioKey.LEFT, 10)
        assertEquals(StudioAction.NONE, studio.press(StudioKey.LEFT, 509, repeated = true))
        assertEquals(StudioAction.MOVE, studio.press(StudioKey.LEFT, 510, repeated = true))
        assertEquals(StudioAction.MOVE, studio.press(StudioKey.UP, 520))
        assertEquals(6 to 7, studio.background to studio.character)
        assertEquals(StudioAction.AUDIO, studio.press(StudioKey.MENU, 530))
        assertEquals(StudioAction.NONE, studio.press(StudioKey.MENU, 1200, repeated = true))
        assertTrue(studio.muted)
    }

    @Test fun openingPreviewAndHoldingOkCannotSaveOrDismissIt() {
        val studio = PostcardStudio(true, 5, 6)
        assertEquals(StudioAction.UPDATE, studio.press(StudioKey.OK, 0))
        assertEquals(StudioMode.PREVIEW_EDIT, studio.mode)
        assertEquals(StudioAction.NONE, studio.press(StudioKey.OK, 600, repeated = true))
        assertEquals(StudioAction.NONE, studio.press(StudioKey.RIGHT, 700, repeated = true))
        assertEquals(StudioMode.PREVIEW_EDIT, studio.mode)
        studio.press(StudioKey.RIGHT, 800)
        studio.press(StudioKey.LEFT, 900)
        studio.press(StudioKey.OK, 1000)
        assertFalse(studio.preview)
        studio.press(StudioKey.OK, 1100)
        studio.press(StudioKey.RIGHT, 1200)
        assertEquals(StudioAction.UPDATE, studio.press(StudioKey.BACK, 1300))
        assertFalse(studio.preview)
        assertEquals(5 to 6, studio.background to studio.character)
        assertEquals(StudioAction.EXIT, studio.press(StudioKey.BACK, 1400))
    }

    @Test fun soundIsReachableWithOnlyTheDpadAndNeverArmsSave() {
        val studio = PostcardStudio(true, preview = true)
        repeat(2) { studio.press(StudioKey.LEFT, 0) }
        assertEquals(StudioMode.PREVIEW_SOUND, studio.mode)
        assertEquals(StudioAction.AUDIO, studio.press(StudioKey.OK, 1))
        assertFalse(studio.muted)
        assertEquals(StudioAction.NONE, studio.press(StudioKey.OK, 2, repeated = true))
        studio.press(StudioKey.RIGHT, 3)
        assertEquals(StudioMode.PREVIEW_EDIT, studio.mode)
        assertEquals(StudioAction.UPDATE, studio.press(StudioKey.OK, 4))
        assertFalse(studio.preview)
    }

    @Test fun publicationIsExplicitSingleShotAndRetryable() {
        val studio = PostcardStudio(false, 2, 4)
        studio.press(StudioKey.OK, 0)
        studio.press(StudioKey.RIGHT, 1)
        assertEquals(StudioMode.PREVIEW_SAVE, studio.mode)
        assertEquals(StudioAction.NONE, studio.press(StudioKey.OK, 2, repeated = true))
        assertEquals(StudioAction.SAVE, studio.press(StudioKey.OK, 3))
        for (key in StudioKey.values()) assertEquals(StudioAction.NONE, studio.press(key, 4))
        assertEquals(StudioMode.SAVING, studio.mode)
        studio.saved(false)
        assertEquals(StudioMode.PREVIEW_SAVE, studio.mode)
        assertEquals(StudioAction.SAVE, studio.press(StudioKey.OK, 5))
        studio.saved(true)
        assertEquals(StudioMode.COMPOSE, studio.mode)
        assertEquals(2 to 4, studio.background to studio.character)
        assertFalse(studio.muted)
    }

    @Test fun restoringPreviewRetainsPictureWithoutRestoringSaveFocus() {
        val studio = PostcardStudio(true, 3, 5, preview = true)
        studio.press(StudioKey.RIGHT, 0)
        val copy = PostcardStudio(studio.muted, studio.background, studio.character, studio.preview)
        assertEquals(StudioMode.PREVIEW_EDIT, copy.mode)
        assertEquals(3 to 5, copy.background to copy.character)
        assertTrue(copy.muted)
        val invalid = PostcardStudio(true, -1, 8)
        assertEquals(0 to 0, invalid.background to invalid.character)
    }

    @Test fun offlineLayersHaveTheWebCropAndOnlyFiguresUseTransparency() {
        fun png(name: String, width: Int, height: Int, type: Int) {
            DataInputStream(File("src/main/assets/postcard/$name.png").inputStream()).use {
                assertEquals(0x89504e47.toInt(), it.readInt())
                assertEquals(0x0d0a1a0a, it.readInt())
                assertEquals(13, it.readInt())
                assertEquals(0x49484452, it.readInt())
                assertEquals(width, it.readInt())
                assertEquals(height, it.readInt())
                assertEquals(8, it.readUnsignedByte())
                assertEquals(type, it.readUnsignedByte())
            }
        }
        repeat(8) {
            png("bg$it", 850, 500, 2)
            png("fg$it", 850, 500, 6)
        }
        png("bgs-small", 1120, 140, 6)
        png("fgs-small", 200, 944, 6)
        png("sprite", 660, 401, 6)
    }

    @Test fun localAudioCoversAllFiguresAndBothSelectors() {
        fun audio(name: String) {
            DataInputStream(File("src/main/res/raw/$name.ogg").inputStream()).use {
                assertEquals(name, 0x4f676753, it.readInt()) // OggS
            }
        }
        repeat(8) { audio("postcard_voice$it") }
        repeat(3) { audio("postcard_bg$it"); audio("postcard_fg$it") }
        audio("postcard_factory")
        audio("maker_music")
    }
}
