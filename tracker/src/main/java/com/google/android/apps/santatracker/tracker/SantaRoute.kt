/*
 * Copyright 2019. Google LLC
 * Copyright 2020 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Adapted from Google Santa Tracker Android's TrackerViewModel, PresentCounter,
 * SantaMarker and Google Santa Tracker Web's modvil/elements/maputils.js.
 * Resolve each frame from a bundled itinerary and a caller-supplied time.
 */
package com.google.android.apps.santatracker.tracker

import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneOffset
import java.util.Collections
import kotlin.math.roundToLong

object JourneySchedule {
    const val DURATION_MS = 25L * 60 * 60 * 1000

    fun start(year: Int): Instant = LocalDate.of(year, Month.DECEMBER, 24)
        .atTime(10, 0).toInstant(ZoneOffset.UTC)
}

/** Times are milliseconds relative to takeoff. Presents are cumulative at departure. */
data class RouteStop(
    val id: String,
    val city: String,
    val region: String,
    val location: GeoPoint,
    val arrival: Long,
    val departure: Long,
    val presents: Long
)

/**
 * During flight stopIndex identifies the destination. On arrival it identifies the current
 * stop until departure. Heading is clockwise from north. remainingMs counts down to the
 * next arrival or departure and stays at zero after landing.
 */
data class JourneyFrame(
    val position: GeoPoint,
    val heading: Double,
    val stopIndex: Int,
    val visiting: Boolean,
    val gifts: Long,
    val distanceKm: Double,
    val remainingMs: Long,
    val finished: Boolean
)

class SantaRoute private constructor(val stops: List<RouteStop>) {
    private val distances = DoubleArray(stops.size)
    private val headings = DoubleArray(stops.size)

    init {
        for (i in 1..stops.lastIndex) {
            val from = stops[i - 1].location
            val to = stops[i].location
            distances[i] = distances[i - 1] + from.distanceTo(to)
            headings[i] = from.headingTo(to)
        }
    }

    /** A clock jump, resume or seek yields the same frame as uninterrupted playback. */
    fun at(elapsedMs: Long): JourneyFrame {
        if (elapsedMs < 0) {
            return JourneyFrame(stops.first().location, headings[1], 0, true, 0, 0.0,
                -elapsedMs.coerceAtLeast(-Long.MAX_VALUE), false)
        }
        if (elapsedMs >= JourneySchedule.DURATION_MS) {
            return JourneyFrame(stops.last().location, headings.last(), stops.lastIndex, true,
                stops.last().presents, distances.last(), 0, true)
        }

        // Android leaves at exactly departure, so pick the first departure strictly after now.
        val match = stops.binarySearchBy(elapsedMs) { it.departure }
        val index = if (match >= 0) match + 1 else match.inv()
        val previous = stops[index - 1]
        val current = stops[index]
        val visiting = elapsedMs >= current.arrival
        val start = if (visiting) current.arrival else previous.departure
        val end = if (visiting) current.departure else current.arrival
        val progress = (elapsedMs - start).toDouble() / (end - start)
        val travel = if (visiting) 1.0 else progress

        // Modvil rounds once at display time, also when joining halfway through a visit.
        val ratio = if (visiting) 0.3 + progress * 0.7 else progress * 0.3
        val gifts = previous.presents + (current.presents - previous.presents) * ratio
        val km = distances[index - 1] + (distances[index] - distances[index - 1]) * travel
        return JourneyFrame(
            previous.location.interpolate(current.location, travel), headings[index], index,
            visiting, gifts.roundToLong(), km, end - elapsedMs, false
        )
    }

    companion object {
        private const val HEADER = "id\tcity\tregion\tlat\tlng\tarrivalMs\tdepartureMs\tpresents"

        fun read(input: InputStream): SantaRoute {
            val stops = input.bufferedReader(Charsets.UTF_8).use { reader ->
                require(reader.readLine() == HEADER) { "Unexpected tracker route header" }
                reader.lineSequence().mapIndexed { index, line ->
                    val fields = line.split('\t')
                    require(fields.size == 8 && fields.none { it.isBlank() }) {
                        "Invalid tracker route row ${index + 2}"
                    }
                    val point = GeoPoint(fields[3].toDouble(), fields[4].toDouble())
                    require(point.lat in -90.0..90.0 && point.lng in -180.0..180.0) {
                        "Invalid coordinates on row ${index + 2}"
                    }
                    RouteStop(fields[0], fields[1], fields[2], point, fields[5].toLong(),
                        fields[6].toLong(), fields[7].toLong())
                }.toList()
            }
            require(stops.size >= 3 && stops.map { it.id }.toSet().size == stops.size) {
                "Expected a round trip with distinct stop identifiers"
            }
            val first = stops.first()
            val last = stops.last()
            require(first.id == "takeoff" && first.arrival == 0L && first.departure == 0L &&
                first.presents == 0L) { "Invalid takeoff" }
            require(last.id == "landing" && last.location == first.location &&
                last.arrival == JourneySchedule.DURATION_MS && last.departure == last.arrival &&
                last.presents == stops[stops.lastIndex - 1].presents) { "Invalid landing" }
            for (i in 1..stops.lastIndex) {
                val previous = stops[i - 1]
                val stop = stops[i]
                require(previous.departure < stop.arrival &&
                    (i == stops.lastIndex || stop.arrival < stop.departure) &&
                    previous.presents <= stop.presents) { "Invalid leg on row ${i + 2}" }
            }
            return SantaRoute(Collections.unmodifiableList(stops))
        }
    }
}
