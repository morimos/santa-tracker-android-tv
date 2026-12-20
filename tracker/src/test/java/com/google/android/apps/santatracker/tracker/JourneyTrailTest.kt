// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyTrailTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())

    private data class Leg(val end: Int, val alpha: Int, val active: Boolean)

    private fun legs(ms: Long): List<Leg> = buildList {
        route.at(ms).forEachTrailLeg { end, alpha, active -> add(Leg(end, alpha, active)) }
    }

    @Test fun onlyTheFlownPartAndTwentyFadingLegsAreVisibleEvenAfterASeek() {
        val berlin = route.stops[218]
        val onApproach = legs(berlin.arrival - 1)
        assertEquals(21, onApproach.size)
        assertEquals(Leg(198, 13, false), onApproach.first())
        assertEquals(Leg(217, 255, false), onApproach[19])
        assertEquals(Leg(218, 255, true), onApproach.last())
        val arrived = legs(berlin.arrival)
        assertEquals((199..218).toList(), arrived.map { it.end })
        assertTrue(arrived.none { it.active })
        assertTrue(arrived.zipWithNext().all { (older, newer) -> older.alpha < newer.alpha })
        assertEquals(arrived + Leg(219, 255, true), legs(berlin.departure))
        assertTrue(legs(JourneySchedule.DURATION_MS).isEmpty())
        assertEquals(listOf(Leg(1, 255, true)), legs(450_000))
        assertTrue(legs(-1).isEmpty())
        assertEquals(onApproach, legs(berlin.arrival - 1))
    }

    @Test fun everyArcStopsAtTheMarkerWithoutWrappingOrIncludingFuturePoints() {
        for (i in 1..route.stops.lastIndex) {
            val arc = JourneyArc(route, i)
            val start = route.stops[i - 1].departure
            val end = route.stops[i].arrival
            for (frame in listOf(null, route.at(end - 1), route.at((start + end) / 2), route.at(start))) {
                val expected = frame?.position ?: route.mapPoints[i]
                val maxKm = arc.from.distanceTo(expected)
                var lastX = arc.from.lng
                var lastY = arc.from.lat
                var vertices = 0
                arc.lineTo(frame) { x, y ->
                    assertTrue(abs(x - lastX) < 1.0)
                    assertTrue(arc.from.distanceTo(GeoPoint(-y.toDouble(), x.toDouble())) <= maxKm + .002)
                    lastX = x.toDouble()
                    lastY = -y.toDouble()
                    vertices++
                }
                assertEquals(longitudeNear(expected.lng, arc.from.lng), lastX, .00002)
                assertEquals(expected.lat, lastY, .00002)
                if (i == 1 || i == route.stops.lastIndex) assertEquals(1, vertices)
            }
        }
    }

    @Test fun markerPriorityAndLabelBoundsFollowFocusThenHomeThenRecency() {
        val points = listOf(
            GeoPoint(0.0, -30.0), GeoPoint(0.0, -29.0), GeoPoint(0.0, 0.0),
            GeoPoint(0.0, 0.5), GeoPoint(0.0, 30.0), GeoPoint(0.0, 100.0)
        )
        val pins = JourneyPins(points)
        val view = JourneyProjection(0.0, 0.0, 10f, 800f)
        fun markers(reached: Int, selected: Int? = null): Map<Int, Float> {
            pins.layout(view, 0, reached, selected)
            val visible = mutableMapOf<Int, Float>()
            pins.draw { index, x, y, scale ->
                assertEquals(view.x(points[index].lng), x, 0f)
                assertEquals(view.y(points[index].lat), y, 0f)
                visible[index] = scale
            }
            return visible
        }
        // Home hides 1. Stop 3 replaces 2, the future stop 4 stays hidden.
        assertEquals(mapOf(0 to 1f, 3 to 1f), markers(3))
        assertTrue(pins.overlaps(500f, 455f, 510f, 470f))
        assertFalse(pins.overlaps(1090f, 410f, 1110f, 440f))
        assertEquals(mapOf(0 to 1f, 4 to 1f, 3 to .6f), markers(4))
        // Focus is separately drawn in front of Santa, yet reserved for labels and pins.
        assertEquals(mapOf(0 to 1f, 4 to .6f), markers(5, 2))
        assertTrue(pins.overlaps(800f, 390f, 804f, 400f))
        assertFalse(pins.overlaps(860f, 390f, 870f, 400f))
        assertEquals(mapOf(3 to 1f), markers(3, 1))
        assertEquals(mapOf(0 to 1f), markers(0))
        assertFalse(pins.overlaps(800f, 390f, 804f, 400f))
    }
}
