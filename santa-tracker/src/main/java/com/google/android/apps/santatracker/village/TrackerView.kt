// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.*
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

/** Coordinates, map camera, controls and focus ring all use the same TV-safe logical surface. */
@android.annotation.SuppressLint("ViewConstructor") // Created by TrackerActivity with a route, never inflated.
internal class TrackerView(
    activity: VillageScreen,
    private val route: SantaRoute,
    private val controls: JourneyControls,
    private val mail: JourneyMailbox,
    private val departure: Instant,
    private val forecast: JourneyForecast
) : View(activity) {
    private val ui = activity.ui
    private val art = SantaArt(context)
    private val sans = resources.getFont(R.font.sans)
    private val map = JourneyMap(context, route, art, ui.locale, sans)
    val zoomLevel get() = map.level
    private val bold = Typeface.create(sans, 720, false)
    private val script = resources.getFont(R.font.lobster)
    private val dashboard = JourneyDashboard(context, sans)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val number = NumberFormat.getIntegerInstance(ui.locale)
    private var tvZone = ZoneId.systemDefault()
    private val arrivalTime = DateTimeFormatter.ofPattern("HH:mm:ss", ui.locale)
    private val localDate = DateTimeFormatter.ofPattern("dd MMM  ·  HH:mm", ui.locale)
    private val navy = 0xff103959.toInt()
    private val red = 0xffe72948.toInt()
    private val teal = 0xff00785a.toInt()
    val places = JourneyPlaces(ui.locale, ui["journey_pole"], ui["journey_local"])
    private val homeCard = HomeCard(ui, sans)
    var homeIndex: Int? = null
        private set
    private val mailbox = TrackerMailbox(activity, route, mail, places, departure)
    private val destinations = route.stops.size - 2
    private var placeClock = ""
    private var frame: JourneyFrame? = null
    private var details: DashboardData? = null
    private var lastUpdate = -1L
    private var lastSelection: Int? = null
    private var lastPanel = true
    private var muted = false
    private var date = ""
    private var mapDescription = ""
    private val hints = arrayOf("← →" to ui["journey_places"], "↑ ↓" to ui["box_zoom"],
        "OK" to ui["menu"], ui["back"] to ui["village"])

    init { isFocusable = true }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) art.pause()
        else {
            // The TV may have switched time zones while system settings were in front.
            val zone = ZoneId.systemDefault()
            if (zone != tvZone) {
                tvZone = zone
                selectHome(homeIndex)
            }
        }
    }

    override fun onDetachedFromWindow() {
        mailbox.close()
        art.pause()
        super.onDetachedFromWindow()
    }

    fun selectHome(index: Int?) {
        homeIndex = index
        if (index != null) {
            val stop = route.stops[index]
            homeCard.select(places.name(stop), departure.plusMillis(stop.arrival).atZone(tvZone),
                mail.picture(index) != null)
        }
        lastUpdate = -1L
    }

    fun display(next: JourneyFrame, soundOff: Boolean, elapsedMs: Long) {
        controls.reconcile(next)
        val time = SystemClock.uptimeMillis()
        mailbox.update(next, controls.selected != null, time)
        val previous = frame
        frame = next
        muted = soundOff
        if (previous == null || lastUpdate < 0 || time - lastUpdate >= 125 || lastSelection != controls.selected ||
            lastPanel != controls.panel || next.stopIndex != previous.stopIndex || next.visiting != previous.visiting) {
            lastSelection = controls.selected
            lastPanel = controls.panel
            lastUpdate = time
            // Use one time sample for the sleigh, arrival forecast and both clocks, even at 1000x.
            val now = departure.plusMillis(elapsedMs)
            val browsing = controls.selected != null
            val index = controls.selected ?: next.stopIndex
            val stop = route.stops[index]
            val live = ui[if (next.visiting) "tracker_current_stop" else "tracker_next_stop"]
            val heading = if (browsing) ui["journey_places"] else live
            val arrival = departure.plusMillis(stop.arrival)
            placeClock = places.clock(stop, if (browsing) arrival else now)
            val timer = if (browsing) arrivalTime.format(arrival.atZone(tvZone))
                else countdown(next.remainingMs).drop(1).joinToString(":")
            val label = when {
                browsing -> ui["tracker_arrival"] + "  ·  TV"
                next.visiting -> ui["tracker_departing_in"]
                else -> ui["tracker_arriving_in"]
            }
            val location = places.name(stop)
            val region = if (stop.region == "ZZ") ui["journey_label"]
                else places.country(stop) + "  ·  " + number.format(index) + "/" + number.format(destinations)
            val gifts = number.format(next.gifts)
            val last = if (browsing) next.stopIndex else (next.stopIndex - 1).coerceAtLeast(0)
            details = DashboardData(heading, location, region, label, timer,
                ui["journey_gifts"], gifts, ui["tracker_distance_travelled"],
                number.format(next.distanceKm.roundToLong()) + " km",
                if (browsing) live else ui["journey_previous"], places.name(route.stops[last]), browsing,
                // Avoid rapid illustration changes in the accelerated debug journey.
                if (JourneyTime.rate > 1) 3 else index % 4)
            date = localDate.format(now.atZone(tvZone))
            val hint = if (browsing && index != 0) "OK · " + ui["postcard_mailbox_label"] else ui["journey_hint"]
            mapDescription = "$heading · $location · $hint"
            homeIndex?.let {
                homeCard.update(forecast.at(it, elapsedMs, next))
                if (controls.panel) mapDescription += " · " + homeCard.description
            }
        }
        val text = if (mail.open) mailbox.description else mapDescription
        if (contentDescription != text) contentDescription = text
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val current = frame ?: return
        val data = details ?: return
        val time = SystemClock.uptimeMillis()
        val scale = minOf(width / VW.toFloat(), height / VH.toFloat())
        canvas.save()
        canvas.translate((width - VW * scale) / 2f, (height - VH * scale) / 2f)
        canvas.scale(scale, scale)
        canvas.clipRect(0, 0, VW, VH)
        val effects = JourneyTime.rate == 1 && ValueAnimator.areAnimatorsEnabled()
        map.draw(canvas, current, controls.selected, controls.zoom, controls.panel, time, homeIndex,
            automatic = effects && controls.autoFollowing, presents = effects && !mail.open)
        val anchor = map.focusPoint()
        val mark = if (data.browsing || current.visiting) data.city else "→  " + data.city
        val y = (anchor.y + 110f).coerceIn(173f, 740f)
        val x = map.calloutX()
        paint.typeface = bold
        paint.textSize = 26f
        val w = (paint.measureText(mark) + 52f).coerceIn(142f, 404f)
        pill(canvas, x, y, w, 53f, Color.WHITE)
        text(canvas, mark, x, y, 26f, w - 24f, if (data.browsing) teal else navy)
        if (controls.panel) dashboard.draw(canvas, data)
        if (!mail.open) {
            if (homeIndex != null && controls.panel) homeCard.draw(canvas)
            header(canvas)
            footer(canvas, data.browsing)
        }
        mailbox.draw(canvas, anchor, time)
        canvas.restore()
    }

    private fun header(c: Canvas) {
        // Lobster title above the map, with a dark outline for land and water contrast.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.strokeJoin = Paint.Join.ROUND
        text(c, ui["santatracker"], 800f, 73f, 42f, 530f, teal, script)
        paint.style = Paint.Style.FILL
        text(c, ui["santatracker"], 800f, 73f, 42f, 530f, Color.WHITE, script)
        pill(c, 272f, 74f, 424f, 61f, Color.WHITE)
        text(c, placeClock, 272f, 74f, 24f, 389f, navy)
        pill(c, 1328f, 74f, 424f, 61f, Color.WHITE)
        val speed = if (JourneyTime.rate > 1) " ×" + JourneyTime.rate else ""
        val stamp = if (JourneyTime.preview) "TEST  ·  " + date + speed else "TV  ·  " + date
        text(c, stamp, 1328f, 74f, 24f, 389f, if (JourneyTime.preview) teal else navy)
    }

    private fun footer(c: Canvas, browsing: Boolean) {
        pill(c, 800f, 816f, 1480f, 86f, Color.WHITE)
        for ((i, pair) in hints.withIndex()) {
            val x = 245f + i * 370f
            val key = pair.first
            val action = when {
                i == 2 && browsing && controls.selected != 0 -> ui["read"]
                i >= 2 && browsing -> ui["journey_follow"]
                i == 3 && controls.automatic && !controls.autoFollowing -> ui["journey_follow"]
                else -> pair.second
            }
            pill(c, x - 112f, 816f, 99f, 51f, if (i == 2) red else teal)
            text(c, key, x - 112f, 816f, 25f, 83f, Color.WHITE)
            text(c, action, x + 53f, 816f, 25f, 202f, navy)
        }
        for (i in 0..4) {
            paint.color = if (i <= zoomLevel) teal else 0xffbfd4d9.toInt()
            c.drawCircle(572f + i * 22f, 844f, 5f, paint)
        }
        if (!muted && JourneyTime.rate == 1) text(c, "♫", 1523f, 816f, 22f, 24f, teal)
    }

    private fun pill(c: Canvas, x: Float, y: Float, w: Float, h: Float, fill: Int) {
        val r = h / 2
        paint.color = 0x3213314b
        c.drawRoundRect(x-w/2, y-r+5, x+w/2, y+r+5, r, r, paint)
        paint.color = fill
        c.drawRoundRect(x-w/2, y-r, x+w/2, y+r, r, r, paint)
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, max: Float,
                     color: Int, font: Typeface = bold) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(s, max)
        c.drawText(s, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }
}
