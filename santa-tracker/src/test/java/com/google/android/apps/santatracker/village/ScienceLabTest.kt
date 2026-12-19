/* Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class ScienceLabTest {
    @Test fun threeDownPressesReachGumballBetweenCodeLabAndRailroad() {
        val model = VillageModel()
        repeat(3) { model.select(model.move(Way.DOWN)) }
        assertEquals(Stop.GUMBALL,model.focus)
        assertEquals(listOf(Stop.CODE,Stop.GUMBALL,Stop.RAILROAD),scienceCards)
        assertEquals(Stop.CODE,model.move(Way.LEFT))
        assertEquals(Stop.RAILROAD,model.move(Way.RIGHT))
        model.select(Stop.CODE)
        assertEquals(Stop.CODE,model.move(Way.LEFT))
        model.select(Stop.RAILROAD)
        assertEquals(Stop.RAILROAD,model.move(Way.RIGHT))
    }

    @Test fun columnsSurviveTheReturnButtonAndBack() {
        val routes = listOf(Stop.SELFIE to Stop.CODE, Stop.ELF to Stop.GUMBALL, Stop.BOOK to Stop.RAILROAD)
        for ((station,lab) in routes) {
            val model = VillageModel()
            model.select(station)
            model.select(model.move(Way.DOWN))
            assertEquals(lab,model.focus)
            assertEquals(station,model.move(Way.UP))
            assertEquals(station,model.back())
            model.select(model.move(Way.DOWN))
            assertEquals(Stop.TOP,model.focus)
            assertEquals(Stop.TOP,model.move(Way.DOWN))
            assertEquals(lab,model.move(Way.UP))
            assertEquals(lab,model.back())
            model.select(Stop.PLAY)
            assertEquals(films[stationCards.indexOf(station)],model.move(Way.DOWN))
        }
    }

    @Test fun selectedCardsFitBelowTheFixedControlsIncludingFocusRings() {
        val centers = mapOf(Stop.CODE to 216,Stop.GUMBALL to 1080,Stop.RAILROAD to 446)
        for ((stop,y) in centers) {
            val model = VillageModel().apply { select(stop) }
            val center = SCIENCE + y - model.camera()
            assertTrue(stop.label,center-202 >= 85 && center+202 <= VH)
        }
    }

    @Test fun labScrollAndAmbienceFollowTheViewportInBothDirections() {
        val start = (SCIENCE - VH).toFloat()
        val end = SCIENCE_END.toFloat()
        val mid = (start+end)/2
        assertEquals(0f,scienceGain(scienceProgress(start)),.0001f)
        assertEquals(1f,scienceGain(scienceProgress(mid)),.0001f)
        assertEquals(0f,scienceGain(scienceProgress(end)),.0001f)
        assertEquals(scienceGain(scienceProgress(mid-200)),scienceGain(scienceProgress(mid+200)),.0001f)
        assertTrue(scienceProgress(mid-200) < scienceProgress(mid+200))
    }

    @Test fun dripFiresOnceOnFrame28EvenWhenTheFrameIsSkipped() {
        assertFalse(scienceDrip(0,1866))
        assertTrue(scienceDrip(1866,1867))
        assertFalse(scienceDrip(1867,1900))
        assertEquals(28f/35,scienceLoopProgress(1867),.001f)
        assertEquals(0f,scienceLoopProgress(2334),.001f)
        assertFalse(scienceDrip(2300,2400))
        assertTrue(scienceDrip(4150,4240))
        assertFalse(scienceDrip(4240,4240))
    }
}
