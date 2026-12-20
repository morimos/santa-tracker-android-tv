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
    // Keep the action underneath the selected pin so Back restores the same button.
    var selectedIndex: Int? = null
        private set
    private var lastInteraction = 0L
    // Keep an arrival consumed when the same preview is rebuilt after Home or Fullscreen.
    var lastPicture = 0

    fun enter(from: Stop, clock: VillageCountdown): Boolean {
        sync(clock)
        if (open || !clock.flying || from.row != -1) return false
        departure = clock.departure.epochSecond
        return true
    }

    /** [through] is the last visited city, excluding both pole records. */
    fun move(way: Way, through: Int = 0, now: Long = 0L) {
        if (!open) return
        val selected = selectedIndex
        if (selected != null) {
            if (selected !in 1..through || way == Way.DOWN) {
                leaveSelection()
                return
            }
            lastInteraction = now
            if (way == Way.LEFT && selected > 1) selectedIndex = selected - 1
            if (way == Way.RIGHT && selected < through) selectedIndex = selected + 1
            return
        }
        when (way) {
            Way.LEFT -> mailboxFocused = false
            Way.RIGHT -> mailboxFocused = true
            Way.UP -> if (through > 0) {
                selectedIndex = through
                lastInteraction = now
            }
            Way.DOWN -> close()
        }
    }

    /** Use device uptime so fast-forwarding the journey does not shorten the reading break. */
    fun updateSelection(through: Int, now: Long, reading: Boolean) {
        val selected = selectedIndex ?: return
        when {
            selected !in 1..through -> leaveSelection()
            reading -> lastInteraction = now
            now - lastInteraction >= IDLE_MS -> leaveSelection()
        }
    }

    fun leaveSelection(): Boolean {
        if (selectedIndex == null) return false
        selectedIndex = null
        return true
    }

    fun close() {
        departure = 0L
        mailboxFocused = false
        leaveSelection()
        lastPicture = 0
    }

    fun sync(clock: VillageCountdown) {
        if (open && (!clock.flying || departure != clock.departure.epochSecond)) close()
    }

    fun restore(from: Stop, clock: VillageCountdown, departure: Long, mailbox: Boolean, picture: Int = 0,
                selected: Int? = null, now: Long = 0L) {
        close()
        if (departure == clock.departure.epochSecond && enter(from, clock)) {
            mailboxFocused = mailbox
            lastPicture = picture
            // The first frame checks that the saved city has already been visited.
            selectedIndex = selected?.takeIf { it > 0 }
            lastInteraction = now
        }
    }

    private companion object {
        const val IDLE_MS = 20_000L
    }
}
