/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class KitchenTest {
    @Test fun fifthDownPressReachesTranslationsAndTheMenuPreservesTheColumn() {
        val m = VillageModel()
        repeat(5) { m.select(m.move(Way.DOWN)) }
        assertEquals(Stop.TRANSLATIONS, m.focus)
        assertEquals(Stop.TRADITIONS, m.move(Way.LEFT))
        assertEquals(Stop.BUILD, m.move(Way.RIGHT))
        assertEquals((KITCHEN - DIVIDER_HEIGHT).toFloat(), m.camera(), 0f)
        val middle = villageSections.last().centerY(1)
        assertTrue(middle + CARD_HEIGHT * CARD_FOCUS_SCALE / 2 + 12 < KITCHEN + 380)
        for ((col, card) in kitchenCards.withIndex()) {
            m.select(card)
            m.select(Stop.MENU)
            val restored = VillageModel(m.focus, m.page, m.column)
            assertEquals(card, restored.back())
            assertEquals(card, restored.move(Way.DOWN))
            assertEquals(workshopCards[col], restored.inPage(Stop.EXPRESS.row))
        }
    }

    @Test fun footerRemembersEveryColumnAndDoesNotOverlapTheLastRow() {
        val row = villageSections.last()
        assertEquals(kitchenCards, row.cards)
        for ((col, card) in kitchenCards.withIndex()) {
            val m = VillageModel().apply { select(card) }
            m.select(m.move(Way.DOWN))
            assertEquals(Stop.TOP, m.focus)
            assertEquals(card, m.move(Way.UP))
            assertEquals(card, m.back())
            for (way in listOf(Way.LEFT, Way.RIGHT, Way.DOWN)) assertEquals(Stop.TOP, m.move(way))
            assertEquals((KITCHEN_END + FOOTER_HEIGHT).toFloat(), m.camera() + VH, 0f)
            assertTrue(row.centerY(col) + CARD_HEIGHT / 2 + 7 < m.camera())
            // Layer 4 is above the cards. Even the scaled focus ring stays above its first row.
            assertTrue(row.centerY(col) + CARD_HEIGHT * CARD_FOCUS_SCALE / 2 + 12 < KITCHEN + 680)
        }
    }

    @Test fun loopFiresOnceAtFrameTwentyAcrossSkippedFramesAndWraps() {
        assertEquals(0f, kitchenLoopProgress(0), 0f)
        assertEquals(.5f, kitchenLoopProgress(3500), 0f)
        assertEquals(0f, kitchenLoopProgress(7000), 0f)
        assertFalse(kitchenFire(0, 833))
        assertTrue(kitchenFire(833, 834))
        assertFalse(kitchenFire(834, 1200))
        assertFalse(kitchenFire(6950, 7020))
        assertTrue(kitchenFire(7750, 7850))
    }

    @Test fun kitchenAndWorkshopCrossfadeAtTheirSharedDivider() {
        assertEquals(0f, kitchenGain((KITCHEN - VH).toFloat()), .001f)
        val divider = KITCHEN - VH / 2f
        assertTrue(kitchenGain(divider) > 0)
        assertEquals(scienceGain(workshopProgress(divider)), kitchenGain(divider), .001f)
        assertEquals(0f, scienceGain(workshopProgress(KITCHEN.toFloat())), .001f)
        assertEquals(1f, kitchenGain(KITCHEN + 306f), .001f)
        assertEquals(0f, kitchenGain(KITCHEN_END.toFloat()), .001f)
    }

    @Test fun kitchenHasOriginalLabelsMotionAndLocalPreviewImages() {
        val art = File("src/main/assets/dorf")
        val labels = art.resolve("de.json").readText()
        assertEquals(listOf("traditions", "translations", "buildandbolt"), kitchenCards.map { it.asset })
        val titles = listOf("Weihnachtstraditionen aus aller Welt", "Übersetzungen", "In der Weihnachtswerkstatt")
        kitchenCards.forEachIndexed { index, card ->
            assertTrue(card in animatedCards)
            assertTrue(labels.contains("\"" + card.labelKey + "\":\"" + titles[index] + "\""))
            assertTrue(art.resolve(card.asset + ".json").length() > 0)
            assertTrue(art.resolve(card.asset + "_preview.png").length() > 0)
        }
    }
}
