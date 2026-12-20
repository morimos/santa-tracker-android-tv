// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyPresentsTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
    private val parcel = JourneyPresents(route)

    @Test fun allFiveSpritesEmergeOnBothSidesDuringFlightAndVisits() {
        for (start in listOf(145_000L, route.stops[1].arrival + 5000)) for (zoom in 0..4) {
            val left = mutableSetOf<Int>()
            val right = mutableSetOf<Int>()
            for (ms in start until start + 14_500L step 17L) {
                val view = JourneyProjection.follow(route.at(ms).position, zoom, false)
                var visible = 0
                for (slot in 0 until JourneyPresents.SLOTS) {
                    if (!parcel.sample(slot, ms, view, zoom)) continue
                    visible++
                    assertTrue(parcel.alpha in 1..255)
                    // Bound the sprite relative to the release point, even as the sleigh moves.
                    val origin = route.at((ms / 1450 - slot) * 1450).position
                    val dx = parcel.x - view.x(origin)
                    val dy = parcel.y - view.y(origin)
                    val radius = parcel.size * .71f
                    assertTrue(abs(dx) + radius + 2.4f <= 185f)
                    assertTrue(dy - radius - 3.2f >= -130f)
                    assertTrue(dy + radius + 3.2f <= 62f)
                    if (parcel.alpha == 255 && abs(dx) > 90f) {
                        if (dx < 0f) left.add(parcel.sprite) else right.add(parcel.sprite)
                    }
                }
                assertTrue(visible in 1..3)
            }
            assertEquals((0..4).toSet(), left)
            assertEquals(left, right)
        }
    }

    @Test fun noPhantomLaunchesBeforeDepartureOrAfterLanding() {
        val view = JourneyProjection.WORLD
        for (slot in 0 until JourneyPresents.SLOTS) {
            assertFalse(parcel.sample(slot, -1, view, 0))
            assertFalse(parcel.sample(slot, 0, view, 0))
            assertFalse(parcel.sample(slot, JourneySchedule.DURATION_MS, view, 0))
        }
        assertTrue(parcel.sample(0, 300, view, 0))
        assertFalse(parcel.sample(1, 300, view, 0))
        assertFalse(parcel.sample(2, 2000, view, 0))
    }

    @Test fun aParcelCrossesLaunchBoundariesWithoutJumpingAndFadesOut() {
        val view = JourneyProjection.follow(route.at(0).position, 2, false)
        assertTrue(parcel.sample(0, 300, view, 2))
        assertTrue(parcel.alpha in 1..254)
        for (slot in 1 until JourneyPresents.SLOTS) {
            val boundary = slot * 1450L
            assertTrue(parcel.sample(slot - 1, boundary - 1, view, 2))
            val x = parcel.x
            val y = parcel.y
            val sprite = parcel.sprite
            parcel.sample(0, boundary, view, 2)
            assertTrue(parcel.sample(slot, boundary, view, 2))
            assertEquals(x, parcel.x, .1f)
            assertEquals(y, parcel.y, .1f)
            assertEquals(sprite, parcel.sprite)
        }
        assertTrue(parcel.sample(2, 3300, view, 2))
        assertTrue(parcel.alpha in 1..254)
        assertFalse(parcel.sample(2, 3600, view, 2))
    }

    @Test fun landingStaysOnTheSameGroundAsTheSleighMovesAndTheCameraTurnsAndZooms() {
        val start = 145_000L
        val view = JourneyProjection.follow(route.at(start).position, 2, false)
        assertTrue(parcel.sample(0, start + 500, view, 2))
        assertTrue(parcel.sample(1, start + 2600, view, 2))
        val groundX = parcel.x
        val groundY = parcel.y
        val size = parcel.size
        val at = start + 3200
        assertTrue(parcel.sample(2, at, view, 2))
        assertEquals(groundX, parcel.x, 0f)
        assertEquals(groundY, parcel.y, 0f)
        assertTrue(parcel.alpha in 1..254)
        val target = GeoPoint(view.lat - (groundY - 440f) / view.scale,
            view.lng + (groundX - view.anchorX) / view.scale)
        val live = route.at(at).position
        val camera = JourneyProjection.follow(live, 3, true).orbit(live, 52f, 35f)
        assertTrue(parcel.sample(2, at, camera, 3))
        assertEquals(camera.x(target), parcel.x, .001f)
        assertEquals(camera.y(target), parcel.y, .001f)
        assertEquals(size, parcel.size, 0f)
    }

    @Test fun parcelsCrossTheDateLineInBothDirectionsWithoutTakingTheLongWay() {
        // West from Tonga and east from Fiji. Each target lies on the other side of 180°.
        for ((city, direction) in listOf("Nuku‘alofa" to -1, "Suva" to 1)) {
            val stop = route.stops.first { it.city == city }
            val first = stop.arrival / 1450 + 1
            val launch = if ((first % 2 == 0L) == (direction < 0)) first else first + 1
            // At this intermediate zoom both arcs start and end on opposite sides.
            val scale = 28f
            var last = 0f
            for (age in 100..2700 step 100) {
                val view = JourneyProjection(if (age < 1400) 180.0 else -180.0, stop.location.lat, scale, 800f)
                assertTrue(parcel.sample(age / 1450, launch * 1450 + age, view, 3))
                val across = direction * (parcel.x - 800f)
                if (age == 100) assertTrue(across < 0f) else assertTrue(across - last in 0f..9f)
                last = across
            }
            assertTrue(last > 0f)
        }
    }

    @Test fun aLateSampleUsesTheOriginalReleaseEvenAcrossArrivalDepartureAndSeeks() {
        val view = JourneyProjection.follow(route.stops[1].location, 3, true)
        for (edge in listOf(route.stops[1].arrival, route.stops[1].departure)) {
            val at = edge + 500
            val before = route.at(at)
            assertTrue(parcel.sample(0, edge - 1, view, 3))
            val slot = (at / 1450 - (edge - 1) / 1450).toInt()
            assertTrue(parcel.sample(slot, at, view, 3))
            val x = parcel.x
            val y = parcel.y
            val sprite = parcel.sprite
            // Evict all three slots. Recreate this parcel without observing takeoff.
            for (i in 0..2) parcel.sample(i, at + 145_000L, view, 3)
            assertTrue(parcel.sample(slot, at, view, 3))
            assertEquals(x, parcel.x, 0f)
            assertEquals(y, parcel.y, 0f)
            assertEquals(sprite, parcel.sprite)
            assertEquals(before, route.at(at))
        }
    }
}
