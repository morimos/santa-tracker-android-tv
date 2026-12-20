// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownRollTest {
    private val clock = CountdownRoll()
    private val day = 86_400_000L

    @Test fun roundsUpBeforeHidingLeadingFields() {
        fun expect(ms: Long, digits: String) {
            clock.update(ms)
            assertEquals("at $ms ms", digits, clock.visible.joinToString(":") { clock.parts[it] })
        }
        expect(325 * day + 12_345, "325")
        expect(300 * day - 999, "300")
        expect(300 * day - 1000, "299:23:59:59")
        expect(100 * day, "100:00:00:00")
        expect(100 * day - 1000, "99:23:59:59")
        expect(day - 999, "01:00:00:00")
        expect(day - 1000, "23:59:59")
        expect(3_599_001, "01:00:00")
        expect(3_599_000, "59:59")
        expect(59_001, "01:00")
        expect(59_000, "59")
        expect(10_001, "11")
        expect(10_000, "10")
        expect(1, "01")
        expect(0, "")
        expect(-1, "")
    }

    @Test fun ignoresHiddenTicksAndOnlyRollsPreviouslyVisibleFieldsWhenTheYearOpensUp() {
        clock.update(300 * day + 1000)
        clock.update(300 * day)
        assertFalse(clock.rolling)
        assertEquals(1f, clock.progress(300 * day), 0f)
        clock.update(300 * day - 1000)
        assertEquals(listOf(0), clock.visible.filter(clock::changed))
        assertEquals("300", clock.previous[0])
        assertEquals("299", clock.parts[0])
    }

    @Test fun rollsChangedValuesTogetherAndDropsDisappearingFields() {
        clock.update(day)
        clock.update(day - 1000)
        assertEquals(listOf(1, 2, 3), (0..3).filter(clock::changed))
        clock.update(day - 2000)
        assertEquals(listOf(3), (0..3).filter(clock::changed))
        clock.update(60_000)
        clock.update(59_000)
        assertEquals(listOf(3), (0..3).filter(clock::changed))
        clock.update(1)
        clock.update(0)
        assertFalse(clock.rolling)
    }

    @Test fun rollLastsSixHundredMillisecondsFromTheBoundaryRegardlessOfRefreshRate() {
        assertTrue(clock.update(12_001))
        val before = clock.parts
        assertTrue(clock.update(11_850))
        val during = clock.parts
        assertTrue(clock.rolling)
        assertSame(before, clock.previous)
        assertEquals(0f, clock.progress(12_000), 0f)
        assertEquals(.25f, clock.progress(11_850), 0f)
        assertFalse(clock.update(11_700))
        assertSame(during, clock.parts)
        assertSame(before, clock.previous)
        assertEquals(.5f, clock.progress(11_700), 0f)
        assertEquals(1f, clock.progress(11_400), 0f)
        assertEquals(1f, clock.progress(11_001), 0f)
        assertEquals(1f, clock.progress(11_000), 0f)
        assertEquals(1f, clock.progress(12_001), 0f)
    }

    @Test fun firstFrameTimeJumpsAndResumeShowTheCurrentValuesImmediately() {
        fun snap(ms: Long) {
            clock.update(ms)
            assertSame(clock.parts, clock.previous)
            assertFalse(clock.rolling)
            assertEquals(1f, clock.progress(ms), 0f)
        }
        snap(45_000)
        snap(43_000)
        snap(44_000)
        clock.update(43_000)
        assertTrue(clock.rolling)
        clock.reset()
        assertFalse(clock.changed(3))
        snap(42_000)
        clock.update(41_000)
        assertTrue(clock.rolling)
    }
}
