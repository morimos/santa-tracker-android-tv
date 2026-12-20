/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class GreenhouseTest {
    @Test fun eightPressesReachSearchAndTheMenuRetainsEveryColumn() {
        val m = VillageModel()
        repeat(8) { m.select(m.move(Way.DOWN)) }
        assertEquals(Stop.SEARCH, m.focus)
        assertEquals(listOf("jetpack", "santasearch", "penguindash"), greenhouseCards.map { it.asset })
        assertEquals(listOf("scene_jetpack", "scene_santasearch", "scene_dash"), greenhouseCards.map { it.labelKey })
        val art = File("src/main/assets/dorf")
        for ((column, card) in greenhouseCards.withIndex()) {
            m.select(card)
            assertEquals(wrappingCards[column], m.move(Way.DOWN))
            assertEquals(nurseryCards[column], m.back())
            assertEquals(nurseryCards[column], m.move(Way.UP))
            m.select(Stop.MENU)
            val restored = VillageModel(m.focus, m.page, m.column)
            assertEquals(card, restored.move(Way.DOWN))
            assertEquals(card, restored.back())
            assertTrue(card in animatedCards)
            assertTrue(art.resolve(card.asset + ".json").length() > 0)
            assertTrue(art.resolve(card.asset + "_preview.png").length() > 0)
        }
    }

    @Test fun swingFiresOnScrollCrossingsAndDebouncesRapidDirectionChanges() {
        val cue = GreenhouseSwing()
        val before = greenhouseProgress((GREENHOUSE - VH).toFloat())
        val after = greenhouseProgress(villageSections[Stop.JETPACK.row - 1].cameraY.toFloat())
        assertFalse(cue.advance(before, 0))
        assertTrue(cue.advance(after, 500))
        assertFalse(cue.advance(after, 510))
        assertFalse(cue.advance(before, 720))
        assertFalse(cue.advance(after, 1500))
        assertTrue(cue.advance(before, 1501))
        assertFalse(GreenhouseSwing().advance(after, 1600))
    }

    @Test fun theLoopRunsForFiveSecondsAndAmbienceFadesAtTheDivider() {
        assertEquals(0f, greenhouseLoopProgress(0), 0f)
        assertEquals(.5f, greenhouseLoopProgress(2500), 0f)
        assertEquals(0f, greenhouseLoopProgress(5000), 0f)
        val divider = GREENHOUSE - VH / 2f
        assertTrue(scienceGain(nurseryProgress(divider)) > 0f)
        assertTrue(scienceGain(greenhouseProgress(divider)) > 0f)
        assertEquals(0f, greenhouseProgress(GREENHOUSE - VH.toFloat()), .001f)
        assertEquals(1f, greenhouseProgress(GREENHOUSE_END.toFloat()), .001f)
    }
}
