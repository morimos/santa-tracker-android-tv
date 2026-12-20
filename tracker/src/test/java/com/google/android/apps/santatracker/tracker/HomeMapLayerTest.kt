// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class HomeMapLayerTest {
    @Test fun anOpenActionMenuNeverCoversTheSelectedHouseOrDirectionArrow() {
        assertFalse(HomeMapTarget(1200f, 400f).clipped)
        val target = HomeMapTarget(1200f, 400f, actionsOpen = true)
        assertTrue(target.clipped)
        assertEquals(1040f, target.x, .001f)
        assertEquals(416f, target.y, .001f)
    }

    @Test fun aCoincidentHouseLeavesTheReticleAndItsTrueAnchorVisible() {
        val target = HomeMapTarget(800f, 440f)
        assertFalse(target.clipped)
        assertEquals(800f, target.x, 0f)
        assertEquals(440f, target.y, 0f)
        assertTrue(target.houseY + 26f < target.y - 43f)
    }

    @Test fun crossingTheDateLineKeepsTheCandidateOnTheNearSide() {
        for (sign in listOf(-1, 1)) {
            val view = JourneyProjection.explore(GeoPoint(0.0, sign * 179.0), 4)
            val target = HomeMapTarget(view.x(-179.0 * sign), view.y(0.0))
            assertFalse(target.clipped)
            assertEquals(800f + sign * 2f * view.scale, target.x, .001f)
            assertEquals(440f, target.houseY, .001f)
        }
    }

    @Test fun edgeArrowsKeepTheirDirectionAndClearThePickerAtBothPoles() {
        val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
        val forecast = JourneyForecast(route)
        for (latitude in listOf(-90.0, 0.0, 90.0)) for (longitude in -180..180 step 10) {
            val point = GeoPoint(latitude, longitude.toDouble())
            val city = route.mapPoints[forecast.nearestCity(point)]
            for (zoom in 0..4) {
                val view = JourneyProjection.explore(point, zoom)
                val target = HomeMapTarget(view.x(city), view.y(city))
                assertTrue(target.x in 559.99f..1500.01f)
                assertTrue(target.y in 159.99f..720.01f)
                if (zoom == 4 && latitude != 0.0) assertTrue(target.clipped)
                if (target.clipped) {
                    val dx = target.x - 800f
                    val dy = target.y - 440f
                    assertTrue(target.dx * dx + target.dy * dy > 0f)
                    assertEquals(target.dx * dy, target.dy * dx, 1f)
                }
            }
        }
    }
}
