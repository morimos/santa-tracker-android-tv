// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.text.NumberFormat
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeCardTest {
    @Test fun hoursDoNotWrapAtMidnightAndPositiveFractionsRoundUp() {
        assertEquals("25:00:00", homeCountdown(90_000_000))
        assertEquals("24:00:01", homeCountdown(86_400_001))
        assertEquals("24:00:00", homeCountdown(86_400_000))
        assertEquals("00:30:00", homeCountdown(1_800_000))
        assertEquals("00:00:01", homeCountdown(1))
        assertEquals("00:00:00", homeCountdown(0))
    }

    @Test fun displayZeroOnlyAtTheChosenCity() {
        val km = NumberFormat.getIntegerInstance(Locale.GERMAN)
        assertEquals("4.167 km", homeDistance(4167.1, km))
        assertEquals("1 km", homeDistance(1.0, km))
        assertEquals("< 1 km", homeDistance(0.23, km))
        assertEquals("0 km", homeDistance(0.0, km))
    }
}
