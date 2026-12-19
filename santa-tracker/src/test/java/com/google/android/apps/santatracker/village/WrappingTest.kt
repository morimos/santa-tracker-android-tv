/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class WrappingTest {
    @Test fun footerRemembersEveryColumnAndDoesNotOverlapTheLastRow() {
        val row = villageSections.last()
        assertEquals(wrappingCards, row.cards)
        for ((col, card) in wrappingCards.withIndex()) {
            val m = VillageModel().apply { select(card) }
            m.select(m.move(Way.DOWN))
            assertEquals(Stop.TOP, m.focus)
            assertEquals(card, m.move(Way.UP))
            assertEquals(card, m.back())
            for (way in listOf(Way.LEFT, Way.RIGHT, Way.DOWN)) assertEquals(Stop.TOP, m.move(way))
            assertEquals((WRAPPING_END + FOOTER_HEIGHT).toFloat(), m.camera() + VH, 0f)
            assertTrue(row.centerY(col) + (CARD_HEIGHT / 2 + 12) * CARD_FOCUS_SCALE < m.camera())
        }
    }

    @Test fun eightPressesReachGivingAndEveryCardRestoresItsColumn() {
        val m = VillageModel()
        repeat(8) { m.select(m.move(Way.DOWN)) }
        assertEquals(Stop.GIVING, m.focus)
        assertEquals(listOf("elfski","seasonofgiving","racer"), wrappingCards.map { it.asset })
        assertEquals(listOf("scene_elfski","scene_seasonofgiving","scene_racer"), wrappingCards.map { it.labelKey })
        val art = File("src/main/assets/dorf")
        for ((column, card) in wrappingCards.withIndex()) {
            m.select(card)
            assertEquals(greenhouseCards[column], m.back())
            assertEquals(greenhouseCards[column], m.move(Way.UP))
            m.select(Stop.MENU)
            val restored = VillageModel(m.focus, m.page, m.column)
            assertEquals(card, restored.move(Way.DOWN))
            assertEquals(card, restored.back())
            assertTrue(card in animatedCards)
            assertTrue(art.resolve(card.asset + ".json").length() > 0)
            assertTrue(art.resolve(card.asset + "_preview.png").length() > 0)
        }
    }

    @Test fun loopFiresNineIndependentCuesEvery124Frames() {
        val cues = WrappingCues()
        val expected = mapOf(
            25 to WrappingCues.FIRST, 35 to WrappingCues.SLIDE, 38 to WrappingCues.FIRST,
            53 to WrappingCues.SECOND, 63 to WrappingCues.SECOND, 68 to WrappingCues.SECOND,
            88 to WrappingCues.SECOND, 95 to WrappingCues.FIRST, 110 to WrappingCues.SLIDE
        )
        var before = 0L
        for (frame in 1..248) {
            val now = (frame * 1000L + 23) / 24
            assertEquals(expected[frame % 124] ?: 0, cues.advance(before, now, .5f, now))
            assertEquals(0, cues.advance(now, now, .5f, now))
            before = now
        }
        assertTrue(wrappingLoopProgress(5166) > .99f)
        assertTrue(wrappingLoopProgress(5167) < .001f)
    }

    @Test fun pressFollowsScrollInBothDirectionsWithOneSecondCooldown() {
        val cues = WrappingCues()
        val p = wrappingProgress(villageSections.last().cameraY.toFloat())
        assertEquals(0, cues.advance(0, 0, 0f, 0))
        assertEquals(WrappingCues.PRESS, cues.advance(0, 0, p, 600))
        assertEquals(0, cues.advance(0, 0, 0f, 710))
        assertEquals(0, cues.advance(0, 0, p, 1600))
        assertEquals(WrappingCues.PRESS, cues.advance(0, 0, 0f, 1700))
        val divider = WRAPPING - VH / 2f
        assertTrue(scienceGain(greenhouseProgress(divider)) > 0f)
        assertTrue(scienceGain(wrappingProgress(divider)) > 0f)
    }
}
