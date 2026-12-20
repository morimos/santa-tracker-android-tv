/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FinaleTest {
    @Test fun twoGamesFollowTheGymAndRemainSeparateFromTheReturnButton() {
        val row = villageSections[Stop.DODGE.row - 1]
        assertEquals(listOf(Stop.DODGE, Stop.DROP), row.cards)
        assertEquals(listOf("snowdodgeball", "presentdrop"), row.cards.map { it.asset })
        assertTrue(File("src/main/assets/dorf/footer_0.webp").length() > 0)
        for ((index, game) in row.cards.withIndex()) {
            assertTrue(game in animatedCards)
            assertEquals("scene_" + game.asset, game.labelKey)
            assertTrue(File("src/main/assets/dorf", game.asset + ".json").length() > 0)
            val m = VillageModel().apply { select(game) }
            assertEquals(12, m.page)
            assertEquals(Stop.DODGE, m.move(Way.LEFT))
            assertEquals(Stop.DROP, m.move(Way.RIGHT))
            m.select(m.move(Way.DOWN))
            val tile = if (index == 0) Stop.PICTURES else Stop.RECORDS
            assertEquals(tile, m.focus)
            assertEquals(game, m.move(Way.UP))
            assertEquals(game, m.back())
            val camera = m.camera()
            m.select(m.move(Way.DOWN))
            assertEquals(Stop.TOP, m.focus)
            assertEquals(tile, m.move(Way.UP))
            assertEquals(tile, m.back())
            for (way in listOf(Way.LEFT, Way.RIGHT, Way.DOWN)) assertEquals(Stop.TOP, m.move(way))
            assertEquals(camera, m.camera(), 0f)
            assertTrue(row.centerY(index) + (CARD_HEIGHT / 2 + 12) * CARD_FOCUS_SCALE < m.camera())
        }
    }

    @Test fun collectionIsOneScreenAndSwitchingSidesKeepsTheReturnPath() {
        val row = villageSections.last()
        assertEquals(listOf(Stop.PICTURES, Stop.RECORDS), row.cards)
        assertEquals(listOf("gallery_title", "records_title"), row.cards.map { it.labelKey })
        assertEquals(FINALE_END, row.cameraY)
        assertTrue(row.centerY(0) + (row.cardHeight / 2 + 12) * CARD_FOCUS_SCALE < RETURN_Y - 52)
        assertTrue(RETURN_Y + 52 < row.cameraY + VH * .95f)
        for (art in listOf("bg_finalscore.webp", "penguin_swim_banner.webp")) {
            assertTrue(File("src/main/assets/dorf", art).length() > 0)
        }
        for (tile in row.cards) {
            assertFalse(tile in animatedCards)
            val m = VillageModel().apply { select(tile) }
            assertEquals(Stop.PICTURES, m.move(Way.LEFT))
            assertEquals(Stop.RECORDS, m.move(Way.RIGHT))
            val other = if (tile == Stop.PICTURES) Stop.RECORDS else Stop.PICTURES
            m.select(other)
            m.select(Stop.MENU)
            val restored = VillageModel(m.focus, m.page, m.column)
            assertEquals(other, restored.back())
            restored.select(other)
            assertEquals(if (other == Stop.PICTURES) Stop.DODGE else Stop.DROP, restored.move(Way.UP))
        }
    }

    @Test fun everyEntryColumnSurvivesMenuBackAndRecreation() {
        for ((col, card) in gymCards.withIndex()) {
            val m = VillageModel().apply { select(card) }
            val game = if (col == 2) Stop.DROP else Stop.DODGE
            assertEquals(game, m.inPage(12))
            m.select(m.move(Way.DOWN))
            assertEquals(game, m.focus)
            m.select(Stop.MENU)
            assertEquals(game, m.back())
            assertEquals(game, m.move(Way.DOWN))
            val restored = VillageModel(m.focus, m.page, m.column).apply { select(game) }
            assertEquals(card, restored.move(Way.UP))
            assertEquals(card, restored.back())
        }
    }

    @Test fun changingSidesSelectsTheCorrespondingOuterColumn() {
        val m = VillageModel()
        repeat(12) { m.select(m.move(Way.DOWN)) }
        assertEquals(Stop.DODGE, m.focus)
        m.select(m.move(Way.LEFT))
        assertEquals(Stop.GLIDER, m.move(Way.UP))
        m.select(m.move(Way.RIGHT))
        assertEquals(Stop.DROP, m.focus)
        assertEquals(Stop.RUNNER, m.move(Way.UP))
        m.select(m.move(Way.LEFT))
        assertEquals(Stop.DODGE, m.focus)
        assertEquals(Stop.MERCATOR, m.back())
    }
}
