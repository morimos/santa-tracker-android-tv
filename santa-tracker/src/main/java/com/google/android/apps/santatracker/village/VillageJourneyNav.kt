// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

/** Separate focus lets the village keep its header button, section and game column. */
internal class VillageJourneyNav {
    // The departure identifies the season across activity recreation. Zero means closed.
    var departure = 0L
        private set
    val open get() = departure != 0L
    var mailboxFocused = false
        private set
    // Keep an arrival consumed when the same preview is rebuilt after Home or Fullscreen.
    var lastPicture = 0

    fun enter(from: Stop, clock: VillageCountdown): Boolean {
        sync(clock)
        if (open || !clock.flying || from.row != -1) return false
        departure = clock.departure.epochSecond
        return true
    }

    fun move(way: Way) {
        if (!open) return
        when (way) {
            Way.LEFT -> mailboxFocused = false
            Way.RIGHT -> mailboxFocused = true
            Way.UP -> Unit
            Way.DOWN -> close()
        }
    }

    fun close() {
        departure = 0L
        mailboxFocused = false
        lastPicture = 0
    }

    fun sync(clock: VillageCountdown) {
        if (open && (!clock.flying || departure != clock.departure.epochSecond)) close()
    }

    fun restore(from: Stop, clock: VillageCountdown, departure: Long, mailbox: Boolean, picture: Int = 0) {
        close()
        if (departure == clock.departure.epochSecond && enter(from, clock)) {
            mailboxFocused = mailbox
            lastPicture = picture
        }
    }
}
