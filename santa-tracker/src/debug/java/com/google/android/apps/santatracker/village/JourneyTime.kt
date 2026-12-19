// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.app.AlertDialog
import android.os.SystemClock
import android.view.KeyEvent
import com.google.android.apps.santatracker.tracker.JourneySchedule
import java.time.Instant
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
        val start = JourneySchedule.start(Instant.now().atZone(ZoneOffset.UTC).year)
        val route = JourneyData.route(activity)
        fun arrival(id: String) = route.stops.first { it.id == id }.arrival
        val items = listOf(
            ui["departure"] + "   − 60 s",
            ui["departure"],
            "Tokyo  ·  " + ui["tracker_arriving_in"] + "  30 s",
            "Berlin  ·  " + ui["tracker_arrival"],
            "New York  ·  " + ui["tracker_arriving_in"] + "  30 s",
            ui["gotovillage"] + "   − 15 s",
            ui["tracker_see_route"] + "   ×1000  (90 s)",
            ui["time"] + "  ·  UTC",
            ui["journey_clock"]
        )
        AlertDialog.Builder(activity).setTitle(ui["journey_simulate"])
            .setItems(items.toTypedArray()) { _, which ->
                when (which) {
                    0 -> set(start.minusSeconds(60))
                    1 -> set(start)
                    2 -> set(start.plusMillis(arrival("tokyo") - 30_000L))
                    3 -> set(start.plusMillis(arrival("berlin")))
                    4 -> set(start.plusMillis(arrival("new_york") - 30_000L))
                    5 -> set(start.plusMillis(JourneySchedule.DURATION_MS - 15_000L))
                    6 -> set(start, 1000)
                    7 -> selectTime(activity, start)
                    8 -> set(null)
                }
            }.setNegativeButton(ui["cancel"], null).show()
    }

    private fun selectTime(activity: VillageScreen, start: Instant) {
        val ui = activity.ui
        val format = DateTimeFormatter.ofPattern("dd MMM  HH:mm 'UTC'", ui.locale).withZone(ZoneOffset.UTC)
        fun choose(times: List<Instant>, action: (Instant) -> Unit) {
            val dialog = AlertDialog.Builder(activity).setTitle(ui["time"] + "   ← →  ±5")
                .setItems(times.map { format.format(it) }.toTypedArray()) { _, i -> action(times[i]) }
                .setNegativeButton(ui["cancel"], null).create()
            dialog.setOnKeyListener { _, key, event ->
                val jump = when (key) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> -5
                    KeyEvent.KEYCODE_DPAD_RIGHT -> 5
                    else -> return@setOnKeyListener false
                }
                if (event.action == KeyEvent.ACTION_DOWN) {
                    val list = dialog.listView
                    list.setSelection((list.selectedItemPosition + jump).coerceIn(times.indices))
                }
                true
            }
            dialog.show()
        }
        choose(List(25) { start.plusSeconds(it * 3600L) }) { hour ->
            choose(List(60) { hour.plusSeconds(it * 60L) }) { set(it) }
        }
    }
}
