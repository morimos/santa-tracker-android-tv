// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
// Label palette adapted from Google Santa Tracker Web, Copyright 2020 Google LLC.
package com.google.android.apps.santatracker.tracker

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.abs

internal fun calloutCenter(focusX: Float, focusY: Float, panel: Boolean, home: Boolean): Float {
    val aboveCard = focusY + 110f <= 480f
    val max = if (panel && home && !aboveCard) 984f else 1326f
    return focusX.coerceIn(if (panel) 705f else 274f, max)
}

/** Reserve the UI and moving artwork before laying out any text. Coordinates are in TV units. */
internal class LabelSpace {
    private var villagePreview = false
    private var villageSelection = false
    private val boxes = FloatArray(4 * 30)
    private var used = 0
    private var margin = 0f

    var calloutX = 0f
        private set

    fun reset(panel: Boolean, focusX: Float, focusY: Float, santaX: Float, santaY: Float,
              home: Boolean = false, badge: HomeMarker? = null, next: NextMarker? = null,
              waiting: Boolean = false, journal: Boolean = false, exploring: Boolean = false,
              compact: Boolean = false, villagePreview: Boolean = false, villageSelection: Boolean = false) {
        this.villagePreview = villagePreview
        this.villageSelection = villageSelection
        used = 0
        margin = when {
            !panel -> 60f
            exploring -> 550f
            else -> 508f
        }
        val card = home && panel && !journal && !exploring
        if (journal) {
            margin = 668f
            // The journal has taller controls than the dashboard.
            reserve(1112f, 799f, 444f, 58f)
        }
        if (waiting) reserve(1328f, 182f, 220f, 64f)
        if (compact) reserve(800f, 665f, 388f, 95f)
        if (card) reserve(1368f, 636f, 182f, 128f)
        if (badge != null) reserve(badge.x, badge.y, 32f, 32f)
        if (next != null) reserve(next.x, next.centerY, next.halfWidth, next.halfHeight)
        val y = (focusY + 110f).coerceIn(173f, if (journal) 710f else 740f)
        calloutX = if (journal) focusX.coerceIn(870f, 1326f)
            else calloutCenter(focusX, focusY, panel, home)
        if (exploring) reserve(800f, if (villagePreview) 330f else 440f, 84f, 92f)
        else reserve(calloutX, y, 208f, 38f)
        reserve(santaX, santaY + 30f, 90f, 118f)
        reserve(focusX, focusY, 62f, 60f)
    }

    fun reserve(x: Float, y: Float, w: Float, h: Float) {
        boxes[used++] = x - w
        boxes[used++] = y - h
        boxes[used++] = x + w
        boxes[used++] = y + h
    }

    fun place(x: Float, y: Float, width: Float, pins: JourneyPins): Boolean {
        val w = width * .5f + 6f
        val h = 16f
        if (used == boxes.size || x - w < margin || x + w > 1540f || y - h < 129f || y + h > 758f) return false
        if (villagePreview && underVillageControls(x, y, w, villageSelection)) return false
        var i = 0
        while (i < used) {
            if (x + w > boxes[i] && x - w < boxes[i + 2] && y + h > boxes[i + 1] && y - h < boxes[i + 3]) return false
            i += 4
        }
        if (pins.overlaps(x - w, y - h, x + w, y + h)) return false
        reserve(x, y, w + 23f, h + 13f)
        return true
    }
}

