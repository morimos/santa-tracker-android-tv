// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.app.AlertDialog
import android.os.SystemClock
import android.view.KeyEvent
import com.google.android.apps.santatracker.tracker.JourneySchedule
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Process-local preview only. No settings, network/incoming intents or system clock changes. */
internal object JourneyTime {
    val hasControls = true
    private var anchor: Instant? = null
    private var base = 0L
    val session get() = base
    val preview get() = anchor != null
    var rate = 1
        private set

    fun now(): Instant {
        val start = anchor ?: return Instant.now()
        val ticks = (SystemClock.elapsedRealtime() - base) * rate
        // End a time lapse at landing so it cannot race into the next season.
        return start.plusMillis(if (rate > 1) ticks.coerceAtMost(JourneySchedule.DURATION_MS) else ticks)
    }

    private fun set(start: Instant?, speed: Int = 1) {
        anchor = start
        rate = speed
        base = if (start == null) 0L else SystemClock.elapsedRealtime()
    }

    fun configure(activity: VillageScreen) {
        val ui = activity.ui
        val year = Instant.now().atZone(ZoneOffset.UTC).year
        val start = JourneySchedule.start(year)
        val route = JourneyData.route(activity)
        val places = JourneyPlaces(ui.locale, ui["journey_pole"], ui["journey_local"])
        val items = mutableListOf<Pair<String, () -> Unit>>()
        fun preset(title: String, action: () -> Unit) { items += title to action }
        fun destination(id: String, early: Boolean) {
            val stop = route.stops.firstOrNull { it.id == id } ?: return
            val label = if (early) ui["tracker_arriving_in"] + "  30 s" else ui["tracker_arrival"]
            preset(places.name(stop) + "  ·  " + label) {
                set(start.plusMillis(stop.arrival).minusSeconds(if (early) 30 else 0))
            }
        }
        preset(ui["departure"] + "   − 60 s") { set(start.minusSeconds(60)) }
        preset(ui["departure"]) { set(start) }
        destination("1850147", early = true)  // Tokyo
        destination("2950159", early = false) // Berlin
        destination("5128581", early = true)  // New York City
        preset(ui["gotovillage"] + "   − 15 s") { set(start.plusMillis(JourneySchedule.DURATION_MS - 15_000L)) }
        preset(ui["tracker_see_route"] + "   ×1000  (90 s)") { set(start, 1000) }
        preset(ui["time"] + "  ·  UTC") { selectTime(activity, start) }
        preset(ui["journey_clock"]) { set(null) }
        preset(ui["journey_label"]) {
            val stops = route.stops.drop(1).dropLast(1)
            val pages = stops.indices.chunked(25)
            val ranges = pages.map { "${it.first() + 1}–${it.last() + 1}  ·  " + places.name(stops[it.first()]) }
            choose(activity, ui["journey_label"], ranges) { page ->
                val indices = pages[page]
                val cities = indices.map { "${it + 1}  ·  " + places.name(stops[it]) }
                choose(activity, ui["journey_label"], cities) { city ->
                    set(start.plusMillis(stops[indices[city]].arrival))
                }
            }
        }
        // Enter the completed season without having to leave the player running.
        preset(ui["journey_review"]) { set(start.plusMillis(JourneySchedule.DURATION_MS)) }
        val newYear = LocalDate.of(year + 1, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant()
        preset("${year + 1}-01-01  ·  00:00 UTC  − 30 s") { set(newYear.minusSeconds(30)) }
        AlertDialog.Builder(activity).setTitle(ui["journey_simulate"])
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> items[which].second() }
            .setNegativeButton(ui["cancel"], null).show()
    }

    private fun choose(activity: VillageScreen, title: String, items: List<String>, action: (Int) -> Unit) {
        val dialog = AlertDialog.Builder(activity).setTitle(title + "   ← →  ±5")
            .setItems(items.toTypedArray()) { _, i -> action(i) }
            .setNegativeButton(activity.ui["cancel"], null).create()
        dialog.setOnKeyListener { _, key, event ->
            val jump = when (key) {
                KeyEvent.KEYCODE_DPAD_LEFT -> -5
                KeyEvent.KEYCODE_DPAD_RIGHT -> 5
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_DOWN) {
                val list = dialog.listView
                list.setSelection((list.selectedItemPosition + jump).coerceIn(items.indices))
            }
            true
        }
        dialog.show()
    }

    private fun selectTime(activity: VillageScreen, start: Instant) {
        val ui = activity.ui
        val format = DateTimeFormatter.ofPattern("dd MMM  HH:mm 'UTC'", ui.locale).withZone(ZoneOffset.UTC)
        fun select(times: List<Instant>, action: (Instant) -> Unit) {
            choose(activity, ui["time"], times.map { format.format(it) }) { action(times[it]) }
        }
        select(List(25) { start.plusSeconds(it * 3600L) }) { hour ->
            select(List(60) { hour.plusSeconds(it * 60L) }) { set(it) }
        }
    }
}
