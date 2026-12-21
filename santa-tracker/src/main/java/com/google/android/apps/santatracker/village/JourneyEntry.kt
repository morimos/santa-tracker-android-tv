// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.time.Instant

/** One automatic entry per launch window. Ignore timer ticks behind games and dialogs. */
internal class JourneyEntry(handled: String? = null, pending: String? = null) {
    enum class Action { NONE, OPEN, OFFER }

    // Both keys survive activity recreation. The actual dialog belongs to this window only.
    var handled = handled
        private set
    var pending = pending
        private set
    private var showing = false

    private fun key(clock: VillageCountdown, session: Long) = "${clock.departure.epochSecond}/$session"

    // Sample the press, not the end of the curtain or the Android transition. Play and
    // the featured pick have already resolved to their actual activity by this point.
    fun opening(stop: Stop, now: Instant, session: Long) {
        when (stop) {
            Stop.MENU, Stop.SOUND, Stop.CLOCK, Stop.FAMILY, Stop.RECORDS,
            Stop.TOP, Stop.PLAY, Stop.PICK -> Unit
            else -> covered(now, session)
        }
    }

    fun covered(now: Instant, session: Long) {
        val clock = VillageCountdown.at(now)
        if (clock.waiting) pending = key(clock, session).takeUnless { it == handled }
    }

    // Opening the pole marks the journey so that returning after launch cannot open it
    // twice. Returning before takeoff must rearm the village, even in the final second.
    fun resumed(now: Instant) {
        if (VillageCountdown.at(now).waiting) {
            handled = null
            clearOffer()
        }
    }

    fun mark(clock: VillageCountdown, session: Long) {
        handled = key(clock, session)
        clearOffer()
    }

    private fun clearOffer() {
        showing = false
        pending = null
    }

    fun offers(clock: VillageCountdown, session: Long) =
        showing && clock.flying && pending == key(clock, session)

    // Recheck at button press, even between two ticks or immediately after waking the TV.
    fun answer(clock: VillageCountdown, session: Long): Boolean {
        if (!offers(clock, session)) return false
        mark(clock, session)
        return true
    }

    fun step(now: Instant, session: Long, visible: Boolean): Action {
        val clock = VillageCountdown.at(now)
        val flight = key(clock, session)
        if (pending != flight || clock.reviewAvailable || clock.waiting && (visible || showing)) {
            clearOffer()
        }
        if (!visible || !clock.flying || handled == flight || showing) return Action.NONE
        if (pending == flight) {
            showing = true
            return Action.OFFER
        }
        mark(clock, session)
        return Action.OPEN
    }
}
