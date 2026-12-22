// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import java.util.concurrent.Executor
import org.junit.Assert.*
import org.junit.Test

class AtlasDetailTest {
    private val camera = JourneyProjection(0.0, 0.0, 20f, 800f)
    private val queue = ArrayDeque<Runnable>()
    private var renders = 0
    private val detail = AtlasDetail(Executor { queue.addLast(it) }) { _, _ -> ++renders }
    private fun pan(pixels: Int) = camera.copy(lng = pixels / camera.scale.toDouble())

    @Test fun queuedJobUsesLastProjectionAndCancelsAtWorldZoom() {
        detail.frame(camera)
        detail.frame(pan(600))
        detail.frame(JourneyProjection.WORLD)
        assertFalse(detail.loading)
        queue.removeFirst().run()
        assertEquals(0, renders)
        repeat(30) { detail.frame(pan(it * 30)) }
        assertEquals(1, queue.size)
        queue.removeFirst().run()
        val latest = detail.frame(pan(870))!!
        assertEquals(43.5, latest.area.lng, .00001)
        assertEquals(1, renders)
        assertFalse(detail.loading)
        assertNull(detail.frame(JourneyProjection.WORLD))
        assertNull(detail.frame(pan(870)))
    }

    @Test fun slowPanReusesPageAndFastPanStillPrefetches() {
        detail.frame(camera)
        queue.removeFirst().run()
        val first = detail.frame(camera)
        for (x in 5..150 step 5) assertSame(first, detail.frame(pan(x)))
        assertTrue(queue.isEmpty())
        assertSame(first, detail.frame(pan(172)))
        assertTrue(detail.loading)
        queue.removeFirst().run()
        // The user reversed direction before the replacement reached the display.
        assertSame(first, detail.frame(pan(-50)))
        assertFalse(detail.loading)
    }

    @Test fun zoomStaysCoveredAndRestoresSharpnessAtRest() {
        detail.frame(camera)
        queue.removeFirst().run()
        val first = detail.frame(camera)
        for (scale in 21..25) assertSame(first, detail.frame(camera.copy(scale = scale.toFloat())))
        assertTrue(queue.isEmpty())
        val resting = camera.copy(scale = 25f)
        assertSame(first, detail.frame(resting))
        assertTrue(detail.loading)
        queue.removeFirst().run()
        assertEquals(25f, detail.frame(resting)!!.area.scale, 0f)
        assertFalse(detail.loading)
        assertTrue(queue.isEmpty())
    }

    @Test fun releasingMidRenderCannotPublishTheOldImage() {
        lateinit var atlas: AtlasDetail<Int>
        atlas = AtlasDetail(Executor { queue.addLast(it) }) { _, useful ->
            assertTrue(useful())
            atlas.release()
            assertFalse(useful())
            1
        }
        atlas.frame(camera)
        queue.removeFirst().run()
        assertFalse(atlas.loading)
        assertNull(atlas.frame(camera))
        assertEquals(1, queue.size)
    }

    @Test fun coverageWrapsAtDateLineAndIncludesTiltedOrbitCorners() {
        val west = camera.copy(lng = -179.9)
        assertTrue(AtlasArea(west).usable(camera.copy(lng = 179.9)))
        val orbit = west.copy(bearing = 15f, tilt = 35f, pivotX = 973f, pivotY = 451f)
        val area = AtlasArea(orbit)
        assertEquals(1584, area.width)
        assertEquals(area.width, area.height)
        assertEquals(160f, area.margin(orbit.copy(bearing = 189f)), .01f)
    }

    @Test fun everyArrivalSettlesWithoutRepeatedRendersInBothMaps() {
        val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())
        val full = JourneyCamera(route)
        val village = JourneyCamera(route)
        for (i in 1 until route.stops.lastIndex) {
            val time = route.stops[i].arrival
            val stop = route.at(time)
            val views = listOf(
                full.frame(stop, null, 2, true, true, time, dynamic = true),
                village.villageFrame(stop, null, 2, true, time)
            )
            for (view in views) {
                val where = "stop $i at $view"
                detail.release()
                detail.frame(view)
                if (AtlasArea.scaleFor(view) <= AtlasArea.OVERVIEW_SCALE) {
                    assertTrue(where, queue.isEmpty())
                    continue
                }
                assertEquals(where, 1, queue.size)
                queue.removeFirst().run()
                val page = requireNotNull(detail.frame(view)) { where }
                assertTrue(where, page.area.usable(view))
                repeat(5) { assertSame(where, page, detail.frame(view)) }
                assertFalse(where, detail.loading)
                assertTrue(where, queue.isEmpty())
            }
        }
        assertTrue(renders > 0)
    }
}
