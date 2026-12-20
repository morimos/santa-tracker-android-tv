// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

/** Match the bundled Holiday Traditions to the first landing in each country. */
class JourneyFacts(private val route: SantaRoute, ids: Set<String>) {
    private val countries = mutableListOf<String>()
    private val countAt = IntArray(route.stops.size)

    init {
        val remaining = ids.toMutableSet()
        for (i in 1 until route.stops.lastIndex) {
            val region = route.stops[i].region
            val id = if (region == "GB") "uk" else region.lowercase()
            if (remaining.remove(id)) countries.add(id)
            countAt[i] = countries.size
        }
        countAt[route.stops.lastIndex] = countries.size
    }

    val total get() = countries.size
    var count = 0
        private set
    var open = false
        private set
    // Keep an absolute index so new arrivals never move the reader to a different story.
    private var cursor = -1
    val selected get() = countries.getOrNull(cursor)
    val position get() = if (cursor < 0) 0 else count - cursor

    private var previous: JourneyFrame? = null
    private var lastTick = 0L
    private var furthest = 0
    private var previewId: String? = null
    private var previewUntil = 0L

    /** Unlock from route time, even while hidden. Only a fresh arrival can start a preview. */
    fun update(frame: JourneyFrame, now: Long, allowPreview: Boolean) {
        val reached = frame.visitedThrough
        count = countAt[reached]
        if (open && cursor !in 0 until count) cursor = count - 1

        val prior = previous
        val visible = allowPreview && !open && frame.visiting && !frame.finished
        if (!visible || prior?.stopIndex != frame.stopIndex) previewId = null
        if (reached > furthest) {
            furthest = reached
            if (visible && count > countAt[reached - 1]) {
                val stop = route.stops[reached]
                val sinceArrival = stop.departure - stop.arrival - frame.remainingMs
                // Slow TVs may need more than a second to draw the first map. Join the
                // original four-second window only while at least one second remains.
                // An existing flight must cross this exact landing without a seek.
                val arrived = if (prior == null) sinceArrival in 0L..3_000L
                    else !prior.visiting && prior.stopIndex == reached && sinceArrival in 0L until 1_000L &&
                        prior.remainingMs + sinceArrival <= 1_500L && now - lastTick in 0L..1_500L
                if (arrived) {
                    previewId = countries[count - 1]
                    previewUntil = now + 4_000L - sinceArrival
                }
            }
        }
        previous = frame
        lastTick = now
    }

    fun preview(now: Long): String? = if (now < previewUntil) previewId else null

    fun show(preferred: String? = null) {
        previewId = null
        open = true
        val index = if (preferred == null) -1 else countries.indexOf(preferred)
        cursor = if (index in 0 until count) index else count - 1
    }

    /** As in the mailbox, Right moves to older entries and Left to newer ones. */
    fun step(direction: Int) {
        if (open && count > 1) cursor = Math.floorMod(cursor - direction, count)
    }

    fun close() {
        open = false
        cursor = -1
    }
}
