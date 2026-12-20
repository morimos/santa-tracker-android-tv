// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.HomeMapSelection
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class HomeMapControlsTest {
    private val route = SantaRoute.read(File("../tracker/src/main/assets/tracker/route.tsv").inputStream())
    private val berlin = route.stops.indexOfFirst { it.city == "Berlin" }
    private val map = HomeMapControls(HomeMapSelection(route, berlin))

    @Test fun onlyASeparateConfirmationCanReturnTheNearestCity() {
        repeat(11) { map.move(Way.LEFT, 0) }
        assertNull(map.ok(0))
        repeat(12) { assertNull(map.ok(it + 1)) }
        val city = requireNotNull(map.ok(0))
        assertEquals("Potsdam", route.stops[city].city)
        assertEquals(130_000L, route.stops[city].arrival - route.stops[berlin].arrival)
    }

    @Test fun eachZoomLeavesTheCursorAndCityAlone() {
        map.move(Way.UP, 0)
        val start = map.selection.center
        for (i in 0..4) {
            assertNull(map.ok(0))
            repeat(i + 1) { map.move(Way.DOWN, 0) }
            assertNull(map.ok(0))
            assertNull(map.row)
            assertEquals(i, map.selection.zoom)
            assertEquals(start, map.selection.center)
            assertEquals(berlin, map.selection.nearest)
        }
    }

    @Test fun backClosesOptionsBeforeLeavingTheMap() {
        val start = map.selection.center
        map.ok(0)
        map.move(Way.LEFT, 0)
        repeat(12) { map.move(Way.DOWN, 0) }
        assertEquals(5, map.row)
        repeat(14) { map.move(Way.UP, 0) }
        assertEquals(0, map.row)
        assertEquals(start, map.selection.center)
        assertTrue(map.closeActions())
        assertFalse(map.closeActions())
        map.move(Way.RIGHT, 0)
        assertNotEquals(start, map.selection.center)
    }
}
