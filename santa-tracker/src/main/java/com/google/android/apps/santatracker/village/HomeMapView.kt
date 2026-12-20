// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.KeyEvent
import android.view.View
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.HomeMapSelection
import com.google.android.apps.santatracker.tracker.JourneyHouse
import com.google.android.apps.santatracker.tracker.JourneyMap
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Reuse the tracker's atlas while its camera, journal and automatic return are suspended. */
@android.annotation.SuppressLint("ViewConstructor")
internal class HomeMapView(
    activity: VillageScreen, private val map: JourneyMap, private val route: SantaRoute,
    private val places: JourneyPlaces, private val departure: Instant, start: Int
) : View(activity) {
    private val ui = activity.ui
    private val selection = HomeMapSelection(route, start)
    private val controls = HomeMapControls(selection)
    private val house = JourneyHouse()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textLocale = ui.locale
        fontFeatureSettings = "tnum"
    }
    private val sans = resources.getFont(R.font.sans)
    private val bold = Typeface.create(sans, 740, false)
    private val medium = Typeface.create(sans, 560, false)
    private val navy = 0xff103959.toInt()
    private val teal = 0xff00785a.toInt()
    private val gold = 0xffffdc6a.toInt()
    private val date = DateTimeFormatter.ofPattern("dd MMM  ·  HH:mm:ss", ui.locale)
    private val km = NumberFormat.getNumberInstance(ui.locale)
    private val arrivalLabel = ui["tracker_arrival"] + " · TV"
    private val options = listOf(ui["home_map_use"]) + (1..5).map { ui["box_zoom"] + "   $it / 5" }
    private val chooseHint = ui["select"] + " / " + ui["box_zoom"]
    private var city = ""
    private var country = ""
    private var arrival = ""
    private var distance = ""

    init {
        isFocusable = true
        update()
    }

    private fun update() {
        val stop = route.stops[selection.nearest]
        city = places.name(stop)
        country = places.country(stop)
        arrival = date.format(departure.plusMillis(stop.arrival).atZone(ZoneId.systemDefault()))
        km.maximumFractionDigits = if (selection.distanceKm < 100) 1 else 0
        distance = km.format(selection.distanceKm) + " km"
        val action = controls.row?.let { options[it] } ?: chooseHint
        contentDescription = listOf(ui["home_nearest"], city, country, ui["home_map_distance"],
            distance, arrivalLabel, arrival, options[selection.zoom + 1], "OK", action).joinToString(" · ")
        invalidate()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) update()
    }

    fun closeActions(): Boolean = controls.closeActions().also { if (it) update() }

    fun handleKey(code: Int, event: KeyEvent, confirm: (Int) -> Unit): Boolean {
        val direction = when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> Way.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> Way.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> Way.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> Way.DOWN
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> null
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (direction != null) controls.move(direction, event.repeatCount)
            else controls.ok(event.repeatCount)?.let { confirm(it); return true }
            update()
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.scale(width / 1600f, height / 900f)
        if (map.drawLocation(canvas, selection, controls.row != null)) postInvalidateDelayed(70L)
        pill(canvas, 470f, 35f, 1130f, 103f, navy)
        text(canvas, ui["home_map"], 800f, 69f, 598f, 34f, Color.WHITE)
        summary(canvas)
        val row = controls.row
        if (row != null) actions(canvas, row)
        pill(canvas, 60f, 789f, 1540f, 861f, Color.WHITE)
        val moving = row == null
        key(canvas, 92f, if (moving) "←↑↓→" else "↑↓", if (moving) ui["move"] else ui["select"], 294f)
        key(canvas, 560f, "OK", if (moving) chooseHint else ui["confirm"], 362f, 0xffe72948.toInt())
        key(canvas, 1096f, ui["back"], if (moving) ui["home_location"] else ui["home_map"], 262f)
        canvas.restore()
    }

    private fun summary(c: Canvas) {
        card(c, 60f, 496f)
        ink.color = JourneyHouse.PURPLE
        c.drawRoundRect(60f, 178f, 496f, 345f, 26f, 26f, ink)
        c.drawRect(60f, 303f, 496f, 345f, ink)
        house.draw(c, 96f, 216f)
        text(c, ui["home_nearest"], 128f, 216f, 340f, 24f, gold, left = true)
        text(c, city, 87f, 268f, 382f, 43f, Color.WHITE, left = true)
        text(c, country, 87f, 313f, 382f, 25f, Color.WHITE, left = true, face = medium)
        metric(c, ui["home_map_distance"], distance, 383f)
        metric(c, arrivalLabel, arrival, 505f)
        pill(c, 86f, 609f, 470f, 659f, 0xffe5f5f2.toInt())
        text(c, options[selection.zoom + 1], 278f, 634f, 340f, 24f, teal)
    }

    private fun metric(c: Canvas, label: String, value: String, y: Float) {
        text(c, label, 87f, y, 382f, 24f, 0xff456276.toInt(), left = true, face = medium)
        text(c, value, 87f, y + 44f, 382f, 34f, navy, left = true)
        ink.color = 0xffdce9e7.toInt()
        c.drawRect(87f, y + 81f, 469f, y + 83f, ink)
    }

    private fun actions(c: Canvas, row: Int) {
        card(c, 1104f, 1540f)
        for (i in options.indices) {
            val y = 232f + 80f * i
            if (row == i) {
                pill(c, 1114f, y - 37f, 1530f, y + 37f, gold)
                pill(c, 1119f, y - 32f, 1525f, y + 32f, teal)
            }
            val color = if (row == i) Color.WHITE else navy
            text(c, options[i], 1322f, y, 352f, 27f, color)
            if (i == selection.zoom + 1) {
                ink.color = if (row == i) gold else JourneyHouse.PURPLE
                c.drawCircle(1154f, y, 8f, ink)
            }
        }
    }

    private fun card(c: Canvas, x: Float, right: Float) {
        ink.color = 0x3213314b
        c.drawRoundRect(x + 4f, 186f, right + 4f, 692f, 26f, 26f, ink)
        ink.color = Color.WHITE
        c.drawRoundRect(x, 178f, right, 684f, 26f, 26f, ink)
    }

    private fun key(c: Canvas, x: Float, name: String, hint: String, width: Float, color: Int = teal) {
        pill(c, x, 801f, x + 129f, 849f, color)
        text(c, name, x + 64f, 825f, 110f, 23f, Color.WHITE)
        text(c, hint, x + 146f, 825f, width, 25f, navy, left = true)
    }

    private fun pill(c: Canvas, x: Float, y: Float, right: Float, bottom: Float, color: Int) {
        ink.color = color
        c.drawRoundRect(x, y, right, bottom, 36f, 36f, ink)
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, width: Float, size: Float, color: Int,
                     left: Boolean = false, face: Typeface = bold) {
        ink.textAlign = if (left) Paint.Align.LEFT else Paint.Align.CENTER
        ink.typeface = face
        ink.color = color
        ink.textSize = size
        ink.fitLabel(value, width)
        c.drawText(value, x, y - (ink.ascent() + ink.descent()) / 2f, ink)
    }
}
