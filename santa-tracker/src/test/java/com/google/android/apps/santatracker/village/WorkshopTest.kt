/* Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class WorkshopTest {
    private fun VillageModel.press(direction: Way) = select(move(direction))

    @Test fun fourDownPressesReachTheUpperLeftCard() {
        val m = VillageModel()
        repeat(4) { m.press(Way.DOWN) }
        assertEquals(Stop.PRESENT, m.focus)
        assertEquals(Stop.PRESENT, m.move(Way.LEFT))
        assertEquals(Stop.GUMBALL, m.move(Way.UP))
        m.press(Way.DOWN)
        assertEquals(Stop.EXPRESS, m.focus)
        assertEquals(Stop.PRESENT, m.move(Way.UP))
        assertEquals(Stop.GUMBALL, m.back())
        assertEquals(Stop.TOP, m.move(Way.DOWN))
    }

    @Test fun rightAndLeftReturnToEitherLeftCardEvenAfterRecreation() {
        for (left in listOf(Stop.PRESENT, Stop.EXPRESS)) {
            val m = VillageModel()
            m.select(left)
            m.press(Way.RIGHT)
            assertEquals(Stop.SNOWBALL, m.focus)
            val restored = VillageModel(m.focus, m.page, m.column, m.workshopFocus, m.workshopLeft)
            assertEquals(left, restored.move(Way.LEFT))
            assertEquals(Stop.SNOWBALL, restored.move(Way.RIGHT))
            assertEquals(Stop.GUMBALL, restored.move(Way.UP))
            assertEquals(Stop.TOP, restored.move(Way.DOWN))
        }
    }

    @Test fun backReturnsToTheOriginalLabCardAfterExploringTheWholeRoom() {
        for (lab in scienceCards) {
            val m = VillageModel()
            m.select(lab)
            m.press(Way.DOWN)
            for (stop in workshopCards) {
                m.select(stop)
                assertEquals(lab, m.back())
                assertEquals(lab, scienceCards[m.column])
                m.select(Stop.MENU)
                assertEquals(stop, m.move(Way.DOWN))
                assertEquals(stop, m.back())
            }
        }
    }

    @Test fun returnButtonRemembersItsSourceAndCanMoveToEitherSide() {
        for (card in listOf(Stop.EXPRESS, Stop.SNOWBALL)) {
            val m = VillageModel()
            m.select(card)
            m.press(Way.DOWN)
            assertEquals(Stop.TOP, m.focus)
            assertEquals(card, m.move(Way.UP))
            assertEquals(card, m.back())
            assertEquals(Stop.EXPRESS, m.move(Way.LEFT))
            assertEquals(Stop.SNOWBALL, m.move(Way.RIGHT))
            assertEquals(Stop.TOP, m.move(Way.DOWN))
            assertEquals(WORKSHOP_END + 144f, m.camera() + VH, .001f)
        }
    }

    @Test fun focusedCardsFitAndOnlyOneScrollTextureIsNeededAtRest() {
        for ((stop, y) in mapOf(Stop.PRESENT to 245, Stop.EXPRESS to 684, Stop.SNOWBALL to 389)) {
            val m = VillageModel().apply { select(stop) }
            val center = WORKSHOP + y - m.camera()
            assertTrue(stop.label, center >= 201 && center + 213 <= VH)
            assertTrue(stop.label, m.camera() >= SCIENCE_END)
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
        for (stop in workshopCards) {
            assertTrue(stop in animatedCards)
            assertTrue(labels.contains("\"scene_" + stop.asset + "\":\"" + stop.label + "\""))
            assertTrue(village.resolve(stop.asset + "_preview.png").length() > 0)
            assertTrue(village.resolve(stop.asset + ".json").length() > 0)
        }
    }
}
