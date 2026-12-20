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
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.abs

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
    private val paths = Array(TRAIL_LENGTH + 1) { LegPath() }
    private var camera: JourneyProjection? = null
    private var lastDraw = 0L
    private val focus = PointF()

    /** Read-only logical coordinates of the focused marker until the next draw. */
    fun focusPoint(): PointF = focus
    fun calloutX(): Float = labels.calloutX

    fun draw(
        c: Canvas, frame: JourneyFrame, selectedIndex: Int?, zoom: Int,
        panelVisible: Boolean, timeMs: Long, home: Int? = null
    ) {
        val target = selectedIndex?.let { route.mapPoints[it] } ?: frame.position
        val view = JourneyProjection.follow(target, zoom, panelVisible, camera, timeMs - lastDraw)
        camera = view
        lastDraw = timeMs
        focus.set(view.x(target.lng), view.y(target.lat))
        c.drawRect(0f, 0f, 1600f, 900f, sea)
        atlas.draw(c, view)
        drawRoute(c, view, frame)
        pins.layout(view, zoom, frame.visitedThrough, selectedIndex, frame.stopIndex == route.stops.lastIndex)
        val x = view.x(frame.position.lng)
        val y = view.y(frame.position.lat)
        var santaX = x
        if (selectedIndex != null && abs(x - focus.x) < 100f && abs(y - focus.y) < 108f) {
            // Separate coincident artwork but retain the geographic anchor.
            santaX = focus.x + if (x >= focus.x) 124f else -124f
        }
        val badge = home?.let { route.mapPoints[it] }?.let {
            if (marker.place(view.x(it.lng), view.y(it.lat), panelVisible, focus.x, focus.y, santaX, y))
                marker else null
        }
        labels.draw(c, view, zoom, panelVisible, frame, selectedIndex, pins, home, badge)
        pins.draw { index, px, py, scale -> art.drawPin(c, px, py, false, index == 0, scale) }
        if (badge != null) house.pin(c, badge.anchorX, badge.anchorY, badge.x, badge.y)
        if (santaX != x) c.drawLine(x, y, santaX, y, tether)
        if (santaX in -180f..1780f && y in -180f..1080f) {
            art.drawSanta(c, santaX, y, frame.heading, frame.visiting, timeMs)
        } else {
            art.pause()
        }
        if (selectedIndex != null) art.drawPin(c, focus.x, focus.y, true, selectedIndex == 0, 1f)
    }

    private fun drawRoute(c: Canvas, view: JourneyProjection, frame: JourneyFrame) {
        frame.forEachTrailLeg { end, _, active ->
            paths[end % paths.size].update(route, end, if (active) frame else null)
        }
        line.strokeWidth = 2f / view.scale
        for (wrap in -1..1) {
            val origin = view.x(0.0) + wrap * 360f * view.scale
            // An unrolled leg can extend beyond ±180°. Keep the adjacent world copy.
            if (origin + 360 * view.scale < 0 || origin - 360 * view.scale > 1600) continue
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
