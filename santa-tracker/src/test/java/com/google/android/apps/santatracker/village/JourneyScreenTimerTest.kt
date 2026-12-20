// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class JourneyScreenTimerTest {
    private var now = 0L
    private val pending = mutableMapOf<Runnable, Long>()
    private val flags = mutableListOf<Boolean>()
    private val timer = JourneyScreenTimer(
        { flags.add(it) },
        { task, delay -> pending[task] = now + delay },
        { pending.remove(it) }
    )

    private fun advance(ms: Long) {
        now += ms
        pending.filterValues { it <= now }.keys.forEach {
            pending.remove(it)
            it.run()
        }
    }

    @Test fun fiveRealMinutesExpireEvenWhileTheMapKeepsUpdating() {
        timer.interact()
        assertTrue(flags.isEmpty())
        timer.visible(true)
        advance(299_999)
        timer.visible(true)
        assertEquals(listOf(true), flags)
        advance(1)
        timer.visible(true)
        assertEquals(listOf(true, false), flags)
        assertTrue(pending.isEmpty())
        timer.interact()
        assertEquals(listOf(true, false, true), flags)
        assertEquals(600_000L, pending.values.single())
    }

    @Test fun remoteInputRenewsTheDeadlineWithoutTogglingTheWindow() {
        timer.visible(true)
        val old = pending.keys.single()
        advance(240_000)
        timer.interact()
        assertEquals(540_000L, pending.values.single())
        old.run()
        advance(299_999)
        assertEquals(listOf(true), flags)
        advance(1)
        assertEquals(listOf(true, false), flags)
    }

    @Test fun pauseAndLandingReleaseImmediatelyAndIgnoreHiddenInput() {
        timer.visible(true)
        val old = pending.keys.single()
        timer.visible(false)
        timer.interact()
        assertTrue(pending.isEmpty())
        assertEquals(listOf(true, false), flags)
        advance(120_000)
        timer.visible(true)
        old.run()
        assertEquals(420_000L, pending.values.single())
        timer.visible(false)
        timer.visible(false)
        assertEquals(listOf(true, false, true, false), flags)
        assertTrue(pending.isEmpty())
    }

    @Test fun destructionCancelsTheCallbackAndCannotRearmTheWindow() {
        timer.visible(true)
        val old = pending.keys.single()
        timer.close()
        timer.close()
        old.run()
        timer.visible(true)
        timer.interact()
        assertEquals(listOf(true, false), flags)
        assertTrue(pending.isEmpty())
    }
}