/** Draw text in screen space, independent of atlas resolution and date-line wrapping. */
internal class JourneyLabels(
    private val route: SantaRoute, private val locale: Locale, private val font: Typeface, private val atlas: JourneyAtlas
) {
    private class Label(val value: String, val width: Float)
    private fun brush(size: Float, weight: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(font, weight, false)
        textLocale = locale
        textAlign = Paint.Align.CENTER
        textSize = size
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 4f
    }
    private val country = brush(22f, 650)
    private val city = brush(20f, 520)
    private val countries = mutableMapOf<String, Label>()
    private val cities = route.stops.map { stop ->
        val text = if (locale.language == "de") stop.cityDe else stop.city
        Label(text, city.measureText(text))
    }
    // A stop's gift increment follows the population weight. Use it to prioritize
    // prominent localities without packaging a second city or population database.
    private val order = (1 until route.stops.lastIndex).sortedByDescending {
        route.stops[it].presents - route.stops[it - 1].presents
    }.toIntArray()
    private val space = LabelSpace()
    val calloutX get() = space.calloutX

    fun draw(c: Canvas, view: JourneyProjection, zoom: Int, panel: Boolean,
             frame: JourneyFrame, selected: Int?, pins: JourneyPins, home: Int?, badge: HomeMarker?,
             next: NextMarker?, journal: Boolean = false, exploring: Boolean = false,
             compact: Boolean = false, villagePreview: Boolean = false) {
        val focus = selected?.let { route.mapPoints[it] } ?: frame.position
        val x = view.x(focus)
        val y = view.y(focus)
        val sx = view.x(frame.position)
        val sy = view.y(frame.position)
        val displaced = selected != null && abs(sx - x) < 100f && abs(sy - y) < 108f
        val santaX = if (!displaced) sx else if (sx >= x) x + 124f else x - 124f
        val sidebar = if (exploring) selected != null && !villagePreview else panel
        space.reset(sidebar, x, y, santaX, sy, home != null, badge, next,
            waiting = frame.stopIndex == 0, journal = journal, exploring = exploring, compact = compact,
            villagePreview = villagePreview, villageSelection = villagePreview && selected != null)
        drawNames(c, view, zoom, selected, pins, home, frame.stopIndex, frame.visitedThrough)
    }

    /** Each visible city dot is eligible for a label regardless of the travel clock. */
    fun drawLocation(c: Canvas, view: JourneyProjection, selection: HomeMapSelection,
                     pins: JourneyPins, target: HomeMapTarget) {
        space.reset(true, target.x, target.y, target.x, target.houseY, exploring = true)
        if (target.actionsOpen) space.reserve(1322f, 425f, 242f, 280f)
        drawNames(c, view, selection.zoom, selection.nearest, pins, null, 0, route.stops.lastIndex - 1)
    }

    private fun drawNames(c: Canvas, view: JourneyProjection, zoom: Int, selected: Int?,
                          pins: JourneyPins, home: Int?, current: Int, through: Int) {
        val anchors = atlas.countries
        for (i in anchors.indices) {
            val a = anchors[i]
            val cx = view.x(a.center)
            val cy = view.y(a.center)
            if (cx !in 60f..1540f || cy !in 128f..758f || a.span * view.scale < 48f) continue
            val label = countries.getOrPut(a.code) {
                val name = Locale.Builder().setRegion(a.code).build().getDisplayCountry(locale)
                Label(name, country.measureText(name))
            }
            if (label.value == a.code || label.width > a.span * view.scale * 1.55f) continue
            if (space.place(cx, cy, label.width, pins)) write(c, country, label, cx, cy)
        }
        if (zoom < 2) return
        // Text is geographic context only. Gift pins and the trail remain exclusive to visited stops.
        var budget = if (zoom == 2) 7 else 14
        for (i in order) {
            if (i == selected || i == current || i == home) continue
            val point = route.mapPoints[i]
            val cx = view.x(point)
            val cy = view.y(point)
            if (cx !in 60f..1540f || cy !in 128f..758f) continue
            val label = cities[i]
            val visited = i <= through
            if (visited && !pins.isVisible(i)) continue
            val right = if (visited) cx + 24f + label.width / 2 else cx
            val left = cx - 24f - label.width / 2
            val tx = when {
                space.place(right, cy, label.width, pins) -> right
                visited && space.place(left, cy, label.width, pins) -> left
                else -> continue
            }
            write(c, city, label, tx, cy)
            if (--budget == 0) break
        }
    }

    private fun write(c: Canvas, paint: Paint, label: Label, x: Float, y: Float) {
        val baseline = y - (paint.ascent() + paint.descent()) / 2
        paint.style = Paint.Style.STROKE
        paint.color = 0xe6ffffff.toInt()
        c.drawText(label.value, x, baseline, paint)
        paint.style = Paint.Style.FILL
        paint.color = if (paint === country) 0xff535a57.toInt() else 0xff666666.toInt()
        c.drawText(label.value, x, baseline, paint)
    }
}
