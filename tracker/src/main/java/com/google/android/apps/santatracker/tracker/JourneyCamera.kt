/*
 * Copyright 2019. Google LLC
 * Copyright 2020 Google LLC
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
 * TV adaptation of Android's FollowSantaAnimator and CurrentPathAnimation
 * with the extra stop zoom from the Web modvil tracker. No Maps SDK.
 */
package com.google.android.apps.santatracker.tracker

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log2
import kotlin.math.roundToInt

/** Route time controls the shot. Monotonic time only smooths the view between draws. */
internal class JourneyCamera(private val route: SantaRoute) {
    private val flight = JourneyFlight(route)
    private var previous: JourneyProjection? = null
    private var arrivalShot: JourneyProjection? = null
    private var lastDraw = 0L
    private var currentZoom = 0.0
    private var wasExploring = false
    var level: Int = 0
        private set
    var overview = false
        private set

    private var villageStop: Int? = null
    private var villagePin: JourneyProjection? = null
    private var villageView: JourneyProjection? = null
    private var villagePan: JourneyReturn? = null

    /** A quick second press starts at the frame currently on screen. Only the return
     * glides in free exploration. Panning or zooming must match hit testing immediately. */
    fun villageFrame(journey: JourneyFrame, selected: Int?, zoom: Int, motion: Boolean,
                     timeMs: Long, explorer: GeoPoint? = null): JourneyProjection {
        if (journey.stopIndex == 0) {
            // A rewind must not carry a previous zoom, pin or pan into the static overview.
            previous = null
            villageStop = null
            villagePin = null
            villagePan = null
            val pole = frame(journey, null, 0, false, false, timeMs, compact = true)
                .forVillage(journey.position)
            villageView = pole
            return pole
        }
        if (explorer != null) {
            villagePan = null
            // Same point and scale as Fullscreen, shifted up to clear the village stats.
            val free = frame(journey, null, zoom, false, motion, timeMs, explorer)
            val view = free.copy(lat = free.lat - 110.0 / free.scale)
            villageView = view
            return view
        }
        val leavingExplorer = wasExploring
        val live = frame(journey, null, zoom, false, motion, timeMs, compact = true)
            .forVillage(journey.position)
        if (leavingExplorer || selected != villageStop) {
            villageStop = selected
            villagePin = selected?.let {
                val city = route.mapPoints[it]
                val scale = JourneyProjection.scaleFor(2.0, true)
                // At every latitude the pin tip lands at y=330 (250 after the village crop).
                JourneyProjection(city.lng, city.lat - 110.0 / scale, scale, 800f)
            }
            villagePan = if (motion && villageView != null)
                JourneyReturn(if (selected == null) 800L else 320L) else null
        }
        if (!motion) villagePan = null
        val target = villagePin ?: live
        val view = villagePan?.frame(villageView, target, timeMs) ?: target
        if (villagePan?.finished == true) villagePan = null
        villageView = view
        if (view !== live) level = log2(view.scale * 360.0 / 1024.0).roundToInt().coerceIn(0, 4)
        return view
    }

