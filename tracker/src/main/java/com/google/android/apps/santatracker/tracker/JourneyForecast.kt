/*
 * Copyright 2020 Google LLC
 * Copyright 2026 Christmas Village TV contributors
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
 * Adapted from Google Santa Tracker Web's modvil/elements/maputils.js
 * closestArrival. Prefer the TV's named zone before comparing UTC offsets.
 */
package com.google.android.apps.santatracker.tracker

import java.text.Normalizer
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

enum class HomePhase { UPCOMING, NEARBY, HERE, VISITED }

/** Great-circle distance to the live sleigh and time until arrival at the chosen city. */
data class HomeArrival(val distanceKm: Double, val remainingMs: Long, val phase: HomePhase)

class JourneyForecast(private val route: SantaRoute) {
    private val cities = 1 until route.stops.lastIndex

    /** A saved GeoNames ID survives a route reorder. Both polar endpoints are excluded. */
    fun find(id: String?): Int? = if (id == null) null else cities.firstOrNull { route.stops[it].id == id }

    /** Web closestArrival with a hand-picked point. Keep the first stop on a distance tie. */
    internal fun nearestCity(point: GeoPoint): Int =
        cities.minBy { point.distanceTo(route.stops[it].location) }

    /** Resolve once per season and TV zone. Ties retain the earlier stop in route order. */
    fun suggest(zone: ZoneId, departure: Instant): Int {
        val midnight = LocalDate.of(departure.atZone(zone).year, 12, 25).atStartOfDay(zone)
        val target = Duration.between(departure, midnight.toInstant()).toMillis()
        fun arrivalDelta(index: Int) = abs(route.stops[index].arrival - target)

        val name = aliases[zone.id] ?: zone.id
        val local = cities.filter { route.stops[it].zone == name }
        if (local.isNotEmpty()) {
            val key = cityKey(name.substringAfterLast('/'))
            for (index in local) {
                val city = cityKey(route.stops[index].city.substringBefore(" ("))
                if (city == key || city == key + "city") return index
            }
            return local.minBy(::arrivalDelta)
        }

        // A fixed offset or an unrepresented zone cannot identify a city. Use Christmas
        // rules for the trip year, even when the TV is currently on summer time.
        val known = ZoneId.getAvailableZoneIds()
        val offsets = mutableMapOf<String, Int>()
        fun offsetDelta(index: Int): Int {
            val id = route.stops[index].zone
            return offsets.getOrPut(id) {
                val supported = id.takeIf { it in known }
                    ?: aliases.entries.firstOrNull { it.value == id && it.key in known }?.key
                    ?: return@getOrPut Int.MAX_VALUE
                val offset = ZoneId.of(supported).rules.getOffset(midnight.toInstant())
                abs(offset.totalSeconds - midnight.offset.totalSeconds)
            }
        }
        return cities.minWith(compareBy<Int> { offsetDelta(it) }.thenBy { arrivalDelta(it) })
    }

    fun at(index: Int, elapsedMs: Long, frame: JourneyFrame): HomeArrival {
        require(index in cities) { "Expected a city on the current route" }
        val stop = route.stops[index]
        // Clamp before subtraction to saturate even for extreme pre-departure seeks.
        val remaining = stop.arrival - elapsedMs.coerceIn(stop.arrival - Long.MAX_VALUE, stop.arrival)
        val phase = when {
            elapsedMs >= stop.departure -> HomePhase.VISITED
            elapsedMs >= stop.arrival -> HomePhase.HERE
            remaining <= 30 * 60_000L -> HomePhase.NEARBY
            else -> HomePhase.UPCOMING
        }
        return HomeArrival(frame.position.distanceTo(stop.location), remaining, phase)
    }

    private companion object {
        // Android TV 11 may expose older IANA spellings in either direction.
        val aliases = mapOf(
            "Europe/Kiev" to "Europe/Kyiv",
            "America/Godthab" to "America/Nuuk",
            "Asia/Calcutta" to "Asia/Kolkata",
            "Asia/Katmandu" to "Asia/Kathmandu",
            "Asia/Saigon" to "Asia/Ho_Chi_Minh",
            "America/Buenos_Aires" to "America/Argentina/Buenos_Aires",
            "US/Eastern" to "America/New_York"
        )

        fun cityKey(name: String) = Normalizer.normalize(name, Normalizer.Form.NFD)
            .filter { it.isLetterOrDigit() }.lowercase(Locale.ROOT)
    }
}
