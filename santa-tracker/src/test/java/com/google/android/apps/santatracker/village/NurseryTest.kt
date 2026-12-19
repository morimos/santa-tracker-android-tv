/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class NurseryTest {
    @Test fun footerRemembersEveryColumnAndDoesNotOverlapTheLastRow() {
        val row = villageSections.last()
        assertEquals(nurseryCards, row.cards)
        for ((col, card) in nurseryCards.withIndex()) {
            val m = VillageModel().apply { select(card) }
            m.select(m.move(Way.DOWN))
            assertEquals(Stop.TOP, m.focus)
            assertEquals(card, m.move(Way.UP))
            assertEquals(card, m.back())
            for (way in listOf(Way.LEFT, Way.RIGHT, Way.DOWN)) assertEquals(Stop.TOP, m.move(way))
            assertEquals((NURSERY_END + FOOTER_HEIGHT).toFloat(), m.camera() + VH, 0f)
            assertTrue(row.centerY(col) + CARD_HEIGHT / 2 + 7 < m.camera())
        }
    }

    @Test fun nurseryRestoresTheSameColumnAfterReopeningTheMenu() {
        val m = VillageModel()
        repeat(6) { m.select(m.move(Way.DOWN)) }
        assertEquals(Stop.CANVAS, m.focus)
        assertEquals(listOf("speedsketch", "santascanvas", "snowbox"), nurseryCards.map { it.asset })
        for ((column, card) in nurseryCards.withIndex()) {
            m.select(card)
            m.select(Stop.MENU)
            val restored = VillageModel(m.focus, m.page, m.column)
            assertEquals(card, restored.move(Way.DOWN))
            assertEquals(kitchenCards[column], restored.inPage(Stop.BUILD.row))
            assertTrue(card in animatedCards)
            val art = File("src/main/assets/dorf")
            assertTrue(art.resolve(card.asset + ".json").length() > 0)
            assertTrue(art.resolve(card.asset + "_preview.png").length() > 0)
        }
    }

    @Test fun clapsOnlyOnFrameCrossingsIncludingAfterLoopWrap() {
        for (frame in listOf(45L, 65L, 80L, 121L + 45)) {
            val hit = (1000 * frame + 23) / 24
            assertFalse(nurseryClap(hit - 90, hit - 1))
            assertTrue(nurseryClap(hit - 1, hit))
            assertFalse(nurseryClap(hit, hit + 35))
        }
        assertTrue(nurseryLoopProgress(5041) > .99f)
        assertTrue(nurseryLoopProgress(5042) < .001f)
        assertFalse(nurseryClap(5000, 5100))
    }

    @Test fun kitchenAndNurseryCrossfadeWhileScrolling() {
        val boundary = NURSERY - VH / 2f
        assertTrue(kitchenGain(boundary) > 0f)
        assertTrue(scienceGain(nurseryProgress(boundary)) > 0f)
        assertEquals(0f, nurseryProgress(NURSERY - VH.toFloat()), .001f)
        assertEquals(1f, nurseryProgress(NURSERY_END.toFloat()), .001f)
        assertEquals(1f, scienceGain(nurseryProgress(NURSERY + NURSERY_WALL/2f + 306f)), .001f)
    }
}