    fun frame(frame: JourneyFrame, selected: Int?, zoom: Int, panel: Boolean,
              automatic: Boolean, timeMs: Long, explorer: GeoPoint? = null,
              returning: JourneyReturn? = null, dynamic: Boolean = false, bearing: Float = 0f,
              journal: Boolean = false, homecoming: Float = 1f, compact: Boolean = false): JourneyProjection {
        val following = automatic && selected == null && explorer == null && frame.stopIndex != 0 && !frame.finished
        flight.update(frame, dynamic && following && returning == null && bearing == 0f, timeMs)
        overview = frame.finished && selected == null && explorer == null && !journal
        if (overview) {
            // Hold the original shot throughout the pullback. Reopening the trip, or
            // leaving an inspection, goes straight to the same static overview.
            previous = null
            val view = if (homecoming >= 1f) JourneyProjection.WORLD else {
                val start = arrivalShot ?: JourneyProjection.follow(frame.position, zoom, panel)
                start.homecoming(frame.position, homecoming)
            }
            level = log2(view.scale * 360.0 / 1024.0).roundToInt().coerceIn(0, 4)
            return view
        }
        arrivalShot = null
        if (explorer != null) {
            wasExploring = true
            level = zoom.coerceIn(0, 4)
            currentZoom = level.toDouble()
            val view = JourneyProjection.explore(explorer, level)
            previous = view
            lastDraw = timeMs
            return view
        }
        val focus = selected?.let { route.mapPoints[it] } ?: frame.position
        val base = zoom.coerceIn(0, 4).toDouble()
        // The preflight map opens on the world. The D-pad still controls all five levels.
        val target = route.mapPoints[frame.stopIndex]
        var goal = base
        var lookAhead = 0.0
        if (following) {
            val close = (base + 1.0).coerceAtMost(4.0)
            when {
                frame.visiting -> goal = close
                else -> {
                    val duration = route.stops[frame.stopIndex].arrival - route.stops[frame.stopIndex - 1].departure
                    // Compress both windows proportionally for legs shorter than 25 seconds.
                    val factor = minOf(1.0, duration / 25_000.0)
                    val elapsed = duration - frame.remainingMs
                    val departure = 1.0 - ease((elapsed / factor - 6_000.0) / 4_000.0)
                    val approach = ease(1.0 - frame.remainingMs / (15_000.0 * factor))

                    // Fit the two points in the space left by the HUD. Use the short
                    // longitude interval, e.g. between Tonga and Fiji.
                    val dx = abs(longitudeNear(target.lng, focus.lng) - focus.lng)
                    val dy = abs(target.lat - focus.lat)
                    // Above the compact bar only 300 vertical units remain between
                    // the lowest safe sleigh position and the header on the polar leg.
                    val verticalSpan = if (compact) 295.0 else 400.0
                    val span = maxOf(dx / 320.0, dy / verticalSpan)
                    val fit = if (span == 0.0) 4.0 else log2(360.0 / (1024.0 * span)).coerceIn(0.0, 4.0)
                    val wide = minOf((base - 1.0).coerceAtLeast(0.0), fit)
                    goal = base + (wide - base) * departure + (close - base) * approach
                    lookAhead = 0.5 * (departure + approach)
                }
            }
            goal = (goal + flight.zoomOffset).coerceIn(0.0, 4.0)
            lookAhead += flight.lookAhead
        }

        val dt = timeMs - lastDraw
        // Ease out of the previous visit, or back to automatic mode after browsing.
        // Do not play catch-up after sleep or a long modal dialog.
        val response = if (following) 400.0 else 110.0
        // Ease the live camera independently from the returning shot. With animations
        // disabled, leaving the explorer immediately restores the normal map projection.
        val prior = when {
            returning != null -> returning.target
            wasExploring -> null
            else -> previous
        }
        wasExploring = false
        val lag = if (prior == null || dt !in 0L..500L) 0.0 else exp(-dt / response)
        currentZoom = goal + (currentZoom - goal) * lag
        val live = JourneyProjection.follow(focus, currentZoom, panel, prior, dt,
            if (following) target else null, lookAhead, compact)
        val view = returning?.frame(previous, live, timeMs) ?: live
        val displayed = if (view === live) currentZoom else log2(view.scale * 360.0 / 1024.0)
        level = displayed.roundToInt().coerceIn(0, 4)
        previous = view
        lastDraw = timeMs
        // Keep the underlying view level for easing, map exploration and the return glide.
        val angle = if (bearing != 0f && !frame.finished) bearing else flight.bearing
        val shot = view.orbit(frame.position, angle, flight.tilt)
        if (!frame.finished && frame.stopIndex == route.stops.lastIndex && selected == null &&
            returning == null && frame.remainingMs <= 15_000L) arrivalShot = shot
        return shot
    }

    private fun ease(value: Double): Double {
        val t = value.coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }
}
