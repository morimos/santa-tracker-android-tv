// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.time.Instant

/** One automatic entry per launch window. Ignore timer ticks behind games and dialogs. */
internal class JourneyEntry(var handled: String? = null) {
    enum class Action { NONE, OPEN, OFFER }
    private var awaySince: Instant? = null
    private var awaySession = 0L

    fun covered(now: Instant, session: Long) {
        awaySince = now
        awaySession = session
    }

    // Opening the pole marks the journey so that returning after launch cannot open it
    // twice. Returning before takeoff must rearm the village, even in the final second.
    fun resumed(now: Instant) {
        if (VillageCountdown.at(now).waiting) {
            handled = null
            awaySince = null
        }
    }

    fun mark(clock: VillageCountdown, session: Long) {
        handled = "${clock.departure.epochSecond}/$session"
    }

    fun step(now: Instant, session: Long, visible: Boolean): Action {
        if (!visible) return Action.NONE
        val before = awaySince
        awaySince = null
        val clock = VillageCountdown.at(now)
        if (!clock.flying || handled == "${clock.departure.epochSecond}/$session") return Action.NONE
        mark(clock, session)
        // If a game covered departure, let the player choose when they return.
        return if (before != null && awaySession == session && before.isBefore(clock.departure)) Action.OFFER
        else Action.OPEN
    }
}
