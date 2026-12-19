/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class GymTest {
    @Test fun footerRemembersEveryColumnAndDoesNotOverlapTheLastRow() {
        val row = villageSections.last()
        assertEquals(gymCards, row.cards)
        for ((col, card) in gymCards.withIndex()) {
            val m = VillageModel().apply { select(card) }
            m.select(m.move(Way.DOWN))
            assertEquals(Stop.TOP, m.focus)
            assertEquals(card, m.move(Way.UP))
            assertEquals(card, m.back())
            for (way in listOf(Way.LEFT, Way.RIGHT, Way.DOWN)) assertEquals(Stop.TOP, m.move(way))
            assertEquals((GYM_END + FOOTER_HEIGHT).toFloat(), m.camera() + VH, 0f)
            assertTrue(row.centerY(col) + (CARD_HEIGHT / 2 + 12) * CARD_FOCUS_SCALE < m.camera())
        }
    }

    @Test fun tenPressesReachGliderAndAllThreeGamesKeepTheColumn() {
        val m = VillageModel()
        repeat(10) { m.select(m.move(Way.DOWN)) }
        assertEquals(Stop.GLIDER, m.focus)
        assertEquals(listOf("mercator", "glider", "runner"), gymCards.map { it.asset })
        for ((column, card) in gymCards.withIndex()) {
            m.select(card)
            assertEquals(discoCards[column], m.move(Way.UP))
            assertEquals(discoCards[column], m.back())
            assertEquals("scene_" + card.asset, card.labelKey)
            assertTrue(card in animatedCards)
            for (suffix in listOf(".json", "_preview.png")) {
                assertTrue(File("src/main/assets/dorf", card.asset + suffix).length() > 0)
            }
        }
    }

    @Test fun bothLoopsAndThePushUpCueKeepTimeWhenFramesAreSkipped() {
        assertEquals(0f, gymLoopProgress(1600, 16))
        assertEquals(.5f, gymLoopProgress(1200, 72))
        assertEquals(0f, gymLoopProgress(2400, 72))
        assertFalse(gymPushUp(0, 33))
        assertTrue(gymPushUp(33, 72))
        assertFalse(gymPushUp(72, 1633))
        assertTrue(gymPushUp(1633, 1700))
        assertFalse(gymPushUp(1700, 1700))
        val between = GYM - VH / 2f
        assertTrue(scienceGain(discoProgress(between)) > 0f)
        assertTrue(scienceGain(gymProgress(between)) > 0f)
        assertEquals(0f, gymProgress((GYM - VH).toFloat()))
        assertEquals(1f, gymProgress(GYM_END.toFloat()))
    }
}
