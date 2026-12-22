/*
 * Copyright 2019. Google LLC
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
 * Adapted from Google Santa Tracker Android's TrackerMapFragment. Keep the
 * follow camera and draw the offline route and visited pins on a native TV canvas.
 */
package com.google.android.apps.santatracker.tracker

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.abs

/** In the village the map is cropped by 80 units at the top. Keep the whole sleigh
 * between the title and the cards, even when the camera looks ahead to the pole.
 * Adjust latitude for this draw only so paths, pins and labels stay registered. */
internal fun JourneyProjection.forVillage(santa: GeoPoint): JourneyProjection {
    val anchor = y(santa)
    val shift = anchor.coerceIn(295f, 390f) - anchor
    return if (shift == 0f) this else copy(lat = lat + shift / scale)
}

// Map coordinates include the 80-unit crop. Allow room for the full text or gift
// around each anchor, including beside the village arrow and the tilted postcard.
internal fun underVillageControls(x: Float, y: Float, halfWidth: Float, selecting: Boolean = false): Boolean =
    y < 237f || y > 696f || (y > 465f && x + halfWidth > 200f && x - halfWidth < 1368f) ||
        (selecting && y > 380f && x + halfWidth > 400f && x - halfWidth < 1200f)

/** The host draws the localized callout and remote controls after the map. */
class JourneyMap(
    context: Context, private val route: SantaRoute, private val art: SantaArt,
    locale: Locale, font: Typeface
) {
    private val atlas = JourneyAtlas(context.assets)
    private val labels = JourneyLabels(route, locale, font, atlas)
    private val pins = JourneyPins(route.mapPoints)
    private val house = JourneyHouse()
    private val marker = HomeMarker()
    private val sea = Paint().apply { color = 0xff8ee0dd.toInt() }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xff22a528.toInt()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val tether = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xe6ffffff.toInt()
        strokeWidth = 3f
    }
    private val villageRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = JourneyHouse.PURPLE }
    private val paths = Array(TRAIL_LENGTH + 1) { LegPath() }
    private val camera = JourneyCamera(route)
    private val parcels = JourneyPresents(route)
    private val destination = NextMarker()
    val level get() = camera.level
    private val focus = PointF()
    private val ground = Matrix()
    private val groundValues = FloatArray(9)
    private val location by lazy { HomeMapLayer(house) }

    /** Release the large detail page and invalidate any pending render. */
    fun releaseDetail() = atlas.releaseDetail()

    /** Read-only logical coordinates of the focused marker until the next draw. */
    fun focusPoint(): PointF = focus
    fun calloutX(): Float = labels.calloutX

    /** Draw a clock-independent map. Redraw while the atlas is preparing a sharper page. */
    fun drawLocation(c: Canvas, selection: HomeMapSelection, actionsOpen: Boolean): Boolean {
        val view = JourneyProjection.explore(selection.center, selection.zoom)
        val nearest = route.mapPoints[selection.nearest]
        val target = HomeMapTarget(view.x(nearest), view.y(nearest), actionsOpen)
        c.drawRect(0f, 0f, 1600f, 900f, sea)
        c.save()
        // The explorer's logical center is (800, 440). Center the picker on the TV.
        c.translate(0f, 10f)
        val loading = atlas.draw(c, view)
        pins.layout(view, selection.zoom, route.stops.lastIndex - 1, selection.nearest)
        location.drawPoints(c, pins, target)
        labels.drawLocation(c, view, selection, pins, target)
        location.drawCursor(c, target)
        c.restore()
        return loading
    }

    /** [homecoming] runs from 0 to 1 after the final approach. A review starts at 1. */
    fun draw(
        c: Canvas, frame: JourneyFrame, selectedIndex: Int?, zoom: Int,
        panelVisible: Boolean, timeMs: Long, home: Int? = null,
        automatic: Boolean = true, presents: Boolean = true, showPole: Boolean = true,
        journal: Boolean = false, explorer: GeoPoint? = null, returning: JourneyReturn? = null,
        bearing: Float = 0f, dynamic: Boolean = false, homecoming: Float = 1f, compact: Boolean = false,
        villagePreview: Boolean = false
    ) {
        // The selected pin stays at its true position under the freely moving reticle.
        val target = selectedIndex?.let { route.mapPoints[it] } ?: explorer ?: frame.position
        val view = if (villagePreview) camera.villageFrame(frame, selectedIndex, zoom, automatic, timeMs, explorer)
            else camera.frame(frame, selectedIndex, zoom, panelVisible, automatic, timeMs, explorer, returning,
                dynamic, bearing, journal, homecoming, compact)
        focus.set(view.x(target), view.y(target))
        c.drawRect(0f, 0f, 1600f, 900f, sea)
        // Turn and tilt the geography only. Project anchors through the same transform below,
        // keeping text, badges and sprites upright with screen-space collision bounds.
        if (view.transformed || camera.overview) c.save()
        if (view.transformed) {
            view.groundMatrix(groundValues)
            ground.setValues(groundValues)
            c.translate(view.pivotX, view.pivotY)
            c.concat(ground)
            c.translate(-view.pivotX, -view.pivotY)
        }
        if (camera.overview) {
            // The final map shows a single world. Crop the atlas copies at the
            // same meridians where the projection wraps the visited pins.
            val half = 180f * view.scale
            c.clipRect(view.anchorX - half, view.top, view.anchorX + half, view.bottom)
        }
        atlas.draw(c, view)
        val waiting = frame.stopIndex == 0
        if (!waiting && !frame.finished) drawRoute(c, view, frame)
        if (view.transformed || camera.overview) c.restore()
        val flyingHome = frame.stopIndex == route.stops.lastIndex
        // Keep the next pin at its hit-test coordinate in free view and during the flight
        // back. Only follow mode may move it aside and draw a line to the destination.
        val inFlight = !frame.visiting && !frame.finished
        val fixedNext = inFlight && (explorer != null || returning != null)
        val through = if (fixedNext && !flyingHome) frame.stopIndex else frame.visitedThrough
        pins.layout(view, level, through, selectedIndex, flyingHome)
        val x = view.x(frame.position)
        val y = view.y(frame.position)
        var santaX = x
        if (!frame.finished && selectedIndex != null && abs(x - focus.x) < 100f && abs(y - focus.y) < 108f) {
            // Separate coincident artwork but retain the geographic anchor.
            santaX = focus.x + if (x >= focus.x) 124f else -124f
        }
        val badge = home?.let { route.mapPoints[it] }?.let {
            if (marker.place(view.x(it), view.y(it), panelVisible, focus.x, focus.y, santaX, y,
                    waiting, camera.overview, compact))
                marker else null
        }
        if (waiting) {
            // Only the ice floe and the optional personal location belong on the preflight map.
            art.pause()
            labels.draw(c, view, level, panelVisible, frame, null, pins, home, badge, null,
                villagePreview = villagePreview)
            if (showPole) art.drawPin(c, focus.x, focus.y, selected = true, home = true, scale = 1f)
            if (badge != null) house.pin(c, badge.anchorX, badge.anchorY, badge.x, badge.y)
            return
        }
        val next = if (inFlight && !fixedNext && selectedIndex == null) {
            val point = route.mapPoints[frame.stopIndex]
            if (destination.place(view.x(point), view.y(point), flyingHome, santaX, y,
                    panelVisible, home != null, badge, compact)) destination else null
        } else null
        if (presents && selectedIndex == null && !frame.finished && !journal &&
            explorer == null && returning == null) {
            // Use the same route instant as the sleigh, even after a seek or a sleep.
            val stop = route.stops[frame.stopIndex]
            val elapsed = (if (frame.visiting) stop.departure else stop.arrival) - frame.remainingMs
            art.drawPresents(c, parcels, elapsed, level, view)
        }
        labels.draw(c, view, level, panelVisible, frame, selectedIndex, pins, home, badge, next,
            journal, exploring = explorer != null, compact = compact, villagePreview = villagePreview)
        pins.draw pin@{ index, px, py, scale ->
            if (villagePreview && underVillageControls(px, py, 22f * scale, selectedIndex != null)) return@pin
            // The village focus ring is wider than the gift reserved by JourneyPins.
            if (villagePreview && explorer == null && selectedIndex != null &&
                abs(px - focus.x) < 55f && abs(py - focus.y) < 62f) return@pin
            val covered = if (index == 0) next?.pole == true else next?.overlaps(px, py, scale) == true
            if (fixedNext && index == (if (flyingHome) 0 else frame.stopIndex)) {
                art.drawNext(c, px, py, flyingHome)
            } else if (!covered) art.drawPin(c, px, py, false, index == 0, scale)
        }
        if (next != null) {
            if (next.x != next.anchorX || next.y != next.anchorY) {
                c.drawLine(next.anchorX, next.anchorY, next.x, next.y, tether)
            }
            art.drawNext(c, next.x, next.y, next.pole)
        }
        if (badge != null) house.pin(c, badge.anchorX, badge.anchorY, badge.x, badge.y)
        if (santaX != x) c.drawLine(x, y, santaX, y, tether)
        if (frame.finished) {
            art.pause()
            if (camera.overview && homecoming < 1f / 3f) {
                // Settle the flying sleigh on the ice during the first second.
                // Fade the layered artwork together, without starting a chimney.
                val t = (homecoming * 3f).coerceIn(0f, 1f)
                val fade = 1f - t * t * (3f - 2f * t)
                val scale = .5f + .5f * fade
                c.saveLayerAlpha(x - 90f, y - 100f, x + 90f, y + 160f, (255f * fade).toInt())
                c.scale(scale, scale, x, y)
                art.drawSanta(c, x, y, frame.heading, false, timeMs, view.bearing)
                c.restore()
            }
        } else if (santaX in -180f..1780f && y in -180f..1080f) {
            art.drawSanta(c, santaX, y, frame.heading, frame.visiting, timeMs, view.bearing)
        } else {
            art.pause()
        }
        // The journal and explorer can focus the flight target before it has been visited.
        if (selectedIndex != null) {
            if (villagePreview && explorer == null) {
                // Keep the original marker on top of nearby gifts and the sleigh tether.
                c.drawCircle(focus.x, focus.y - 23f, 39f, villageRing)
                c.drawCircle(focus.x, focus.y - 23f, 34f, tether)
            }
            if (selectedIndex > frame.visitedThrough) art.drawNext(c, focus.x, focus.y, false)
            else art.drawPin(c, focus.x, focus.y, true, selectedIndex == 0 || selectedIndex == route.stops.lastIndex, 1f)
        }
    }

    private fun drawRoute(c: Canvas, view: JourneyProjection, frame: JourneyFrame) {
        frame.forEachTrailLeg { end, _, active ->
            paths[end % paths.size].update(route, end, if (active) frame else null)
        }
        line.strokeWidth = 2f / view.scale
        view.forEachTrailOrigin { origin ->
            c.save()
            c.translate(origin, view.y(0.0))
            c.scale(view.scale, view.scale)
            frame.forEachTrailLeg { end, alpha, _ ->
                line.alpha = alpha
                c.drawPath(paths[end % paths.size].path, line)
            }
            c.restore()
        }
    }

    /** Reuse a ring of 20 completed paths and one in progress, even after a seek. */
    private class LegPath {
        val path = Path()
        private var arc: JourneyArc? = null
        private var complete = false

        fun update(route: SantaRoute, end: Int, active: JourneyFrame?) {
            val cached = arc
            if (cached?.end == end && active == null && complete) return
            val leg = if (cached?.end == end) cached else JourneyArc(route, end).also { arc = it }
            complete = active == null
            path.rewind()
            path.moveTo(leg.from.lng.toFloat(), -leg.from.lat.toFloat())
            leg.lineTo(active) { x, y -> path.lineTo(x, y) }
        }
    }
}
