// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.JourneyHouse
import com.google.android.apps.santatracker.tracker.JourneyTargets
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Free exploration keeps the reticle fixed and the selected city clear of the moving map. */
internal class ExplorePanel(
    context: VillageScreen, private val route: SantaRoute, private val places: JourneyPlaces,
    private val departure: Instant
) {
    private val ui = context.ui
    private val sans = context.resources.getFont(R.font.sans)
    private val bold = Typeface.create(sans, 740, false)
    private val regular = Typeface.create(sans, 560, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textLocale = ui.locale
        fontFeatureSettings = "tnum"
        strokeCap = Paint.Cap.ROUND
    }
    private val date = DateTimeFormatter.ofPattern("dd MMM  ·  HH:mm:ss", ui.locale)
    private val number = NumberFormat.getIntegerInstance(ui.locale)
    private val navy = 0xff103959.toInt()
    private val teal = 0xff00785a.toInt()
    private val gold = 0xffffdc6a.toInt()
    private val reticle = ExplorerReticle()
    private var selected = -1
    private var second = Long.MIN_VALUE
    private var count = 0
    private var more = ""
    private var local = ""
    private var clock = ""
    private var arrivalLabel = ""
    private var arrival = ""

    fun draw(canvas: Canvas, targets: List<Int>, frame: JourneyFrame, now: Instant) {
        reticle.draw(canvas, 440f, targets.isNotEmpty())
        val index = targets.firstOrNull() ?: return
        val stop = route.stops[index]
        if (index != selected || now.epochSecond != second) {
            val zone = places.zone(stop)
            if (index != selected) {
                local = if (zone == ZoneOffset.UTC) "UTC" else ui["journey_local"]
                arrivalLabel = ui["tracker_arrival"] + "  ·  " + local
                arrival = date.format(departure.plusMillis(stop.arrival).atZone(zone))
                selected = index
            }
            clock = date.format(now.atZone(zone))
            second = now.epochSecond
        }
        if (targets.size != count) {
            count = targets.size
            more = if (count > 1) "+" + number.format(count - 1) else ""
        }
        val pending = index == frame.stopIndex && !frame.visiting
        val status = when {
            pending -> ui["tracker_next_stop"]
            index == frame.stopIndex -> ui["tracker_current_stop"]
            else -> ui["home_visited"]
        }
        paint.color = 0x3013314b
        canvas.drawRoundRect(63f, 267f, 487f, 623f, 24f, 24f, paint)
        paint.color = Color.WHITE
        canvas.drawRoundRect(60f, 260f, 484f, 616f, 24f, 24f, paint)
        paint.color = if (pending) JourneyHouse.PURPLE else teal
        canvas.drawRoundRect(60f, 260f, 484f, 416f, 24f, 24f, paint)
        canvas.drawRect(60f, 390f, 484f, 416f, paint)
        label(canvas, status, 85f, 294f, if (count > 1) 272f else 374f, 22f, gold)
        if (count > 1) {
            paint.color = gold
            canvas.drawRoundRect(373f, 275f, 459f, 313f, 19f, 19f, paint)
            label(canvas, more, 416f, 294f, 70f, 24f, navy, centered = true)
        }
        label(canvas, places.name(stop), 84f, 343f, 376f, 42f, Color.WHITE)
        label(canvas, places.country(stop), 85f, 386f, 374f, 23f, Color.WHITE, regular)
        time(canvas, local, clock, 416f)
        paint.color = 0xffdce9e7.toInt()
        canvas.drawRect(85f, 515f, 459f, 517f, paint)
        time(canvas, arrivalLabel, arrival, 516f)
    }

    private fun time(c: Canvas, title: String, value: String, y: Float) {
        label(c, title, 85f, y + 29f, 374f, 21f, 0xff446173.toInt(), regular)
        label(c, value, 85f, y + 65f, 374f, 31f, navy)
    }

    private fun label(c: Canvas, value: String, x: Float, y: Float, width: Float, size: Float,
                      color: Int, face: Typeface = bold, centered: Boolean = false) {
        paint.typeface = face
        paint.textAlign = if (centered) Paint.Align.CENTER else Paint.Align.LEFT
        paint.textSize = size
        paint.fitLabel(value, width)
        paint.color = color
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }
}

/** Village and Fullscreen use the very same radius as JourneyTargets.nearby. */
internal class ExplorerReticle {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val navy = 0xff103959.toInt()
    private val gold = 0xffffdc6a.toInt()

    fun draw(c: Canvas, y: Float, focused: Boolean) {
        val r = JourneyTargets.RADIUS
        c.save()
        c.translate(800f, y)
        paint.style = Paint.Style.STROKE
        // Gaps on the axes leave the pin and its anchor unobstructed.
        for (pass in 0..1) {
            paint.strokeWidth = if (pass == 0) 7f else 3.5f
            paint.color = if (pass == 0) navy else if (focused) gold else Color.WHITE
            for (i in 0..3) c.drawArc(-r, -r, r, r, 16f + i * 90f, 58f, false, paint)
        }
        paint.style = Paint.Style.FILL
        if (!focused) {
            paint.color = navy
            c.drawCircle(0f, 0f, 5f, paint)
            paint.color = Color.WHITE
            c.drawCircle(0f, 0f, 3f, paint)
        }
        c.restore()
    }
}
