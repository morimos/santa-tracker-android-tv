// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class JourneyLabelsTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val pins = JourneyPins(route.mapPoints)
    private val space = LabelSpace()

    @Test fun labelSpaceProtectsTheClockControlsPanelAndOtherLabels() {
        space.reset(true, 1015f, 440f, 1139f, 440f)
        assertFalse(space.place(300f, 480f, 70f, pins))
        assertFalse(space.place(900f, 86f, 70f, pins))
        assertFalse(space.place(900f, 820f, 70f, pins))
        assertFalse(space.place(1015f, 550f, 70f, pins))
        assertFalse(space.place(1139f, 370f, 70f, pins))
        assertTrue(space.place(612f, 239f, 160f, pins))
        assertFalse(space.place(676f, 270f, 96f, pins))
        space.reset(false, 800f, 440f, 800f, 440f)
        assertTrue(space.place(300f, 480f, 70f, pins))
    }

    @Test fun villageProtectsTheTitleExploreArrowAndCardsWithoutHidingSideLabels() {
        space.reset(false, 800f, 330f, 800f, 330f, compact = true, villagePreview = true)
        assertFalse(space.place(400f, 173f, 76f, pins))
        assertFalse(space.place(307f, 638f, 94f, pins))
        assertFalse(space.place(1410f, 540f, 120f, pins))
        assertTrue(space.place(1450f, 540f, 78f, pins))
        assertTrue(space.place(307f, 340f, 94f, pins))
        space.reset(false, 800f, 330f, 924f, 330f, compact = true, villagePreview = true,
            villageSelection = true)
        assertFalse(space.place(525f, 421f, 90f, pins))
        assertFalse(space.place(1150f, 438f, 72f, pins))
        assertTrue(space.place(1340f, 430f, 92f, pins))
        space.reset(false, 800f, 330f, 800f, 330f, compact = true)
        assertTrue(space.place(307f, 638f, 94f, pins))
    }

    @Test fun villageExplorationProtectsTheCroppedCursorAndCityLabel() {
        space.reset(false, 1300f, 260f, 1300f, 260f, exploring = true, compact = true, villagePreview = true)
        assertFalse(space.place(800f, 305f, 72f, pins))
        assertTrue(space.place(305f, 305f, 72f, pins))
        space.reset(false, 800f, 330f, 924f, 330f, exploring = true, compact = true,
            villagePreview = true, villageSelection = true)
        assertFalse(space.place(590f, 431f, 65f, pins))
    }

    @Test fun journalReservesTheWiderSidebarAndTallerRemoteHints() {
        space.reset(true, 785f, 440f, 911f, 440f, journal = true)
        assertTrue(space.calloutX >= 870f)
        assertFalse(space.place(640f, 300f, 80f, pins))
        assertFalse(space.place(1230f, 740f, 90f, pins))
        assertTrue(space.place(1230f, 700f, 90f, pins))
    }

    @Test fun homeMarkerKeepsItsAnchorAndReservesSpaceForTheForecast() {
        val house = HomeMarker()
        assertFalse(house.place(-10f, 600f, true, 1015f, 440f, 1015f, 440f))
        assertTrue(house.place(1368f, 642f, true, 1015f, 440f, 1015f, 440f))
        assertEquals(1368f, house.anchorX, 0f)
        assertEquals(642f, house.anchorY, 0f)
        assertTrue(house.y < 492f)
        space.reset(true, 1015f, 440f, 1015f, 440f, true, house)
        assertFalse(space.place(1368f, 642f, 70f, pins))
        assertFalse(space.place(house.x, house.y, 70f, pins))
        assertTrue(space.calloutX + 202f < 1196f)
        space.reset(true, 1015f, 440f, 1015f, 440f)
        assertTrue(space.place(1368f, 642f, 70f, pins))
        assertEquals(1015f, space.calloutX, 0f)
    }

    @Test fun houseClearsTheSleighDuringTheVisitAndInspection() {
        val house = HomeMarker()
        for (panel in listOf(false, true)) for (zoom in 0..4) {
            for (p in route.mapPoints) {
                val view = JourneyProjection.follow(p, zoom, panel)
                val x = view.anchorX
                val y = view.y(p.lat)
                for (santa in listOf(x, x - 124f, x + 124f)) {
                    assertTrue(house.place(x, y, panel, x, y, santa, y))
                    assertTrue(kotlin.math.abs(house.x - santa) >= 105f)
                    assertTrue(kotlin.math.abs(house.x - x) >= 105f)
                    assertTrue(house.y in 150f..732f)
                }
            }
        }
    }

    @Test fun labelsNeverCoverVisibleMarkersAtAnyZoom() {
        for (index in listOf(0, 3, 4, 39, 218, 238, 530, 600)) {
            val p = route.mapPoints[index]
            for (zoom in 0..4) for (panel in listOf(false, true)) {
                val view = JourneyProjection.follow(p, zoom, panel)
                pins.layout(view, zoom, 600, index)
                assertTrue(pins.isVisible(index))
                space.reset(panel, view.anchorX, view.y(p.lat), view.anchorX, view.y(p.lat))
                pins.draw { i, x, y, _ ->
                    assertTrue(pins.isVisible(i))
                    assertFalse(space.place(x, y, 65f, pins))
                }
            }
        }
    }

    @Test fun homeIconMeetsTheReturningSleighOnTheLastMeridian() {
        val pole = route.mapPoints.last()
        val view = JourneyProjection.follow(pole, 3, true)
        pins.layout(view, 3, 600, null, returning = true)
        assertTrue(pins.isVisible(0))
        pins.draw { index, x, y, _ ->
            if (index == 0) {
                assertEquals(view.x(pole.lng), x, .01f)
                assertEquals(view.y(pole.lat), y, .01f)
            }
        }
    }
}
