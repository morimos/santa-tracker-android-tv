// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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

/** A city can be less than 30 minutes away before the sleigh has left the pole. */
internal fun JourneyForecast.forDisplay(city: Int, elapsedMs: Long, frame: JourneyFrame): HomeArrival {
    val arrival = at(city, elapsedMs, frame)
    return if (frame.stopIndex == 0 && arrival.phase == HomePhase.NEARBY)
        arrival.copy(phase = HomePhase.UPCOMING) else arrival
}

/** Coordinates, map camera, controls and focus ring all use the same TV-safe logical surface. */
@android.annotation.SuppressLint("ViewConstructor") // Created by TrackerActivity with a route, never inflated.
internal class TrackerView(
    activity: VillageScreen,
    private val route: SantaRoute,
    private val controls: JourneyControls,
    private val mail: JourneyMailbox,
    private val journal: JourneyJournal,
    private val facts: JourneyFacts,
    private val departure: Instant,
    private val forecast: JourneyForecast
) : View(activity) {
    private val ui = activity.ui
    private val art = SantaArt(context)
    private val sans = resources.getFont(R.font.sans)
    val map = JourneyMap(context, route, art, ui.locale, sans)
    val zoomLevel get() = map.level
    private val bold = Typeface.create(sans, 720, false)
    private val script = resources.getFont(R.font.lobster)
    private val dashboard = JourneyDashboard(context, sans)
    private val compactDashboard by lazy { CompactDashboard(context, sans) }
    private var compactCaption = ""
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
    val previewStop get() = mailbox.previewStop
    val factPanel = FactsPanel(context, ui)
    private val reviewPanel by lazy { ReviewPanel(activity, route, mail, departure) }
    private var review: JourneyReview? = null
    private var automaticEnding = false
    private var landingProgress = 1f
    private val journalPanel by lazy { JournalPanel(context, ui, route, places, mail, departure) }
    private var recent = emptyList<JournalEntry>()
    private var recentDescription = ""
    private val explorePanel by lazy { ExplorePanel(activity, route, places, departure) }
    private var center: GeoPoint? = null
    private var targets = emptyList<Int>()
    private var sample = departure
    private val exploreKeys = arrayOf("←↑↓→", "OK", ui["menu"], ui["back"])
    var returnToVillageMap = false
    private val launch = LaunchFinale(context, ui)
    private val clockBounds = RectF(1116f, 128f, 1540f, 236f)
    private val units = listOf("days", "hours", "minutes", "seconds").map {
        ui["countdown_$it"].uppercase(ui.locale)
    }
    private var digits = emptyList<String>()
    private var clockSecond = -1L
    private val destinations = route.stops.size - 2
    private var placeClock = ""
    private var frame: JourneyFrame? = null
    private var details: DashboardData? = null
    private var lastUpdate = -1L
    private var lastSelection: Int? = null
    private var lastJournalEntry: JournalEntry? = null
    private var liveStop = ""
    private var liveCountdown = ""
    private var lastMode = JourneyDataMode.DETAILED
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
        factPanel.close()
        mailbox.close()
        if (journal.open || recent.isNotEmpty()) journalPanel.close()
        art.pause()
        super.onDetachedFromWindow()
    }

    fun selectHome(index: Int?) {
        homeIndex = index
        journal.selectHome(index)
        if (index != null) {
            val stop = route.stops[index]
            homeCard.select(places.name(stop), departure.plusMillis(stop.arrival).atZone(tvZone),
                mail.picture(index) != null)
        }
        lastUpdate = -1L
    }

    fun display(next: JourneyFrame, soundOff: Boolean, elapsedMs: Long,
                point: GeoPoint?, nearby: List<Int>) {
        controls.reconcile(next)
        if (controls.returning != null && !ValueAnimator.areAnimatorsEnabled()) controls.cancelReturn()
        val moved = center != point || targets !== nearby
        center = point
        targets = nearby
        val time = SystemClock.uptimeMillis()
        val waiting = next.stopIndex == 0
        if (!waiting) mailbox.update(next, journal.open || facts.open || point != null ||
            controls.returning != null || controls.selected != null, time, facts.preview(time) != null)
        val cards = if (controls.chronicle && !journal.open && point == null && controls.returning == null)
            journal.recent(next) else emptyList()
        val second = if (waiting || controls.compact || controls.chronicle) (next.remainingMs - 1L) / 1000L else -1L
        val tick = second != clockSecond
        if (tick && waiting) digits = countdown(next.remainingMs)
        clockSecond = second
        val previous = frame
        frame = next
        muted = soundOff
        if (tick || moved || previous == null || lastUpdate < 0 || time - lastUpdate >= 125 || lastSelection != controls.selected ||
            lastMode != controls.dataMode || next.stopIndex != previous.stopIndex || next.visiting != previous.visiting ||
            lastJournalEntry != journal.entry || recent !== cards) {
            if (lastJournalEntry != null && !journal.open || recent.isNotEmpty() && cards.isEmpty()) {
                journalPanel.close()
            }
            if (recent !== cards) {
                recent = cards
                recentDescription = if (cards.isEmpty()) "" else " · " + ui["journey_chronicle"] +
                    " · " + cards.joinToString(" · ") { journalPanel.describe(it) }
            }
            lastJournalEntry = journal.entry
            lastSelection = controls.selected
            lastMode = controls.dataMode
            lastUpdate = time
            // Use one time sample for the sleigh, arrival forecast and both clocks, even at 1000x.
            val now = departure.plusMillis(elapsedMs)
            sample = now
            val browsing = !waiting && (journal.open || controls.selected != null)
            val index = when {
                waiting -> 0
                journal.open -> journal.selected
                else -> controls.selected ?: next.stopIndex
            }
            val stop = route.stops[index]
            val live = ui[if (next.visiting) "tracker_current_stop" else "tracker_next_stop"]
            val heading = if (browsing) ui["journey_places"] else live
            val arrival = departure.plusMillis(stop.arrival)
            val timer = when {
                waiting -> localDate.format(departure.atZone(tvZone))
                browsing -> arrivalTime.format(arrival.atZone(tvZone))
                else -> countdown(next.remainingMs).drop(1).joinToString(":")
            }
            val label = when {
                waiting -> ui["departure"] + "  ·  TV"
                browsing -> ui["tracker_arrival"] + "  ·  TV"
                next.visiting -> ui["tracker_departing_in"]
                else -> ui["tracker_arriving_in"]
            }
            placeClock = if (waiting && !controls.panel) "$label  ·  $timer"
                else places.clock(stop, if (browsing) arrival else now)
            val location = places.name(stop)
            val region = if (stop.region == "ZZ") ui["journey_label"]
                else places.country(stop) + "  ·  " + number.format(index) + "/" + number.format(destinations)
            val gifts = number.format(next.gifts)
            val other = when {
                waiting -> 1
                browsing -> next.stopIndex
                else -> next.stopIndex - 1
            }
            val otherLabel = when {
                waiting -> ui["tracker_next_stop"]
                browsing -> live
                else -> ui["journey_previous"]
            }
            details = DashboardData(heading, location, region, label, timer,
                ui["journey_gifts"], gifts, ui["tracker_distance_travelled"],
                number.format(next.distanceKm.roundToLong()) + " km",
                otherLabel, places.name(route.stops[other]), browsing,
                // Avoid rapid illustration changes in the accelerated debug journey.
                if (JourneyTime.rate > 1) 3 else index % 4)
            date = localDate.format(now.atZone(tvZone))
            val hint = when {
                waiting -> "$label · $timer · " + ui["countdown"] + " " +
                    digits.indices.joinToString(" ") { digits[it] + " " + units[it] } + " · " +
                    hints.drop(1).joinToString(" · ") { it.first + " " + it.second }
                browsing && index != 0 -> "OK · " + ui["postcard_mailbox_label"]
                else -> ui["journey_hint"]
            }
            mapDescription = "$heading · $location · $hint"
            if (previewStop != null) mapDescription += " · " + ui["journey_postcard_hold"]
            if (journal.open || point != null) {
                liveStop = live + "  ·  " + places.name(route.stops[next.stopIndex])
                val phase = ui[if (next.visiting) "tracker_departing_in" else "tracker_arriving_in"]
                liveCountdown = phase + "  " + countdown(next.remainingMs).drop(1).joinToString(":")
            }
            if (point != null) {
                val city = nearby.firstOrNull()?.let { route.stops[it] }
                mapDescription = ui["journey_explore"] + " · " +
                    (city?.let { places.name(it) + " · " + places.country(it) } ?: ui["move"]) +
                    " · OK · " + exploreAction()
            } else if (journal.open) {
                mapDescription = journalDescription()
            } else if (controls.panel) {
                mapDescription += recentDescription
                val home = homeIndex?.let { forecast.forDisplay(it, elapsedMs, next) }
                if (controls.compact) {
                    val estimate = ArrivalEstimate.format(home?.remainingMs,
                        ui["tracker_time_from_you_one"], ui["tracker_time_from_you_many"])
                    val data = requireNotNull(details)
                    compactCaption = estimate ?: data.distanceLabel + " · " + data.distance
                    mapDescription += " · " + compactCaption
                } else if (home != null) {
                    homeCard.update(home)
                    mapDescription += " · " + homeCard.description
                }
            }
        }
        val text = when {
            facts.open -> factDescription()
            controls.orbiting -> ui["journey_orbit"] + " · " + ui["journey_greeting"]
            !waiting && mail.open -> mailbox.description
            else -> mapDescription
        }
        if (contentDescription != text) contentDescription = text
        invalidate()
    }

    private fun journalDescription(): String {
        val item = requireNotNull(journal.entry)
        val heading = ui["journey_chronicle"] + " · " + journalPanel.describe(item)
        if (item.kind != JournalKind.CITY) return heading
        val city = route.stops[item.stop]
        val kind = when {
            journal.pending -> "tracker_next_stop"
            mail.picture(item.stop) != null -> "home_postcard"
            else -> "home_note"
        }
        return heading + " · " + places.country(city) + " · " +
            places.clock(city, departure.plusMillis(item.at)) + " · " + ui[kind]
    }

    private fun factDescription(): String {
        factPanel.prepare(facts)
        return factPanel.description
    }

    /** A finished season has no next flight, delivery preview or timed return to the sleigh. */
    fun displayReview(landing: JourneyFrame, state: JourneyReview, automatic: Boolean, progress: Float,
                      point: GeoPoint?, nearby: List<Int>, now: Instant) {
        if (lastJournalEntry != null && !journal.open || recent.isNotEmpty()) journalPanel.close()
        recent = emptyList()
        recentDescription = ""
        lastJournalEntry = journal.entry
        review = state
        frame = landing
        center = point
        targets = nearby
        sample = now
        automaticEnding = automatic
        landingProgress = progress
        mailbox.update(landing, true, SystemClock.uptimeMillis())
        val description = when {
            facts.open -> factDescription()
            mail.open -> mailbox.description
            journal.open -> {
                val city = route.stops[journal.selected]
                liveStop = if (city.region == "ZZ") places.name(city)
                    else places.name(city) + " · " + places.country(city)
                liveCountdown = ui["journey_review"]
                journalDescription()
            }
            point != null -> {
                liveStop = ui["journey_review"]
                liveCountdown = ui["journey_label"]
                val place = nearby.firstOrNull()?.let { places.name(route.stops[it]) } ?: ui["move"]
                ui["journey_explore"] + " · " + place + " · OK · " + exploreAction()
            }
            else -> reviewPanel.description(state.focus, automatic)
        }
        if (contentDescription != description) contentDescription = description
        invalidate()
    }

    private fun drawReview(c: Canvas, current: JourneyFrame, state: JourneyReview, time: Long) {
        val selected = if (journal.open) journal.selected else targets.firstOrNull()
        map.draw(c, current, selected, state.zoom, journal.open, time, homeIndex,
            automatic = false, presents = false, journal = journal.open, explorer = center,
            homecoming = landingProgress)
        when {
            facts.open -> factPanel.draw(c, facts, null)
            mail.open -> mailbox.draw(c, map.focusPoint(), time)
            journal.open -> {
                journalPanel.draw(c, journal, current, homeIndex)
                if (!journal.newsOpen) journalHints(c)
            }
            center != null -> {
                explorePanel.draw(c, targets, current, sample)
                explorerHints(c)
            }
            state.summary && landingProgress >= 1f -> reviewPanel.draw(c, state.focus, automaticEnding)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val current = frame ?: return
        val time = SystemClock.uptimeMillis()
        val scale = minOf(width / VW.toFloat(), height / VH.toFloat())
        canvas.save()
        canvas.translate((width - VW * scale) / 2f, (height - VH * scale) / 2f)
        canvas.scale(scale, scale)
        canvas.clipRect(0, 0, VW, VH)
        review?.let {
            drawReview(canvas, current, it, time)
            canvas.restore()
            return
        }
        val data = requireNotNull(details)
        val effects = JourneyTime.rate == 1 && ValueAnimator.areAnimatorsEnabled()
        val waiting = current.stopIndex == 0
        // The large ribbon would cut through the ice floe and its caption.
        val finale = waiting && current.remainingMs in 1L..LAUNCH_WINDOW_MS
        val focus = when {
            waiting -> null
            journal.open -> journal.selected
            center != null -> targets.firstOrNull()
            else -> controls.selected
        }
        val returning = controls.returning
        val compact = controls.compact && !journal.open
        val sidebar = center == null && (journal.open || (controls.panel && !compact))
        map.draw(canvas, current, focus, controls.zoom, sidebar, time, homeIndex,
            automatic = effects && controls.autoFollowing, presents = effects && !mail.open && !facts.open,
            showPole = !finale, journal = journal.open, explorer = center, returning = returning,
            bearing = if (effects) controls.bearing else 0f,
            dynamic = effects && controls.dynamicFollowing && hasWindowFocus() &&
                !mail.open && !journal.open && !facts.open, compact = compact)
        if (facts.open) {
            factPanel.draw(canvas, facts, null)
            canvas.restore()
            return
        }
        val anchor = map.focusPoint()
        if (!finale && center == null && returning == null) {
            val pending = journal.pending
            val mark = if (pending || (!data.browsing && !current.visiting)) "→  " + data.city else data.city
            val y = (anchor.y + 110f).coerceIn(173f, if (journal.open) 710f else 740f)
            val x = map.calloutX()
            paint.typeface = bold
            paint.textSize = 26f
            val w = (paint.measureText(mark) + 52f).coerceIn(142f, 404f)
            pill(canvas, x, y, w, 53f, Color.WHITE)
            text(canvas, mark, x, y, 26f, w - 24f, if (data.browsing) teal else navy)
        }
        if (center != null) {
            if (!mail.open) {
                explorePanel.draw(canvas, targets, current, sample)
                explorerHints(canvas)
            }
        } else if (journal.open) {
            if (!mail.open) {
                journalPanel.draw(canvas, journal, current, homeIndex)
                if (!journal.newsOpen) journalHints(canvas)
            }
        } else {
            // Until the camera is back, the sleigh can cross the dashboard's left margin.
            val showData = controls.panel && returning == null
            if (showData && compact) {
                compactDashboard.draw(canvas, data, compactCaption, current.remainingMs, time, effects,
                    accelerated = JourneyTime.rate > 1)
            } else if (showData && recent.isNotEmpty()) {
                dashboard.drawChronicle(canvas, data)
                journalPanel.drawRecent(canvas, recent, homeIndex, time, effects)
            } else if (showData) dashboard.draw(canvas, data)
            if (waiting || !mail.open) {
                if (homeIndex != null && showData && !compact) homeCard.draw(canvas)
                header(canvas)
                footer(canvas, data.browsing, waiting)
            }
        }
        if (waiting) {
            if (!launch.draw(canvas, current.remainingMs, clockBounds, effects)) compactClock(canvas)
        } else if (mail.open || (!journal.open && center == null && returning == null)) {
            mailbox.draw(canvas, anchor, time)
            facts.preview(time)?.let { factPanel.draw(canvas, facts, it) }
        }
        canvas.restore()
    }

    private fun exploreAction() = when {
        targets.isEmpty() -> ui["box_zoom"]
        targets.size > 1 -> ui["home_choose"]
        mail.delivered(targets.first()) -> ui["read"]
        else -> ui["tracker_arrival"]
    }

    private fun explorerHints(c: Canvas) {
        pill(c, 272f, 74f, 424f, 64f, teal)
        text(c, ui["journey_explore"], 272f, 74f, 30f, 380f, Color.WHITE)
        pill(c, 800f, 74f, 574f, 64f, Color.WHITE)
        text(c, liveStop, 800f, 74f, 25f, 535f, navy)
        if (review != null || !returnBadge(c)) {
            pill(c, 1328f, 74f, 424f, 64f, navy)
            text(c, liveCountdown, 1328f, 74f, 24f, 388f, Color.WHITE)
        }

        pill(c, 800f, 816f, 1480f, 86f, Color.WHITE)
        for (i in exploreKeys.indices) {
            val x = 245f + 370f * i
            val label = when (i) {
                0 -> ui["move"]
                1 -> exploreAction()
                2 -> ui["box_zoom"]
                else -> when {
                    review != null -> ui["journey_review"]
                    returnToVillageMap -> ui["village"]
                    else -> ui["journey_return"]
                }
            }
            pill(c, x - 112f, 816f, 106f, 51f, if (i == 1) red else teal)
            text(c, exploreKeys[i], x - 112f, 816f, 24f, 91f, Color.WHITE)
            text(c, label, x + 53f, if (i == 2) 808f else 816f, 25f, 202f, navy)
            if (i == 2) zoomDots(c, x + 53f, 837f, review?.zoom ?: controls.zoom)
        }
    }

    private fun zoomDots(c: Canvas, centerX: Float, y: Float, zoom: Int) {
        for (level in 0..4) {
            paint.color = if (level <= zoom) teal else 0xffbfd4d9.toInt()
            c.drawCircle(centerX + (level - 2) * 22f, y, 5f, paint)
        }
    }

    private fun returnBadge(c: Canvas): Boolean {
        val seconds = controls.countdownSeconds
        if (seconds == 0) return false
        pill(c, 1328f, 74f, 424f, 64f, Color.WHITE)
        dashboard.followIcon(c, 1160f, 74f)
        text(c, ui["journey_return"], 1331f, 74f, 24f, 245f, navy)
        paint.color = red
        c.drawCircle(1506f, 74f, 26f, paint)
        text(c, number.format(seconds), 1506f, 74f, 31f, 45f, Color.WHITE)
        return true
    }

    private fun journalHints(c: Canvas) {
        // The map follows the highlighted row. This strip always follows the real journey.
        pill(c, 1112f, 82f, 856f, 68f, Color.WHITE)
        text(c, liveStop, 956f, 82f, 25f, 495f, navy)
        pill(c, 1376f, 82f, 308f, 48f, teal)
        text(c, liveCountdown, 1376f, 82f, 22f, 280f, Color.WHITE)
        pill(c, 1112f, 800f, 856f, 102f, Color.WHITE)
        fun hint(x: Float, key: String, action: String, color: Int = teal) {
            pill(c, x, 780f, 106f, 39f, color)
            text(c, key, x, 780f, 23f, 90f, Color.WHITE)
            text(c, action, x, 825f, 23f, 185f, navy)
        }
        hint(806f, "↑ ↓", ui["journey_rows"])
        hint(1010f, "← →", ui["journey_jump"])
        if (journal.readable(mail)) hint(1214f, "OK", ui["read"], red)
        else hint(1214f, "…", ui["tracker_next_stop"], navy)
        hint(1418f, ui["back"], ui[if (review != null) "journey_review" else "journey_follow"])
    }

    /** Keep the village clock visible above the map even when the dashboard is hidden. */
    private fun compactClock(c: Canvas) {
        val r = clockBounds
        paint.color = 0x3505233a
        c.drawRoundRect(r.left + 3f, r.top + 6f, r.right + 3f, r.bottom + 6f, 19f, 19f, paint)
        paint.color = 0xffff3937.toInt()
        c.drawRoundRect(r, 19f, 19f, paint)
        val slot = r.width() / 4f
        for (i in digits.indices) {
            val x = r.left + slot * (i + .5f)
            if (i != 0) {
                paint.color = 0x45000000
                paint.strokeWidth = 2f
                c.drawLine(x - slot / 2f, r.top + 12f, x - slot / 2f, r.bottom - 12f, paint)
            }
            text(c, digits[i], x, r.top + 38f, 49f, slot - 14f, Color.WHITE, script)
            text(c, units[i], x, r.top + 85f, 18f, slot - 12f, Color.WHITE)
        }
    }

    private fun header(c: Canvas) {
        // The greeting stays readable with sound or system animations disabled.
        val title = ui[if (controls.orbiting) "journey_greeting" else "santatracker"]
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.strokeJoin = Paint.Join.ROUND
        text(c, title, 800f, 73f, 42f, 530f, if (controls.orbiting) red else teal, script)
        paint.style = Paint.Style.FILL
        text(c, title, 800f, 73f, 42f, 530f, Color.WHITE, script)
        pill(c, 272f, 74f, 424f, 61f, Color.WHITE)
        text(c, placeClock, 272f, 74f, 24f, 389f, navy)
        if (returnBadge(c)) return
        pill(c, 1328f, 74f, 424f, 61f, Color.WHITE)
        val speed = if (JourneyTime.rate > 1) " ×" + JourneyTime.rate else ""
        val stamp = if (JourneyTime.preview) "TEST  ·  " + date + speed else "TV  ·  " + date
        text(c, stamp, 1328f, 74f, 24f, 389f, if (JourneyTime.preview) teal else navy)
    }

    private fun footer(c: Canvas, browsing: Boolean, waiting: Boolean) {
        pill(c, 800f, 816f, 1480f, 86f, Color.WHITE)
        for ((i, pair) in hints.withIndex()) {
            if (waiting && i == 0) continue
            val x = if (waiting) 800f + (i - 2) * 465f else 245f + i * 370f
            val key = pair.first
            val action = when {
                i == 3 && controls.orbiting -> ui["cancel"]
                i == 2 && browsing && controls.selected != 0 -> ui["read"]
                i >= 2 && browsing -> ui["journey_follow"]
                !waiting && i == 3 && controls.automatic && !controls.autoFollowing -> ui["journey_follow"]
                else -> pair.second
            }
            pill(c, x - 112f, 816f, 99f, 51f, if (i == 2) red else teal)
            text(c, key, x - 112f, 816f, 25f, 83f, Color.WHITE)
            text(c, action, x + 53f, 816f, 25f, if (waiting) 270f else 202f, navy)
            if (i == 1) zoomDots(c, x + 1f, 844f, zoomLevel)
        }
        if (!waiting && !muted && JourneyTime.rate == 1) text(c, "♫", 1523f, 816f, 22f, 24f, teal)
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
