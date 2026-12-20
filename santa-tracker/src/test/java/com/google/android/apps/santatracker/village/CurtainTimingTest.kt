// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class CurtainTimingTest {
    @Test fun coverAndRevealMeetWithAllLayersAtRest() {
        for (opening in listOf(false, true)) {
            val duration = CurtainTiming.duration(opening)
            assertTrue(duration in 1..250L)
            for (layer in 0..3) {
                val frames = (-1L..duration + 1).map { CurtainTiming.progress(layer, it, opening) }
                assertEquals(0f, frames.first(), 0f)
                assertEquals(1f, frames.last(), 0f)
                assertTrue(frames.zipWithNext().all { (a, b) -> a <= b })
            }
        }
    }

    @Test fun colorsStayInOrderAndLoaderLeavesFirst() {
        val cover = (0..3).map { CurtainTiming.progress(it, 120L, false) }
        val lift = (0..3).map { CurtainTiming.progress(it, 100L, true) }
        assertTrue(cover.zipWithNext().all { (a, b) -> a > b })
        assertTrue(lift.zipWithNext().all { (a, b) -> a < b })
    }
}
