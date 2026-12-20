// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.ArrivalEstimate
import com.google.android.apps.santatracker.tracker.JourneyForecast
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.SantaRoute

/** Reopening the preview picks up any city confirmed or cleared in the full tracker. */
internal class VillageArrival(
    route: SantaRoute, savedId: String?, private val one: String, private val many: String
) {
    constructor(activity: VillageScreen, route: SantaRoute) : this(
        route, HomePicker.savedId(activity),
        activity.ui["tracker_time_from_you_one"], activity.ui["tracker_time_from_you_many"]
    )

    private val arrival = JourneyForecast(route).find(savedId)?.let { route.stops[it].arrival }
    private var minute = -1L
    private var exact = false
    private var caption: String? = null

    /** A null caption leaves the distance visible. The frame timer belongs to the current leg. */
    fun estimate(elapsedMs: Long, frame: JourneyFrame): String? {
        if (arrival == null || frame.stopIndex == 0 || frame.finished) return null
        val remaining = arrival - elapsedMs
        if (remaining <= 0L) return null
        // Cache between minute boundaries, keeping exact ties distinct for Google's rounding.
        val wholeMinutes = remaining / 60_000L
        val onBoundary = remaining % 60_000L == 0L
        if (minute != wholeMinutes || exact != onBoundary) {
            minute = wholeMinutes
            exact = onBoundary
            caption = ArrivalEstimate.format(remaining, one, many)
        }
        return caption
    }
}
