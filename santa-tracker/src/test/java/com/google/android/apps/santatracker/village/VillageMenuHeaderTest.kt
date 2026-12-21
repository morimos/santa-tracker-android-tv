// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageMenuHeaderTest {
    @Test fun onlyVisibleCountdownChangesRequestAFrame() {
        val roll = CountdownRoll()
        fun text(ms: Long): String {
            roll.update(ms)
            return roll.visible.joinToString(":") { roll.parts[it] }
        }
        val day = 86_400_000L
        val header = VillageMenuHeader(text(300 * day + 60_000), true)
        repeat(60) { assertFalse(header.update(text(300 * day + (59 - it) * 1_000), true)) }
        assertTrue(header.update(text(300 * day - 1_000), true))
        assertTrue(header.update(text(60_000), true))
        assertTrue(header.update(text(59_000), true))
        assertFalse(header.update(text(58_950), true))
        assertTrue(header.update(text(58_000), true))
    }

    @Test fun takeoffSoundAndRecapStillRefreshTheHeader() {
        val header = VillageMenuHeader("01", true)
        assertTrue(header.update("Track Santa", true))
        repeat(60) { assertFalse(header.update("Track Santa", true)) }
        assertTrue(header.update("Track Santa", false))
        assertFalse(header.update("Track Santa", false))
        assertTrue(header.update("Happy Holidays!", false))
        assertTrue(header.update("357", false))
    }
}
