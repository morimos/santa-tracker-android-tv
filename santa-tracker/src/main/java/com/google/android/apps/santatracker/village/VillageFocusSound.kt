/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

/** Debounce only intentional card focus changes. Automatic previews never call this. */
internal class VillageFocusSound {
    private var lastMove = 0L
    private var selected: Stop? = null
    private var pending = false

    /** A single press responds quickly. During a burst wait for the remote to settle. */
    fun move(stop: Stop, now: Long): Long? {
        if (selected == stop) return null
        val delay = if (selected != null && now - lastMove < 250L) 250L else 90L
        lastMove = now
        selected = stop
        pending = true
        return delay
    }

    fun take(): Stop? {
        if (!pending) return null
        pending = false
        return selected
    }

    fun cancel() {
        selected = null
        pending = false
    }

    companion object {
        // Relative Klang gains for menu_<scene>_over, scaled for TV playback.
        fun volume(stop: Stop): Float = .2f * when (stop) {
            Stop.CANVAS -> 1.7783f
            Stop.SKETCH -> 4.4668f
            Stop.ELF -> .8913f
            Stop.GIVING -> .631f
            Stop.TRADITIONS, Stop.JAM, Stop.JETPACK, Stop.PRESENT -> .7079f
            Stop.RUNNER -> .7943f
            Stop.SEARCH -> 1.9953f
            Stop.SELFIE -> 1.4125f
            Stop.BOATLOAD -> 2.2387f
            else -> 1f
        }
    }
}
