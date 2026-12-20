// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageSkyTest {
    private fun snapshot(sky: VillageSky) =
        sky.flakes.flatMap { listOf(it.x, it.y) } + sky.clouds.map { it.x } + sky.wind

    @Test fun skyRetainsFortyFlakesAndSixCloudsAsTheWindChanges() {
        val sky = VillageSky(Random(54))
        val start = snapshot(sky)
        var left = false
        var right = false
        repeat(2_401) { i ->
            val lastWind = sky.wind
            sky.advance(i * 50L, true)
            assertTrue(sky.wind in -0.25f..0.25f)
            assertTrue(kotlin.math.abs(sky.wind - lastWind) <= .0075f)
            if (sky.wind < 0f) left = true
            if (sky.wind > 0f) right = true
            assertEquals(40, sky.flakes.size)
            assertEquals(6, sky.clouds.size)
            for (f in sky.flakes) {
                assertTrue(f.x in -160f..1760f && f.y in 0f..1050f)
                assertTrue(f.radius in 2f..4f && f.alpha in 153..255)
            }
            for (c in sky.clouds) {
                // Clouds can drift briefly beyond the edge as the wind reverses.
                assertTrue(c.x in -400f..2000f && c.y in 0f..420f)
                assertTrue(c.width in 50f..150f && c.image in 0..2 && c.alpha in 51..229)
            }
        }
        assertTrue(left && right)
        assertTrue(snapshot(sky) != start)
    }

    @Test fun fallingSnowAndCloudsFollowTheSameWind() {
        val sky = VillageSky(Random(54))
        val snow = sky.flakes.first { it.x in 200f..1400f && it.y < 900f }
        val cloud = sky.clouds.first { it.x in 200f..1400f }
        val x = snow.x
        val y = snow.y
        val cloudX = cloud.x
        val cloudY = cloud.y
        sky.advance(0L, true)
        sky.advance(100L, true)
        assertTrue(snow.y > y)
        assertEquals(cloudY, cloud.y, 0f)
        assertTrue((snow.x - x) * sky.wind > 0f)
        assertTrue((cloud.x - cloudX) * sky.wind > 0f)
    }

    @Test fun slowAndFastDrawingGiveTheSameMotion() {
        val a = VillageSky(Random(13))
        val b = VillageSky(Random(13))
        for (t in 0L..30_000L step 10) a.advance(t, true)
        for (t in 0L..30_000L step 50) b.advance(t, true)
        assertEquals(snapshot(a), snapshot(b))
    }

    @Test fun disabledMotionAndTimeAwayDoNotAdvanceTheSky() {
        val sky = VillageSky(Random(13))
        sky.advance(0L, true)
        sky.advance(50L, true)
        val before = snapshot(sky)
        for (t in 100L..2_000L step 50) sky.advance(t, false)
        assertEquals(before, snapshot(sky))
        sky.advance(9_000L, true)
        assertEquals(before, snapshot(sky))
        sky.advance(9_050L, true)
        assertTrue(snapshot(sky) != before)
    }

    @Test fun elfMovesForFiveSecondsAndRestsForTen() {
        fun phase(t: Long) = villageElfPhase(t, true)
        assertEquals(0f, phase(0), 0f)
        assertEquals(100f, phase(3_000), 0f)
        assertEquals(phase(1_750), phase(4_250), 0f)
        assertTrue(phase(4_999) >= 0f)
        assertTrue(phase(5_000) < 0f && phase(14_999) < 0f)
        assertEquals(0f, phase(15_000), 0f)
        assertTrue(villageElfPhase(700L, false) < 0f)
    }

    @Test fun clipEdgesStayInsideTheElfEvenWhenTheyCross() {
        val bands = villageElfBands()
        for (band in bands) for (i in 0..1000) {
            band.sample(i / 10f)
            assertTrue(band.top in 0f..band.bottom && band.bottom <= 1f)
        }
        bands[0].sample(60f)
        assertEquals(.2f, bands[0].top, .00001f)
        assertEquals(.5f, bands[0].bottom, .00001f)
    }
}
