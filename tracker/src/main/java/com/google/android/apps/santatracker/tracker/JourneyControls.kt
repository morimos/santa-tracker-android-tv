// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

/** Stable preference IDs. Pre-0.34 TVs only stored whether the camera was automatic. */
enum class JourneyCameraMode(val id: String) {
    OFF("off"), CLASSIC("classic"), DYNAMIC("dynamic");

    companion object {
        fun fromSaved(id: String?, automatic: Boolean = true): JourneyCameraMode =
            entries.firstOrNull { it.id == id } ?: if (automatic) CLASSIC else OFF
    }
}

/** The stored ID is independent of the menu position and the language of the TV. */
enum class JourneyDataMode(val id: String) {
    DETAILED("detailed"), COMPACT("compact"), CHRONICLE("chronicle"), OFF("off");

    companion object {
        fun fromSaved(id: String?) = entries.firstOrNull { it.id == id } ?: DETAILED
    }
}

/** The map may be inspecting a stop while the underlying journey continues. */
class JourneyControls(selected: Int? = null, zoom: Int = 2, panel: Boolean = true,
                      waiting: Boolean = false) {
    var dataMode = if (panel) JourneyDataMode.DETAILED else JourneyDataMode.OFF
    val panel get() = dataMode != JourneyDataMode.OFF
    // The full card supplies the departure date at the pole and historic times on selected pins.
    private val followingSleigh get() = !waiting && selected == null && !exploring
    val compact get() = dataMode == JourneyDataMode.COMPACT && followingSleigh
    val chronicle get() = dataMode == JourneyDataMode.CHRONICLE && followingSleigh
    var waiting: Boolean = waiting
        private set
    var selected: Int? = selected.takeUnless { waiting }
        private set
    var exploring = false
        private set
    var returning: JourneyReturn? = null
        get() = field?.takeUnless { it.finished }
        private set
    var zoom: Int = zoom.coerceIn(0, 4)
        private set
    private val cruiseZoom = if (waiting) 2 else this.zoom
    private var previousZoom: Int? = null
    private var lastActiveMs = -1L
    private var remainingMs = IDLE_MS
    private val orbit = JourneyOrbit()
    private var orbitRequested = false
    val canOrbit get() = !waiting && !exploring && selected == null && returning == null
    val orbiting get() = orbit.active
    var bearing = 0f
        private set

    /** The options dialog still owns focus when the viewer selects the greeting. */
    fun requestOrbit() {
        if (canOrbit && !orbiting) orbitRequested = true
    }

    /** Emit the greeting only on the first visible frame, once the dialog is gone. */
    fun updateOrbit(nowMs: Long, visible: Boolean): Boolean {
        if (!visible) {
            if (orbiting) cancelOrbit()
            return false
        }
        val start = orbitRequested && canOrbit
        orbitRequested = false
        if (start) {
            // A manual zoom must not expire halfway through the turn.
            if (previousZoom != null) interact(nowMs)
            orbit.start(nowMs)
        }
        bearing = orbit.bearing(nowMs)
        return start
    }

    fun cancelOrbit() {
        orbitRequested = false
        orbit.cancel()
        bearing = 0f
    }

    /** Save the stable zoom across activity recreation, not a temporary inspection level. */
    val baseZoom: Int get() = previousZoom ?: zoom
    /** Android's five-second warning, shown at the end of the Web tracker's 20-second delay. */
    val countdownSeconds: Int get() =
        if (lastActiveMs >= 0L && remainingMs in 1L..5_000L) ((remainingMs + 999L) / 1000L).toInt() else 0

    var cameraMode = JourneyCameraMode.CLASSIC
        private set
    var automatic: Boolean
        get() = cameraMode != JourneyCameraMode.OFF
        set(value) {
            if (automatic != value) selectCamera(if (value) JourneyCameraMode.CLASSIC else JourneyCameraMode.OFF)
        }

    fun selectCamera(mode: JourneyCameraMode, displayedZoom: Int = zoom) {
        if (mode == cameraMode) return
        val wasAutomatic = automatic
        if (mode == JourneyCameraMode.OFF && autoFollowing) zoom = displayedZoom.coerceIn(0, 4)
        cameraMode = mode
        // Switching follow styles must not end a manual inspection or change its deadline.
        if (wasAutomatic == automatic) return
        cancelReturn()
        // Exploration always borrows its own zoom, even in fixed camera mode.
        if (exploring) {
            resetTimer()
            return
        }
        resetInteraction()
        // A stop is already one level closer. Never add that bonus again on each toggle.
        if (automatic) {
            if (selected == null) zoom = cruiseZoom else previousZoom = cruiseZoom
        }
    }

    val autoFollowing: Boolean get() = !waiting && automatic && !exploring && selected == null && previousZoom == null
    val dynamicFollowing: Boolean get() = cameraMode == JourneyCameraMode.DYNAMIC && autoFollowing &&
        returning == null && !orbitRequested && !orbiting

    /** The pole has its own overview zoom. Keep dashboard and camera preferences at launch. */
    fun takeOff() {
        if (!waiting) return
        waiting = false
        zoom = cruiseZoom
        resetInteraction()
    }

    fun explore(nowMs: Long, displayedZoom: Int) {
        if (waiting) return
        if (previousZoom == null) previousZoom = zoom
        selected = null
        exploring = true
        zoom = displayedZoom.coerceIn(0, 4)
        interact(nowMs)
    }

    fun cancelReturn() { returning = null }

    /** Call before each D-pad action, including repeats at the limits of a list or zoom. */
    fun interact(nowMs: Long, displayedZoom: Int = zoom) {
        cancelOrbit()
        cancelReturn()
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
        if (waiting || exploring) return
        cancelReturn()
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
        if (selected == null && !exploring && previousZoom == null) return false
        if (exploring || selected != null) returning = JourneyReturn()
        exploring = false
        selected = null
        zoom = baseZoom
        resetInteraction()
        return true
    }

    private fun resetInteraction() {
        previousZoom = null
        resetTimer()
    }

    private fun resetTimer() {
        lastActiveMs = -1L
        remainingMs = IDLE_MS
    }

    private companion object {
        const val IDLE_MS = 20_000L
    }
}
