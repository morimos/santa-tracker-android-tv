// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Reuse the same camera and parcel slots through all 25 hours, including both poles. */
class JourneyPlaybackTest {
    @Test fun dynamicPlaybackKeepsTheSleighInViewAndDeliversEveryStop() {
        val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
        val camera = JourneyCamera(route)
        val parcels = JourneyPresents(route)
        val landings = mutableSetOf<Int>()
        var gifts = 0L
        var distance = 0.0
        // One sample per route second checks state and projection, not real-time frame pacing.
        for (ms in 0L..JourneySchedule.DURATION_MS step 1000L) {
            val frame = route.at(ms)
            val view = camera.frame(frame, null, 2, true, true, ms, dynamic = true)
            val x = view.x(frame.position)
            val y = view.y(frame.position)
            if (x !in 0f..1600f || y !in 0f..900f) fail("Sleigh at $ms ms ($x, $y)")
            if (frame.visiting && view.tilt > 0f) landings.add(frame.stopIndex)
            var visible = 0
            for (slot in 0 until JourneyPresents.SLOTS) {
                if (!parcels.sample(slot, ms, view, camera.level)) continue
                assertTrue(parcels.x.isFinite() && parcels.y.isFinite())
                visible++
            }
            if (frame.finished || ms == 0L) assertEquals(0, visible) else assertTrue(visible in 1..3)
            assertTrue(frame.gifts >= gifts)
            assertTrue(frame.distanceKm >= distance)
            gifts = frame.gifts
            distance = frame.distanceKm
        }
        assertEquals((1..600).toSet(), landings)
        assertEquals(8_000_000_000L, gifts)
        assertTrue(camera.overview)
    }
}
