/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class DiscoTest {
    @Test fun footerRemembersEveryColumnAndDoesNotOverlapTheLastRow() {
        val row = villageSections.last()
        assertEquals(discoCards, row.cards)
        for ((col, card) in discoCards.withIndex()) {
            val m = VillageModel().apply { select(card) }
            m.select(m.move(Way.DOWN))
            assertEquals(Stop.TOP, m.focus)
            assertEquals(card, m.move(Way.UP))
            assertEquals(card, m.back())
            for (way in listOf(Way.LEFT, Way.RIGHT, Way.DOWN)) assertEquals(Stop.TOP, m.move(way))
            assertEquals((DISCO_END + FOOTER_HEIGHT).toFloat(), m.camera() + VH, 0f)
            assertTrue(row.centerY(col) + (CARD_HEIGHT / 2 + 12) * CARD_FOCUS_SCALE < m.camera())
        }
    }

    @Test fun ninePressesReachJamAndEveryCardRestoresItsColumn() {
        val m = VillageModel()
        repeat(9) { m.select(m.move(Way.DOWN)) }
        assertEquals(Stop.JAM, m.focus)
        assertEquals(listOf("codeboogie","jamband","wrapbattle"), discoCards.map { it.asset })
        assertEquals(listOf("scene_codeboogie","scene_jamband","scene_wrap"), discoCards.map { it.labelKey })
        val art = File("src/main/assets/dorf")
        for ((column, card) in discoCards.withIndex()) {
            m.select(card)
            assertEquals(wrappingCards[column], m.back())
            assertEquals(wrappingCards[column], m.move(Way.UP))
            m.select(Stop.MENU)
            val restored = VillageModel(m.focus, m.page, m.column)
            assertEquals(card, restored.move(Way.DOWN))
            assertEquals(card, restored.back())
            assertTrue(card in animatedCards)
            assertTrue(art.resolve(card.asset + ".json").length() > 0)
            assertTrue(art.resolve(card.asset + "_preview.png").length() > 0)
        }
    }

    @Test fun discoUsesTheRoomClockAndTheScrollPositionIndependently() {
        assertEquals(0f, discoLoopProgress(0))
        assertEquals(.5f, discoLoopProgress(500))
        assertEquals(0f, discoLoopProgress(1000))
        assertEquals(0L, discoBeat(594))
        assertEquals(1L, discoBeat(595))
        assertEquals(101L, discoBeat(60000))
        val divider = DISCO - VH / 2f
        assertTrue(scienceGain(wrappingProgress(divider)) > 0f)
        assertTrue(scienceGain(discoProgress(divider)) > 0f)
        assertEquals(0f, discoProgress((DISCO - VH).toFloat()))
        assertEquals(1f, discoProgress(DISCO_END.toFloat()))
    }
}
