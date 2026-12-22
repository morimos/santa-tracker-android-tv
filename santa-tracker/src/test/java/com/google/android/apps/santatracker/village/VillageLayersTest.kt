// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class VillageLayersTest {
    private val rooms = listOf(PLAYROOM, MOVIES, TRANSIT, SCIENCE, WORKSHOP, KITCHEN,
        NURSERY, GREENHOUSE, WRAPPING, DISCO, GYM, FINALE).zipWithNext()

    @Test fun restingOnACardOnlyDrawsItsOwnRoom() {
        val model = VillageModel()
        rooms.indices.forEach { index ->
            villageSections[index].cards.forEach { card ->
                model.select(card)
                val visible = rooms.filter { (start, end) -> villageRoomVisible(model.camera(), start, end) }
                assertEquals(card.name, listOf(rooms[index]), visible)
            }
        }
    }

    @Test fun returningFromWrapBattleKeepsTheDividerWithoutEvictingTheDiscoPose() {
        val model = VillageModel()
        model.select(Stop.BATTLE)
        val camera = model.camera()
        assertTrue(villageDividerVisible(camera, WRAPPING_END))
        assertFalse(villageRoomVisible(camera, WRAPPING, WRAPPING_END))
        assertTrue(villageRoomVisible(camera, DISCO, DISCO_END))
        assertFalse(villageDividerVisible(camera, DISCO_END))
    }

    @Test fun scrollPosesShareOneTextureOnlyAtRest() {
        for (layer in listOf("transithub_3", "sciencelab_2", "toymaking_2", "nursery_3",
            "greenhouse_2", "wrapping_2", "disco_2")) {
            assertEquals(layer, SCROLL_TEXTURE, villageTextureKey(layer, moving = false))
            assertNull(layer, villageTextureKey(layer, moving = true))
        }
        assertEquals(MODULE_HEIGHT + 2, -2 + SCROLL_TEXTURE_HEIGHT)
        for (layer in listOf("nursery_1", "wrapping_1", "disco_1", "greenhouse_1", "gym_1", "gym_2")) {
            assertNull(layer, villageTextureKey(layer, moving = false))
        }
    }

    @Test fun animatedCardsKeepSeparateTexturesEvenDuringCameraMotion() {
        for (card in animatedCards) {
            assertEquals(card.asset, villageTextureKey(card.asset, moving = false))
            assertEquals(card.asset, villageTextureKey(card.asset, moving = true))
        }
        assertEquals("transithub_2", villageTextureKey("transithub_2", moving = true))
        assertEquals(listOf("speedsketch", "santascanvas", "snowbox"),
            nurseryCards.map { villageTextureKey(it.asset, moving = false) })
    }

    @Test fun eachLayerIsDrawnUntilItsLastFractionOfAPixelLeavesTheViewport() {
        for ((start, end) in rooms) {
            val top = (end - DIVIDER_HEIGHT).toFloat()
            assertFalse(villageRoomVisible(start - VH.toFloat(), start, end))
            assertTrue(villageRoomVisible(start - VH + .5f, start, end))
            assertFalse(villageDividerVisible(top - VH, end))
            assertTrue(villageDividerVisible(top - VH + .5f, end))
            assertTrue(villageRoomVisible(top - .5f, start, end))
            assertFalse(villageRoomVisible(top, start, end))
            assertTrue(villageDividerVisible(end - .5f, end))
            assertFalse(villageDividerVisible(end.toFloat(), end))
        }
    }
}
