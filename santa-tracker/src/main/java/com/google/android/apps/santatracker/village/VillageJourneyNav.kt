// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.GeoPoint
import com.google.android.apps.santatracker.tracker.JourneyExplorer

/** Separate focus lets the village keep its header button, section and game column. */
internal class VillageJourneyNav {
    // The departure identifies the season across activity recreation. Zero means closed.
    var departure = 0L
        private set
    val open get() = departure != 0L
    var waiting = false
        private set
    // Keep the action underneath either map mode so Back restores the same button.
    private enum class Action { EXPLORE, FULLSCREEN, MAILBOX }
    private var action = Action.FULLSCREEN
    val mailboxFocused get() = action == Action.MAILBOX
    val exploreFocused get() = action == Action.EXPLORE
    private val explorer = JourneyExplorer()
    val center get() = explorer.center
    var zoom = 2
        private set
    var countdownSeconds = 0
        private set
    var selectedIndex: Int? = null
        private set
    private var lastInteraction = 0L
    // Keep an arrival consumed when the same preview is rebuilt after Home or Fullscreen.
    var lastPicture = 0

    fun enter(from: Stop, clock: VillageCountdown): Boolean {
        sync(clock)
        if (open || from.row != -1 || !(clock.polePreview || clock.flying)) return false
        departure = clock.departure.epochSecond
        waiting = clock.polePreview
        return true
    }

    /** Enter at the sleigh or restore a free view from the same flight. */
    fun explore(point: GeoPoint, zoom: Int, now: Long) {
        if (!open || waiting || !point.lat.isFinite() || !point.lng.isFinite()) return
        action = Action.EXPLORE
        selectedIndex = null
        explorer.show(point)
        setZoom(zoom, now)
    }

    fun setZoom(zoom: Int, now: Long) {
        if (!explorer.open) return
        this.zoom = zoom.coerceIn(0, 4)
        interact(now)
    }

    fun interact(now: Long) {
        lastInteraction = now
        countdownSeconds = 0
    }

    /** [through] is the last visited city, excluding both pole records. */
    fun move(way: Way, through: Int = 0, now: Long = 0L, repeat: Int = 0) {
        if (!open) return
        if (waiting) {
            if (way == Way.DOWN) close()
            return
        }
        if (explorer.open) {
            val dx = when (way) { Way.LEFT -> -1; Way.RIGHT -> 1; else -> 0 }
            val dy = when (way) { Way.UP -> -1; Way.DOWN -> 1; else -> 0 }
            explorer.move(dx, dy, repeat, zoom)
            interact(now)
            return
        }
        val selected = selectedIndex
        if (selected != null) {
            if (selected !in 1..through || way == Way.DOWN) {
                leaveSelection()
                return
            }
            interact(now)
            if (way == Way.LEFT && selected > 1) selectedIndex = selected - 1
            if (way == Way.RIGHT && selected < through) selectedIndex = selected + 1
            return
        }
        when (way) {
            Way.LEFT -> action = if (mailboxFocused) Action.FULLSCREEN else Action.EXPLORE
            Way.RIGHT -> action = if (exploreFocused) Action.FULLSCREEN else Action.MAILBOX
            Way.UP -> if (through > 0) {
                selectedIndex = through
                interact(now)
            }
            Way.DOWN -> close()
        }
    }

    /** Use device uptime so fast-forwarding the journey does not shorten the reading break. */
    fun updateSelection(through: Int, now: Long, reading: Boolean) {
        val selected = selectedIndex
        if (selected == null && !explorer.open) return
        val remaining = IDLE_MS - (now - lastInteraction)
        when {
            selected != null && selected !in 1..through -> leaveSelection()
            reading -> interact(now)
            remaining <= 0L -> leaveSelection()
            explorer.open && remaining <= 5_000L -> countdownSeconds = ((remaining + 999L) / 1000L).toInt()
        }
    }

    fun leaveSelection(): Boolean {
        if (selectedIndex == null && !explorer.open) return false
        selectedIndex = null
        explorer.close()
        zoom = 2
        countdownSeconds = 0
        return true
    }

    fun close() {
        departure = 0L
        waiting = false
        action = Action.FULLSCREEN
        leaveSelection()
        lastPicture = 0
    }

    fun sync(clock: VillageCountdown) {
        if (!open) return
        when {
            departure != clock.departure.epochSecond -> close()
            clock.flying -> waiting = false
            // A rewind from flight must discard its mail, map position and pin.
            !waiting || !clock.polePreview -> close()
        }
    }

    fun restore(from: Stop, clock: VillageCountdown, departure: Long, mailbox: Boolean, picture: Int = 0,
                selected: Int? = null, now: Long = 0L, exploreFocused: Boolean = false) {
        close()
        if (departure != clock.departure.epochSecond || !enter(from, clock)) return
        if (waiting) return
        action = when {
            mailbox -> Action.MAILBOX
            exploreFocused -> Action.EXPLORE
            else -> Action.FULLSCREEN
        }
        lastPicture = picture
        // The first frame checks that the saved city has already been visited.
        selectedIndex = selected?.takeIf { it > 0 }
        interact(now)
    }

    private companion object {
        const val IDLE_MS = 20_000L
    }
}
