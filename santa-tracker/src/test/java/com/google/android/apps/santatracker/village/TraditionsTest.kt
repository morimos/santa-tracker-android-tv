/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.DataInputStream
import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class TraditionsTest {
    private val art = File("src/main/assets/traditions")
    private val places = Tradition.read(art.resolve("countries.txt").inputStream())
    private val order = "us mx gt ca ar br fi is uk gh fr de gr kg kr ru lt ph au nz".split(" ")

    @Test fun kitchenOpensAllIllustratedTraditionsInWebReadingOrder() {
        assertEquals(setOf(Stop.TRANSLATIONS, Stop.BUILD), kitchenPreviews)
        assertEquals(order, places.map { it.id })
        assertEquals(listOf(0,1,2,3,4,5,7,6,7,8,9,0,1,2,8,3,9,4,5,6), places.map { it.pin })
        for (place in places) assertTrue(art.resolve(place.id + ".png").length() > 0)
    }

    @Test fun everyCountryCanBeReachedFromEveryOtherWithArrowsAlone() {
        val keys = listOf(TraditionKey.LEFT, TraditionKey.RIGHT, TraditionKey.UP, TraditionKey.DOWN)
        for (start in order) {
            val seen = mutableSetOf(start)
            val queue = ArrayDeque(listOf(start))
            while (queue.isNotEmpty()) {
                val id = queue.removeFirst()
                for (key in keys) {
                    val m = TraditionsModel(places, id)
                    assertTrue(m.handle(key, 0, 3))
                    assertFalse(m.detail)
                    if (seen.add(m.current.id)) queue.addLast(m.current.id)
                }
            }
            assertEquals("From " + start, order.toSet(), seen)
        }
    }

    @Test fun bothDirectionsWrapAndBackRetainsTheLastCountry() {
        val m = TraditionsModel(places)
        assertTrue(m.handle(TraditionKey.OK, 0, 3))
        for (i in order.indices) {
            assertEquals(order[i], m.current.id)
            assertTrue(m.handle(TraditionKey.RIGHT, 0, 3))
        }
        assertEquals("us", m.current.id)
        assertTrue(m.handle(TraditionKey.LEFT, 0, 3))
        assertTrue(m.detail)
        assertEquals("nz", m.current.id)
        assertTrue(m.handle(TraditionKey.BACK, 0, 3))
        assertFalse(m.detail)
        assertEquals("nz", m.current.id)
        assertFalse(m.handle(TraditionKey.BACK, 0, 3))
    }

    @Test fun restoreAndClampLinePositionThenResetOnCountryOrViewChange() {
        val m = TraditionsModel(places, "de", true, 28)
        m.clampScroll(5)
        assertEquals(5, m.scroll)
        m.handle(TraditionKey.UP, 5, 3)
        assertEquals(2, m.scroll)
        m.handle(TraditionKey.UP, 5, 3)
        assertEquals(0, m.scroll)
        repeat(3) { m.handle(TraditionKey.DOWN, 5, 3) }
        assertEquals(5, m.scroll)
        assertEquals("de", m.current.id)
        m.handle(TraditionKey.LEFT, 5, 3)
        assertEquals(0, m.scroll)
        assertEquals("fr", m.current.id)
        m.handle(TraditionKey.DOWN, 5, 3)
        m.handle(TraditionKey.OK, 5, 3)
        assertFalse(m.detail)
        assertEquals(0, m.scroll)
        assertEquals("fr", m.current.id)
    }

    @Test fun wholeWorldAndDetailMarkersClearTheCardIllustrationAndFooter() {
        val world = MapCamera.world(places)
        for (p in places) {
            assertTrue(world.x(p.x) in 115f..1485f)
            assertTrue(world.y(p.y) in 157f..744f)
            val view = MapCamera.detail(p)
            assertTrue(view.x(p.x) in 754f..1106f)
            assertTrue(view.y(p.y) in 159f..650f)
            assertTrue(view.scale >= world.scale)
            if (p.id == "kr") assertEquals(256f * 64 / 360, view.scale, .01f)
        }
    }

    @Test fun countryCalloutsStayOnScreenWithoutHidingOtherPins() {
        for (country in order) {
            val m = TraditionsModel(places, country)
            for (width in 46..482 step 4) {
                val half = width / 2f
                val (x, y) = m.labelCenter(half)
                assertTrue(x - half >= 80 && x + half <= 1520 && y in 165f..745f)
                for (p in places) {
                    assertTrue(country + " covers " + p.id + " at width " + width,
                        abs(x - m.world.x(p.x)) > half + 15 || abs(y - m.world.y(p.y)) > 43)
                }
            }
        }
    }

    @Test fun projectedAtlasContainsContoursForEveryMarker() {
        val ids = mutableSetOf<String>()
        DataInputStream(art.resolve("land.bin").inputStream().buffered()).use { input ->
            assertEquals(0x4e453530, input.readInt())
            val count = input.readInt()
            assertEquals(242, count)
            repeat(count) {
                val id = input.readUnsignedByte().toChar().toString() + input.readUnsignedByte().toChar()
                repeat(input.readInt()) {
                    repeat(input.readInt()) {
                        val n = input.readInt()
                        assertTrue(n >= 3)
                        repeat(n * 2) { assertTrue(input.readFloat() in -180.01f..180.01f) }
                        ids.add(id)
                    }
                }
            }
            assertEquals(-1, input.read())
        }
        assertTrue((order - ids).toString(), ids.containsAll(order))
    }
}
