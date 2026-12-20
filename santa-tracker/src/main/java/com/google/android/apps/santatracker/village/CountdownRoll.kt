/* SPDX-License-Identifier: Apache-2.0
 * Copyright 2020 Google LLC
 * Adapted from Google Santa Tracker Web's santa-countdown.js, its stylesheet
 * and lib/time.js. The TV clock uses the departure deadline for every frame.
 */
package com.google.android.apps.santatracker.village

/** The four fields retain their day-to-second indices as the ribbon shrinks. */
internal class CountdownRoll {
    private var second = -1L
    private var previousVisible = IntRange.EMPTY
    var parts = countdown(0L)
        private set
    var previous = parts
        private set
    var visible = IntRange.EMPTY
        private set
    var rolling = false
        private set

    /** True on the first sample and at each new displayed second. */
    fun update(remainingMs: Long): Boolean {
        val next = seconds(remainingMs)
        if (next == second) return false

        val digits = countdown(remainingMs)
        previous = if (second == next + 1L) parts else digits
        previousVisible = visible
        parts = digits
        second = next
        visible = when {
            second >= 300 * DAY -> 0..0
            second >= DAY -> 0..3
            second >= 3600 -> 1..3
            second >= 60 -> 2..3
            second > 0 -> 3..3
            else -> IntRange.EMPTY
        }
        rolling = visible.any { changed(it) }
        return true
    }

    fun changed(index: Int): Boolean =
        index in visible && index in previousVisible && previous[index] != parts[index]

    /** A late frame joins the current roll. Never replay skipped seconds or rewind stale digits. */
    fun progress(remainingMs: Long): Float {
        if (!rolling || seconds(remainingMs) != second) return 1f
        return ((second * 1000L - remainingMs) / 600f).coerceAtMost(1f)
    }

    /** Keep the current frame but snap to the first sample after resuming. */
    fun reset() {
        second = -1L
        previous = parts
        rolling = false
    }

    private fun seconds(ms: Long) = if (ms > 0) (ms - 1L) / 1000L + 1L else 0L

    private companion object {
        const val DAY = 86_400L
    }
}
