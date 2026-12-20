// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import org.junit.Assert.*
import org.junit.Test

class JourneyTiltTest {
    @Test fun northFacingTiltKeepsSantaFixedAndMakesDistantFeaturesSmaller() {
        val santa = GeoPoint(0.0, 0.0)
        val base = JourneyProjection.follow(santa, 3, true)
        val view = base.orbit(santa, 0f, 35f)
        assertTrue(view.transformed)
        assertSame(view, view.orbit(santa, 0f))
        assertEquals(base.x(santa), view.x(santa), 0f)
        assertEquals(base.y(santa), view.y(santa), 0f)
        assertTrue(view.projectX(100f, -300f) < 100f)
        assertTrue(view.projectX(100f, 300f) > 100f)
        assertTrue(view.projectY(0f, -300f) in -300f..-200f)
        assertTrue(view.projectY(0f, 300f) in 200f..300f)
        assertFalse(base.transformed)
    }

    @Test fun pinAndParcelAnchorsMatchTheCanvasEvenAcrossTheDateLine() {
        val santa = GeoPoint(16.0, 179.0)
        val destination = GeoPoint(19.0, -177.0)
        val base = JourneyProjection.follow(santa, 4, true)
        val dx = 4f * base.scale
        val dy = -3f * base.scale
        val matrix = FloatArray(9)
        for (bearing in -90..90 step 15) for (tilt in listOf(0f, 15f, 35f)) {
            val view = base.orbit(santa, bearing.toFloat(), tilt)
            view.groundMatrix(matrix)
            fun row(i: Int) = matrix[i] * dx + matrix[i + 1] * dy + matrix[i + 2]
            val x = row(0) / row(6)
            val y = row(3) / row(6)
            assertEquals(x, view.projectX(dx, dy), .001f)
            assertEquals(y, view.projectY(dx, dy), .001f)
            assertEquals(base.x(santa) + x, view.x(destination), .001f)
            assertEquals(base.y(santa) + y, view.y(destination), .001f)
        }
    }

    @Test fun inverseCornersStayInTheAtlasAtPolarAndDashboardOffsets() {
        val matrix = FloatArray(9)
        for (zoom in 0..4) for (panel in listOf(false, true)) {
            val scale = JourneyProjection.scaleFor(zoom.toDouble(), panel)
            val base = JourneyProjection(179.0, 0.0, scale, if (panel) 1015f else 800f)
            for (dx in listOf(-230.0, 230.0)) for (dy in listOf(-195.0, 188.0)) {
                val santa = GeoPoint(-dy / scale, longitudeNear(base.lng + dx / scale, 0.0))
                for (bearing in 0 until 360 step 15) {
                    val view = base.orbit(santa, bearing.toFloat(), 35f)
                    view.groundMatrix(matrix)
                    for (x in listOf(0f, 1600f)) for (y in listOf(0f, 900f)) {
                        // Solve the two equations for the source pixel of this TV corner.
                        val u = x - view.pivotX
                        val v = y - view.pivotY
                        val a = matrix[0] - u * matrix[6]
                        val b = matrix[1] - u * matrix[7]
                        val c = matrix[3] - v * matrix[6]
                        val d = matrix[4] - v * matrix[7]
                        val det = a * d - b * c
                        assertTrue(det > 0f)
                        val px = view.pivotX + (d * u - b * v) / det
                        val py = view.pivotY + (a * v - c * u) / det
                        assertTrue(px in view.left..view.right && py in view.top..view.bottom)
                        assertTrue(view.worldAt(px) in view.worldAt(view.left)..view.worldAt(view.right))
                    }
                }
            }
        }
    }

    @Test fun pinsBehindTheCameraRemainFiniteAndOffscreen() {
        val santa = GeoPoint(85.0, 0.0)
        val otherPole = GeoPoint(-90.0, 0.0)
        val view = JourneyProjection.follow(santa, 4, false).orbit(santa, 0f, 35f)
        assertTrue(view.x(otherPole).isFinite())
        assertTrue(view.y(otherPole).isFinite() && view.y(otherPole) > 900f)
        val pins = JourneyPins(listOf(otherPole))
        pins.layout(view, 4, 0, null)
        assertFalse(pins.isVisible(0))
    }
}
