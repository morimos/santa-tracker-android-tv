// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageButtonMotionTest {
    @Test fun rapidFocusReversalContinuesFromTheVisibleHeight() {
        val button = VillageButtonMotion(200, 200)
        assertTrue(button.update(0, true, true))
        button.update(100, true, true)
        assertEquals(.5f, button.lift, 0f)
        button.update(100, false, true)
        assertEquals(.5f, button.lift, 0f)
        button.update(200, false, true)
        assertEquals(.25f, button.lift, 0f)
        assertFalse(button.update(300, false, true))
        assertEquals(0f, button.lift, 0f)
    }

    @Test fun quickPlayTapStartsImmediatelyAndTheRingEndsAfterThreeHundredMilliseconds() {
        val play = VillageButtonMotion(250, 150)
        play.update(0, true, true)
        play.press(500)
        assertTrue(play.update(500, true, true))
        assertTrue(play.pressure > 0f)
        assertEquals(0f, play.ripple, 0f)
        play.update(650, true, true)
        assertEquals(1f, play.pressure, 0f)
        assertEquals(.5f, play.ripple, 0f)
        assertTrue(play.update(800, true, true))
        assertEquals(1f, play.ripple, 0f)
        assertFalse(play.update(900, true, true))
        assertEquals(0f, play.pressure, 0f)
        assertEquals(1f, play.lift, 0f)
    }

    @Test fun heldButtonStaysFlushAndClickDoesNotRestartThePulse() {
        val sound = VillageButtonMotion(250, 50)
        sound.update(0, true, true)
        sound.update(250, true, true)
        assertEquals(-2f, sound.offset(5f, 2f), 0f)
        sound.update(300, true, true, down = true)
        sound.update(350, true, true, down = true)
        assertEquals(5f, sound.offset(5f, 2f), 0f)
        assertFalse(sound.update(900, true, true, down = true))
        sound.press(900)
        assertTrue(sound.update(900, true, true))
        assertEquals(1f, sound.ripple, 0f)
        assertFalse(sound.update(1150, true, true))
        assertEquals(-2f, sound.offset(5f, 2f), 0f)
    }

    @Test fun disablingAnimationSettlesFocusAndCancelsThePress() {
        val button = VillageButtonMotion(200, 200)
        button.press(100)
        button.update(120, true, true)
        assertFalse(button.update(150, true, false))
        assertEquals(-4f, button.offset(10f, 4f), 0f)
        assertEquals(1f, button.ripple, 0f)
        assertFalse(button.update(155, true, true))
        assertFalse(button.update(160, false, false))
        assertEquals(0f, button.offset(10f, 4f), 0f)
    }

    @Test fun delayedFrameSkipsAnExpiredTap() {
        val menu = VillageButtonMotion(250, 50)
        menu.press(50)
        assertFalse(menu.update(8000, false, true))
        assertEquals(0f, menu.pressure, 0f)
        assertEquals(1f, menu.ripple, 0f)
    }
}
