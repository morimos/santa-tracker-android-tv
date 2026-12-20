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
