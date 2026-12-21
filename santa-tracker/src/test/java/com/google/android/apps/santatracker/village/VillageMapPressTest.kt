// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class VillageMapPressTest {
    @Test fun losingFocusCancelsBothTheTimerAndThePendingTap() {
        val press = VillageMapPress()
        press.begin(23, 1, 150)
        press.cancel()
        assertFalse(press.matches(23, 1))
        assertFalse(press.hold())
        press.begin(23, 1, 1_000)
        assertTrue(press.matches(23, 1))
        assertFalse(press.release(1_100))
        assertFalse(press.matches(23, 1))
    }

    @Test fun tapBelongsToOneButtonOnOneRemote() {
        val press = VillageMapPress()
        press.begin(23, 3, 500)
        assertFalse(press.matches(23, 4))
        assertFalse(press.matches(24, 3))
        assertTrue(press.matches(23, 3))
        assertFalse(press.release(979))
        assertFalse(press.hold())
    }

    @Test fun holdAndLateReleaseFireOnlyOnce() {
        val press = VillageMapPress()
        press.begin(23, 3, 500)
        assertTrue(press.hold())
        assertFalse(press.hold())
        assertFalse(press.matches(23, 3))
        press.begin(23, 3, 1000)
        assertTrue(press.release(1480))
        assertFalse(press.hold())
        press.begin(23, 3, 1600)
        press.cancel()
        assertFalse(press.hold())
        assertFalse(press.matches(23, 3))
    }
}
