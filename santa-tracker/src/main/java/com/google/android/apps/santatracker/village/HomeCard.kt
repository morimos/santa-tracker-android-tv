// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.google.android.apps.santatracker.tracker.HomeArrival
import com.google.android.apps.santatracker.tracker.HomePhase
import com.google.android.apps.santatracker.tracker.JourneyHouse
import java.text.NumberFormat
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

/** Present forecasts in TV time, matching the clock at the top right of the map. */
internal class HomeCard(private val ui: TvText, font: Typeface) {
    private val regular = Typeface.create(font, 560, false)
    private val bold = Typeface.create(font, 750, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textLocale = ui.locale
        fontFeatureSettings = "tnum"
    }
    private val house = JourneyHouse()
    private val arrival = DateTimeFormatter.ofPattern("dd MMM  HH:mm:ss", ui.locale)
    private val km = NumberFormat.getIntegerInstance(ui.locale)
    private val navy = 0xff103959.toInt()
    private val arrivalLabel = ui["tracker_arrival"] + " · TV"
    private var city = ""
    private var stamp = ""
    private var type = ""
    private var distance = ""
    private var status = ""
    private var remaining = ""
    private var accent = JourneyHouse.PURPLE
    var description = ""
        private set

    fun select(name: String, time: ZonedDateTime, illustrated: Boolean) {
        city = name
        stamp = arrival.format(time)
        type = ui[if (illustrated) "home_postcard" else "home_note"]
    }

    fun update(value: HomeArrival) {
        distance = homeDistance(value.distanceKm, km)
        remaining = if (value.remainingMs > 0) homeCountdown(value.remainingMs) else ""
        status = ui[when (value.phase) {
            HomePhase.UPCOMING -> "home_location"
            HomePhase.NEARBY -> "home_near"
            HomePhase.HERE -> "home_here"
            HomePhase.VISITED -> "home_visited"
        }]
        accent = when (value.phase) {
            HomePhase.NEARBY -> 0xffbd3146.toInt()
            HomePhase.HERE -> 0xff00785a.toInt()
            else -> JourneyHouse.PURPLE
        }
        val progress = if (remaining.isEmpty()) ui["home_mail"] + " · " + type
            else ui["home_remaining"] + " " + remaining
        description = listOf(city, status, arrivalLabel, stamp, progress, ui["home_distance"], distance)
            .joinToString(" · ")
    }

    /** Stay below the postcard preview and above the D-pad legend. Never take focus. */
    fun draw(c: Canvas) {
        paint.color = 0x3213314b
        c.drawRoundRect(1199f, 524f, 1543f, 760f, 23f, 23f, paint)
        paint.color = Color.WHITE
        c.drawRoundRect(1196f, 518f, 1540f, 754f, 23f, 23f, paint)
        paint.color = accent
        c.drawRoundRect(1196f, 518f, 1540f, 576f, 23f, 23f, paint)
        c.drawRect(1196f, 547f, 1540f, 576f, paint)
        house.draw(c, 1229f, 547f)
        label(c, city, 1385f, 547f, 264f, 29f, Color.WHITE)
        row(c, arrivalLabel, stamp, 602f)
        if (remaining.isNotEmpty()) row(c, ui["home_remaining"], remaining, 646f, 29f, accent)
        else label(c, ui["home_mail"] + "  ·  " + type, 1368f, 646f, 312f, 23f, accent)
        row(c, ui["home_distance"], distance, 690f)
        paint.color = 0xffe6edf2.toInt()
        c.drawRect(1214f, 710f, 1522f, 712f, paint)
        label(c, status, 1368f, 732f, 310f, 22f, accent)
    }

    private fun row(c: Canvas, title: String, value: String, y: Float, size: Float = 22f, color: Int = navy) {
        paint.typeface = bold
        paint.textSize = size
        val width = paint.measureText(value).coerceIn(108f, 176f)
        label(c, title, 1214f, y, 296f - width, 20f, navy, Paint.Align.LEFT, regular)
        label(c, value, 1522f, y, width, size, color, Paint.Align.RIGHT)
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, width: Float, size: Float,
                      color: Int, align: Paint.Align = Paint.Align.CENTER, face: Typeface = bold) {
        paint.typeface = face
        paint.textAlign = align
        paint.color = color
        paint.textSize = size
        paint.fitLabel(text, width)
        c.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }
}

/** The last few cities are still more than 24 hours away at takeoff. */
internal fun homeCountdown(ms: Long): String {
    val parts = countdown(ms)
    val hours = parts[0].toInt() * 24 + parts[1].toInt()
    return hours.toString().padStart(2, '0') + ":" + parts[2] + ":" + parts[3]
}

internal fun homeDistance(distanceKm: Double, format: NumberFormat): String = when {
    distanceKm > 0.0 && distanceKm < 1.0 -> "< " + format.format(1) + " km"
    else -> format.format(distanceKm.roundToLong()) + " km"
}
