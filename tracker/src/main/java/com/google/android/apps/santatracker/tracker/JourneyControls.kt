// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

/** The map may be inspecting a stop while the underlying journey continues. */
class JourneyControls(selected: Int? = null, zoom: Int = 2, var panel: Boolean = true,
                      waiting: Boolean = false) {
    var waiting: Boolean = waiting
        private set
    var selected: Int? = selected.takeUnless { waiting }
        private set
    var zoom: Int = zoom.coerceIn(0, 4)
        private set
    private val cruiseZoom = if (waiting) 2 else this.zoom
    private var previousZoom: Int? = null
    private var lastActiveMs = -1L
    private var remainingMs = IDLE_MS

    /** Save the stable zoom across activity recreation, not a temporary inspection level. */
    val baseZoom: Int get() = previousZoom ?: zoom
    var automatic: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            // Turning automation off makes the user's current zoom the fixed level.
            resetInteraction()
            // A stop is already one level closer. Never add that bonus again on each toggle.
            if (value) {
                if (selected == null) zoom = cruiseZoom else previousZoom = cruiseZoom
            }
        }
    val autoFollowing: Boolean get() = !waiting && automatic && selected == null && previousZoom == null

    /** The pole has its own overview zoom. Keep dashboard and camera preferences at launch. */
    fun takeOff() {
        if (!waiting) return
        waiting = false
        zoom = cruiseZoom
        resetInteraction()
    }

    /** Call before each D-pad action, including repeats at the limits of a list or zoom. */
    fun interact(nowMs: Long, displayedZoom: Int = zoom) {
        if (waiting || !automatic) return
        if (previousZoom == null) {
            previousZoom = zoom
            // Continue from the camera's visible scale, even while easing into a stop.
            if (selected == null) zoom = displayedZoom.coerceIn(0, 4)
        }
        remainingMs = IDLE_MS
        lastActiveMs = nowMs
    }

    /** Use monotonic uptime, independent of the simulated journey. Pause at loss of map focus. */
    fun updateIdle(nowMs: Long, active: Boolean) {
        if (waiting || !automatic || autoFollowing) return
        if (lastActiveMs >= 0L) {
            remainingMs -= (nowMs - lastActiveMs).coerceIn(0L, remainingMs)
        }
        lastActiveMs = if (active) nowMs else -1L
        if (active && remainingMs == 0L) follow()
    }

    private fun lastVisited(frame: JourneyFrame) =
        if (frame.visiting) frame.stopIndex else (frame.stopIndex - 1).coerceAtLeast(0)

    fun reconcile(frame: JourneyFrame) {
        val index = selected ?: return
        if (index !in 0..lastVisited(frame)) follow()
    }

    fun browse(frame: JourneyFrame, direction: Int) {
        if (waiting) return
        val last = lastVisited(frame)
        val current = selected
        selected = when {
            current == null && direction > 0 -> 0
            current == null -> (frame.stopIndex - 1).coerceAtLeast(0)
            else -> (current + direction).coerceIn(0, last)
        }
    }

    fun zoomBy(delta: Int) { zoom = (zoom + delta).coerceIn(0, 4) }

    /** Back clears the inspected pin and any manual override before exiting the tracker. */
    fun follow(): Boolean {
        if (selected == null && previousZoom == null) return false
        selected = null
        zoom = baseZoom
        resetInteraction()
        return true
    }

    private fun resetInteraction() {
        previousZoom = null
        lastActiveMs = -1L
        remainingMs = IDLE_MS
    }

    private companion object {
        const val IDLE_MS = 20_000L
    }
}
