// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class CinemaElvesRailTest {
    private val rail = CinemaElvesRail()

    @Test fun smallCollectionsUseTheStageWithoutRepeatingPhotos() {
        for (size in 1..4) {
            rail.arrange(size, 0, 0, true)
            val offsets = (rail.first..rail.last).map { Math.floorMod(rail.pictureOffset(it), size) }
            assertEquals(minOf(size, 3), offsets.size)
            assertEquals(offsets.size, offsets.distinct().size)
        }
        rail.arrange(1, 1, 0, true)
        rail.fit(0, 16f / 9f)
        assertEquals(800f, rail.x, 0f)
        assertTrue(rail.width > 950f)
    }

    @Test fun eachSlideStartsExactlyWhereThePreviousOneEndedInBothDirections() {
        for (size in 2..6) {
            for (direction in listOf(-1, 1)) {
                rail.arrange(size, 0, 0, true)
                val oldSlots = rail.first..rail.last
                val positions = oldSlots.map {
                    rail.fit(it, 1.7f)
                    rail.x to rail.width
                }
                rail.arrange(size, direction, 0, true)
                oldSlots.forEachIndexed { index, slot ->
                    val next = slot - direction
                    assertTrue(next in rail.first..rail.last)
                    assertEquals(Math.floorMod(slot, size), Math.floorMod(direction + rail.pictureOffset(next), size))
                    rail.fit(next, 1.7f)
                    assertEquals(positions[index], rail.x to rail.width)
                }
                rail.arrange(size, direction, 900, true)
                assertEquals(oldSlots, rail.first..rail.last)
            }
        }
    }

    @Test fun allPrintsKeepTheirAspectAndClearTheNextFrame() {
        for (size in 1..4) {
            for (elapsed in 0L..900L step 15) {
                rail.arrange(size, 1, elapsed, true)
                var previousRight = -2000f
                for (slot in rail.first..rail.last) {
                    for (aspect in listOf(.64f, 1f, 1.7f, 16f / 9f)) {
                        rail.fit(slot, aspect)
                        assertEquals(aspect, rail.width / rail.height, .001f)
                        assertTrue(rail.x - rail.width * .5f - 14f > previousRight)
                        assertTrue(rail.cordY(rail.x) + 82f + rail.height < 770f)
                    }
                    previousRight = rail.x + rail.width * .5f + 14f
                }
            }
        }
    }

    @Test fun disabledMotionShowsOnlyTheFinalPositions() {
        rail.arrange(5, -1, 0, false)
        assertEquals(-1..1, rail.first..rail.last)
        rail.fit(0, 1f)
        assertEquals(800f, rail.x, 0f)
        assertEquals(121f, rail.cordY(rail.x), 0f)
        assertEquals(42f, rail.cordY(0f), 0f)
        assertEquals(rail.cordY(0f), rail.cordY(1600f), 0f)
    }
}
