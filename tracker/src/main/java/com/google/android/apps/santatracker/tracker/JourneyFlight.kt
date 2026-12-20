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
 * TV adaptation of MoveAroundSanta and AtLocation. Replace random Google Maps
 * camera updates with a repeatable sequence sampled from the offline route.
 */
package com.google.android.apps.santatracker.tracker

/** Reuse one sample per camera. Angles are in degrees and zoom is relative to classic mode. */
internal class JourneyFlight(private val route: SantaRoute) {
    var bearing = 0f
        private set
    var tilt = 0f
        private set
    var zoomOffset = 0.0
        private set
    var lookAhead = 0.0
        private set

    private var interrupted = false
    private var resumedAt: Long? = null

    fun update(frame: JourneyFrame, enabled: Boolean, uptimeMs: Long) {
        bearing = 0f
        tilt = 0f
        zoomOffset = 0.0
        lookAhead = 0.0
        if (!enabled || frame.stopIndex == 0 || frame.finished) {
            interrupted = true
            return
        }
        // Ease into the current shot after an inspection or manual whirl. Never queue old shots.
        if (interrupted) {
            resumedAt = uptimeMs
            interrupted = false
        }
        val entry = resumedAt?.let { ease((uptimeMs - it) / 2_000.0) } ?: 1.0
        val index = frame.stopIndex
        val stop = route.stops[index]
        // Every city gets a landing shot, regardless of the length of the incoming leg.
        if (frame.visiting) {
            // Two-second landing, then a quiet close-up until the last five seconds.
            val elapsed = stop.departure - stop.arrival - frame.remainingMs
            val weight = entry * ease(elapsed / 2_000.0) * ease(frame.remainingMs / 5_000.0)
            bearing = (angles[index % angles.size] * .7 * weight).toFloat()
            tilt = (35.0 * weight).toFloat()
            zoomOffset = .45 * weight
            return
        }

        // Only a cruise needs a full minute to fit its pan between departure and approach.
        val duration = stop.arrival - route.stops[index - 1].departure
        if (duration < MIN_FLIGHT_MS) return

        // Leave the opening overview and the entire approach to the classic camera.
        val elapsed = duration - frame.remainingMs - 10_000L
        val remaining = frame.remainingMs - 15_000L
        if (elapsed <= 0L || remaining <= 0L) return

        // Start another change only if all 35 seconds of its sequence fit before approach.
        val cycle = minOf(elapsed / CYCLE_MS, (duration - MIN_FLIGHT_MS) / CYCLE_MS)
        val time = elapsed - cycle * CYCLE_MS
        val step = (index + cycle.toInt()) % angles.size
        val previous = (step + angles.size - 1) % angles.size
        val pan = ease(time / 10_000.0)
        val weight = entry * ease(remaining / 10_000.0)
        fun blend(values: DoubleArray): Double {
            val start = if (cycle == 0L) 0.0 else values[previous]
            return (start + (values[step] - start) * pan) * weight
        }
        bearing = blend(angles).toFloat()
        tilt = blend(tilts).toFloat()
        zoomOffset = blend(zooms)
        // Frame a point slightly ahead of Santa, then bring him back to center in five
        // seconds. A three-second lead keeps the camera moving forward during catch-up.
        lookAhead = 3_000.0 / frame.remainingMs * pan * ease((15_000L - time) / 5_000.0) * weight
    }

    private fun ease(value: Double): Double {
        val t = value.coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    private companion object {
        const val MIN_FLIGHT_MS = 60_000L
        const val CYCLE_MS = 40_000L
        // Restrict changes of direction for a TV viewed from across the room.
        val angles = doubleArrayOf(55.0, -36.0, -62.0, 39.0)
        val tilts = doubleArrayOf(30.0, 23.0, 33.0, 25.0)
        val zooms = doubleArrayOf(.42, .22, .54, .31)
    }
}
