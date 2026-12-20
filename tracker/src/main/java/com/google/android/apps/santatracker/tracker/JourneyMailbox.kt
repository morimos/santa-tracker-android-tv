/*
 * Copyright 2026 Google LLC. Licensed under the Apache License, Version 2.0.
 * Adapted from modvil-tracker-mailbox.js and postcards-data.js for a TV remote
 * and the local itinerary. See LICENSE and assets/legal/tracker-postcards.json.
 */
package com.google.android.apps.santatracker.tracker

import java.io.InputStream

/** Indexes refer to the route, never to the changing positions in the carousel. */
class JourneyMailbox(private val route: SantaRoute, index: InputStream) {
    private val pictures = arrayOfNulls<String>(route.stops.size)
    private val illustrated: List<Int>
    /** Last reached city, including text greetings. Zero until the first arrival. */
    var deliveredThrough = 0
        private set
    var count = 0
        private set
    var open = false
        private set
    var selected = 0
        private set
    var flipped = false
        private set
    /** The village can preview the newest delivered picture without moving the open carousel. */
    val latestPicture get() = illustrated.getOrNull(count - 1) ?: 0
    val position get() = if (picture(selected) == null) 0 else count - illustrated.binarySearch(selected)
    val canStep get() = count > if (position == 0) 0 else 1

    init {
        val byId = route.stops.indices.associateBy { route.stops[it].id }
        val used = mutableSetOf<String>()
        val safeName = Regex("[a-z0-9_-]+")
        index.bufferedReader().useLines { rows ->
            val it = rows.iterator()
            require(it.next() == "id\tcity\tregion\tpostcard")
            for (row in it) {
                val fields = row.split('\t')
                require(fields.size == 4)
                val (id, city, region, key) = fields
                val i = byId.getValue(id)
                val stop = route.stops[i]
                require(i in 1 until route.stops.lastIndex && city == stop.city && region == stop.region)
                require(pictures[i] == null && safeName.matches(key) && used.add(key))
                pictures[i] = key
            }
        }
        illustrated = pictures.indices.filter { pictures[it] != null }
    }

    fun picture(stop: Int): String? = pictures.getOrNull(stop)
    fun delivered(stop: Int): Boolean = stop in 1..deliveredThrough

    /** Same unsigned polynomial hash as the Web fallback, using our stable GeoNames ID. */
    fun noteVariant(stop: Int) = Integer.remainderUnsigned(route.stops[stop].id.hashCode(), 5) + 1

    fun update(frame: JourneyFrame) {
        val last = frame.visitedThrough.coerceIn(0, route.stops.lastIndex - 1)
        if (last == deliveredThrough) return
        deliveredThrough = last
        val match = illustrated.binarySearch(last)
        count = if (match >= 0) match + 1 else -match - 1
        if (open && (selected > last || selected == 0)) show()
    }

    /** The gallery collects pictures only. A map pin can additionally open a note. */
    fun show(stop: Int = 0, back: Boolean = false) {
        selected = if (delivered(stop)) stop else latestPicture
        flipped = back && picture(selected) != null
        open = true
    }

    /** A village pin must never fall back to another city's picture after a clock change. */
    fun showDelivered(stop: Int, back: Boolean = false): Boolean {
        if (!delivered(stop)) return false
        show(stop, back)
        return true
    }

    fun step(direction: Int) {
        if (!open || !canStep) return
        // Newest first. From a note jump to the nearest picture in the requested direction.
        val match = illustrated.binarySearch(selected)
        val next = if (match >= 0) match - direction
            else if (direction > 0) -match - 2 else -match - 1
        show(illustrated[Math.floorMod(next, count)])
    }

    fun flip() {
        if (open && picture(selected) != null) flipped = !flipped
    }

    fun close() {
        open = false
        selected = 0
        flipped = false
    }
}

/** A transient delivery never changes map focus, opens a dialog or queues past arrivals. */
class PostcardDelivery {
    var stop = 0
        private set
    private var lastVisited = -1
    private var showAt = 0L
    private var leaveAt: Long? = null

    fun update(frame: JourneyFrame, now: Long, enabled: Boolean, countryPreview: Boolean = false) {
        val last = frame.visitedThrough
        if (last != lastVisited) {
            stop = if (enabled && frame.visiting) last else 0
            // A viewer joining at touchdown can also see a four-second country card.
            val landed = lastVisited >= 0 && last == lastVisited + 1
            showAt = now + if (landed || countryPreview) 5000 else 600
            lastVisited = last
            leaveAt = null
        }
        if (!enabled || frame.finished) stop = 0
        if (stop != 0 && !frame.visiting && leaveAt == null) {
            if (now < showAt) stop = 0
            leaveAt = now
        }
        if (leaving(now) >= 1f) stop = 0
    }

    fun arriving(now: Long) = ((now - showAt) / 920f).coerceIn(0f, 1f)
    fun leaving(now: Long) = leaveAt?.let { ((now - it) / 740f).coerceIn(0f, 1f) } ?: 0f
}
