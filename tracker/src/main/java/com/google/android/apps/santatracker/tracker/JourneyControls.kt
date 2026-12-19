// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

/** The map may be inspecting a stop while the underlying journey continues. */
class JourneyControls(selected: Int? = null, zoom: Int = 2, var panel: Boolean = true) {
    var selected: Int? = selected
        private set
    var zoom: Int = zoom.coerceIn(0, 4)
        private set

    private fun lastVisited(frame: JourneyFrame) =
        if (frame.visiting) frame.stopIndex else (frame.stopIndex - 1).coerceAtLeast(0)

    fun reconcile(frame: JourneyFrame) {
        val index = selected ?: return
        if (index !in 0..lastVisited(frame)) selected = null
    }

    fun browse(frame: JourneyFrame, direction: Int) {
        val last = lastVisited(frame)
        val current = selected
        selected = when {
            current == null && direction > 0 -> 0
            current == null -> (frame.stopIndex - 1).coerceAtLeast(0)
            else -> (current + direction).coerceIn(0, last)
        }
    }

    fun zoomBy(delta: Int) { zoom = (zoom + delta).coerceIn(0, 4) }

    /** OK and Back first return to Santa. A second press opens options or exits. */
    fun follow(): Boolean {
        if (selected == null) return false
        selected = null
        return true
    }
}
