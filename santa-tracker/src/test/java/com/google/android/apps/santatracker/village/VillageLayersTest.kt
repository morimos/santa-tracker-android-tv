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
