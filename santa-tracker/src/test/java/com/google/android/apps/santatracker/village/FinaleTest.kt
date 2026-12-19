/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FinaleTest {
    @Test fun twoGamesFollowTheGymAndRemainSeparateFromTheReturnButton() {
        val row = villageSections.last()
        assertEquals("footer", row.titleKey)
        assertEquals(listOf(Stop.DODGE, Stop.DROP), row.cards)
        assertEquals(listOf("snowdodgeball", "presentdrop"), row.cards.map { it.asset })
        assertTrue(File("src/main/assets/dorf/footer_0.webp").length() > 0)
        for ((index, game) in row.cards.withIndex()) {
            assertTrue(game in animatedCards)
            assertEquals("scene_" + game.asset, game.labelKey)
            assertTrue(File("src/main/assets/dorf", game.asset + ".json").length() > 0)
            val m = VillageModel().apply { select(game) }
            assertEquals(11, m.page)
            assertEquals(Stop.DODGE, m.move(Way.LEFT))
            assertEquals(Stop.DROP, m.move(Way.RIGHT))
            m.select(m.move(Way.DOWN))
            assertEquals(Stop.TOP, m.focus)
            assertEquals(game, m.move(Way.UP))
            assertEquals(game, m.back())
            for (way in listOf(Way.LEFT, Way.RIGHT, Way.DOWN)) assertEquals(Stop.TOP, m.move(way))
            assertEquals((FINALE_END + FOOTER_HEIGHT).toFloat(), m.camera() + VH, 0f)
            assertTrue(row.centerY(index) + (CARD_HEIGHT / 2 + 12) * CARD_FOCUS_SCALE < m.camera())
        }
    }

    @Test fun everyEntryColumnSurvivesMenuBackAndRecreation() {
        for ((col, card) in gymCards.withIndex()) {
            val m = VillageModel().apply { select(card) }
            val game = if (col == 2) Stop.DROP else Stop.DODGE
            assertEquals(game, m.inPage(11))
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
        repeat(11) { m.select(m.move(Way.DOWN)) }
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
