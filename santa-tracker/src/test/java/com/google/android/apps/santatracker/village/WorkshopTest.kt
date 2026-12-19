/* Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class WorkshopTest {
    private fun VillageModel.press(direction: Way) = select(move(direction))

    @Test fun fourDownPressesReachExpressFromTheVillageEntrance() {
        val m = VillageModel()
        for (expected in listOf(Stop.LOG, Stop.ELF, Stop.GUMBALL, Stop.EXPRESS)) {
            m.press(Way.DOWN)
            assertEquals(expected, m.focus)
        }
        assertEquals(Stop.PRESENT, m.move(Way.LEFT))
        assertEquals(Stop.SNOWBALL, m.move(Way.RIGHT))
        assertEquals(Stop.GUMBALL, m.move(Way.UP))
    }

    @Test fun leftAlwaysReturnsFromSnowballToExpressEvenAfterRecreation() {
        val m = VillageModel().apply { select(Stop.PRESENT) }
        m.press(Way.RIGHT)
        assertEquals(Stop.EXPRESS, m.focus)
        m.press(Way.RIGHT)
        assertEquals(Stop.SNOWBALL, m.focus)
        val restored = VillageModel(m.focus, m.page, m.column)
        restored.press(Way.LEFT)
        assertEquals(Stop.EXPRESS, restored.focus)
        restored.press(Way.LEFT)
        assertEquals(Stop.PRESENT, restored.focus)
    }

    @Test fun backAndUpUseTheSelectedColumnEvenAfterEnteringFromAnotherCard() {
        for (lab in scienceCards) {
            val m = VillageModel().apply { select(lab) }
            m.press(Way.DOWN)
            workshopCards.forEachIndexed { column, card ->
                m.select(card)
                assertEquals(scienceCards[column], m.move(Way.UP))
                assertEquals(scienceCards[column], m.back())
                m.select(Stop.MENU)
                assertEquals(card, m.move(Way.DOWN))
                assertEquals(card, m.back())
            }
        }
    }

    @Test fun returnButtonRemembersEveryColumnAndIgnoresHorizontalKeys() {
        for (card in workshopCards) {
            val m = VillageModel().apply { select(card) }
            m.press(Way.DOWN)
            assertEquals(Stop.TOP, m.focus)
            assertEquals(card, m.move(Way.UP))
            assertEquals(card, m.back())
            for (dir in listOf(Way.LEFT, Way.RIGHT, Way.DOWN)) assertEquals(Stop.TOP, m.move(dir))
            assertEquals((WORKSHOP_END + FOOTER_HEIGHT).toFloat(), m.camera() + VH, .001f)
            val row = villageSections.last()
            for (col in workshopCards.indices) {
                assertTrue(row.centerY(col) + CARD_HEIGHT / 2 + 7 < m.camera())
            }
        }
    }

    @Test fun workshopStartsBelowTheLabAndKeepsTheOriginalScrollCurve() {
        for (card in workshopCards) {
            val m = VillageModel().apply { select(card) }
            assertTrue(m.camera() >= SCIENCE_END)
        }
        assertEquals(0f, workshopProgress(WORKSHOP - VH.toFloat()), .0001f)
        assertEquals(1f, workshopProgress(WORKSHOP_END.toFloat()), .0001f)
        assertEquals(.5f, workshopProgress(WORKSHOP + 306f), .0001f)
    }

    @Test fun scrollCuesSurviveSkippedFramesAndIgnoreFastReversals() {
        val cues = WorkshopCues()
        fun frame(n: Int, time: Long) = cues.advance(n / 178f, time)
        assertEquals(0, frame(8, 0))
        assertEquals(WorkshopCues.SNOW, frame(51, 100))
        assertEquals(0, frame(51, 200))
        assertEquals(WorkshopCues.JUMP, frame(100, 300))
        assertEquals(0, frame(5, 400))
        assertEquals(WorkshopCues.SNOW or WorkshopCues.JUMP, frame(88, 1400))
        assertEquals(WorkshopCues.JUMP, frame(70, 2600))
        assertEquals(WorkshopCues.SNOW, frame(24, 2700))
    }

    @Test fun cameraTriggersBothOriginalCuesWithoutPlayingAnythingOnRestore() {
        val m = VillageModel()
        val cues = WorkshopCues()
        m.select(Stop.GUMBALL)
        assertEquals(0, cues.advance(workshopProgress(m.camera()), 0))
        m.press(Way.DOWN)
        assertEquals(WorkshopCues.SNOW, cues.advance(workshopProgress(m.camera()), 720))
        m.press(Way.DOWN)
        assertEquals(WorkshopCues.JUMP, cues.advance(workshopProgress(m.camera()), 1100))
        assertEquals(0, WorkshopCues().advance(workshopProgress(m.camera()), 0))
    }

    @Test fun everyPreviewHasOriginalGermanTextArtworkAndMotion() {
        val village = File("src/main/assets/dorf")
        val labels = village.resolve("de.json").readText()
        assertEquals(listOf("presentbounce","elfexpress","snowball"), workshopCards.map { it.asset })
        assertEquals(listOf(Stop.EXPRESS,Stop.SNOWBALL), previewCards)
        val german = listOf("Geschenkeautomat", "Wichtel-Express", "Schneeballsturm")
        val pack = File("src/main/assets/i18n/de.json").readText()
        for ((index, stop) in workshopCards.withIndex()) {
            assertEquals("scene_" + stop.asset, stop.labelKey)
            assertTrue(pack.contains("\"" + stop.labelKey + "\": \"" + german[index] + "\""))
            assertTrue(stop in animatedCards)
            assertTrue(labels.contains("\"scene_" + stop.asset + "\":\"" + german[index] + "\""))
            assertTrue(village.resolve(stop.asset + "_preview.png").length() > 0)
            assertTrue(village.resolve(stop.asset + ".json").length() > 0)
        }
    }
}
