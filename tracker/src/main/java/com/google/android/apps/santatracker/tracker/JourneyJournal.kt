/*
 * Copyright 2019. Google LLC
 * Copyright 2026 Christmas Village TV contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Adapted from Google Santa Tracker Android's TrackerViewModel and
 * DestinationViewHolder. Use the offline itinerary for the TV destination list.
 */
package com.google.android.apps.santatracker.tracker

/** Rows run from [newest] down to 1. Route indices keep focus stable as new cities appear. */
class JourneyJournal(private val route: SantaRoute) {
    var newest = 0
        private set
    var selected = 0
        private set
    val open: Boolean get() = newest > 0
    private var visitedThrough = 0

    fun show(frame: JourneyFrame, preferred: Int? = null, review: Boolean = false) {
        reconcile(frame, preferred ?: 0, review)
    }

    fun update(frame: JourneyFrame, review: Boolean = false) {
        if (open) reconcile(frame, selected, review)
    }

    private fun reconcile(frame: JourneyFrame, preferred: Int, review: Boolean) {
        // The live journal closes on landing. A review only accepts a completed flight.
        if (frame.stopIndex == 0 || frame.finished != review) return close()
        // The flight target becomes the top row on departure, except on the return to the pole.
        newest = minOf(frame.stopIndex, route.stops.lastIndex - 1)
        visitedThrough = frame.visitedThrough
        selected = if (preferred in 1..newest) preferred else newest
    }

    /** Positive steps move down to earlier cities. Neither D-pad nor page steps wrap. */
    fun move(rows: Int) {
        if (open) selected = (selected.toLong() - rows).coerceIn(1L, newest.toLong()).toInt()
    }

    /** A preview must never open the mailbox's fallback picture, even while seeking. */
    fun readable(mail: JourneyMailbox): Boolean =
        open && selected <= visitedThrough && mail.delivered(selected)

    fun close() {
        newest = 0
        selected = 0
        visitedThrough = 0
    }
}
