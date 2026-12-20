// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyPresentsTest {
    @Test fun allFiveSpritesEmergeOnBothSidesDuringFlightAndVisits() {
        val parcel = JourneyPresents()
        for (visiting in listOf(false, true)) for (zoom in 0..4) {
            val left = mutableSetOf<Int>()
            val right = mutableSetOf<Int>()
            for (ms in 0L until 14_500L step 17L) {
                var visible = 0
                for (slot in 0 until JourneyPresents.SLOTS) {
                    if (!parcel.sample(slot, ms, visiting, zoom)) continue
                    visible++
                    assertTrue(parcel.alpha in 1..255)
                    // Bound every rotation by a square's half-diagonal, including the shadow.
                    val radius = parcel.size * .71f
                    assertTrue(abs(parcel.dx) + radius + 2.4f <= 185f)
                    assertTrue(parcel.dy - radius - 3.2f >= -130f)
                    assertTrue(parcel.dy + radius + 3.2f <= 62f)
                    if (parcel.alpha == 255 && abs(parcel.dx) > 90f) {
                        if (parcel.dx < 0f) left.add(parcel.sprite) else right.add(parcel.sprite)
                    }
                }
                assertTrue(visible in 1..3)
            }
            assertEquals((0..4).toSet(), left)
            assertEquals(left, right)
        }
    }

    @Test fun aParcelCrossesLaunchBoundariesWithoutJumpingAndFadesOut() {
        val parcel = JourneyPresents()
        assertFalse(parcel.sample(0, 0, false, 2))
        assertTrue(parcel.sample(0, 300, false, 2))
        assertTrue(parcel.alpha in 1..254)
        assertTrue(parcel.sample(0, 1449, false, 2))
        val x = parcel.dx
        val y = parcel.dy
        val sprite = parcel.sprite
        assertTrue(parcel.sample(1, 1450, false, 2))
        assertEquals(x, parcel.dx, .1f)
        assertEquals(y, parcel.dy, .1f)
        assertEquals(sprite, parcel.sprite)
        assertEquals(255, parcel.alpha)
        assertTrue(parcel.sample(2, 3300, false, 2))
        assertEquals(sprite, parcel.sprite)
        assertTrue(parcel.alpha in 1..254)
        assertFalse(parcel.sample(2, 3600, false, 2))
    }

    @Test fun zoomScalesTheArcAndSeekingDoesNotAdvanceAnyState() {
        val parcel = JourneyPresents()
        assertTrue(parcel.sample(1, 2000, true, 0))
        val farSize = parcel.size
        val farX = abs(parcel.dx)
        assertTrue(parcel.sample(1, 2000, true, 4))
        assertTrue(parcel.size > farSize && abs(parcel.dx) > farX)
        val nearY = parcel.dy
        assertTrue(parcel.sample(1, 2000, false, 4))
        assertTrue(parcel.dy > nearY)
        assertTrue(parcel.sample(1, 2000L + 14_500L * 1_000_000L, true, 4))
        assertEquals(nearY, parcel.dy, 0f)
        assertTrue(parcel.sample(1, 2000L - 14_500L, true, 4))
        assertEquals(nearY, parcel.dy, 0f)
    }
}
