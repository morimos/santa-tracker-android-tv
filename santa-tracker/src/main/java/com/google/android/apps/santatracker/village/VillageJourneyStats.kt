/*
 * Copyright 2020 Google LLC
 * Copyright 2026 Christmas Village TV contributors
 * SPDX-License-Identifier: Apache-2.0
 *
 * TV adaptation of modvil-tracker-stats.js and .scss. The original inline
 * SVG stop and transit paths are rendered on Canvas. See tracker-map.json.
 */
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.PathParser
import com.google.android.apps.santatracker.R

/** Center the glyph and city as a pair, reserving their gap even for a long place name. */
internal enum class VillageJourneyPhase(
    val heading: String, val countdown: String, width: Float, height: Float, val scale: Float
) {
    FLIGHT("tracker_next_stop", "tracker_arriving_in", 13f, 10f, 2.25f),
    STOP("tracker_current_stop", "tracker_departing_in", 8f, 9f, 2.75f);

    val iconWidth = width * scale
    val iconHeight = height * scale
    val cityWidth = 330f - iconWidth - 10f
    val cityCenter = 650f + (iconWidth + 10f) / 2f
    fun iconLeft(cityPixels: Float) = cityCenter - cityPixels / 2f - 10f - iconWidth
}

internal class VillageJourneyStats(activity: VillageScreen) {
    private val ui = activity.ui
    private val lemon = 0xffeefda5.toInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(activity.resources.getFont(R.font.sans), 740, false)
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum"
    }
    private val pin = checkNotNull(PathParser.createPathFromPathData(
        "M7.1 3.60004C7.1 1.80004 5.6 0.300049 3.8 0.300049C2 0.300049 0.5 1.80004 0.5 3.60004" +
            "C0.5 4.50004 0.8 5.20005 1.4 5.80005L3.9 8.90005L6.4 5.80005" +
            "C6.7 5.30005 7.1 4.50004 7.1 3.60004ZM3.7 4.80005C3.1 4.80005 2.5 4.30004 2.5 3.60004" +
            "C2.5 3.00004 3 2.40005 3.7 2.40005C4.3 2.40005 4.9 2.90004 4.9 3.60004" +
            "C4.9 4.30004 4.3 4.80005 3.7 4.80005Z"))
    private val trail = checkNotNull(PathParser.createPathFromPathData(
        "M0.599609 8.59996H3.19961C4.19961 8.59996 4.99961 7.39995 4.99961 5.99995V5.29996" +
            "C4.99961 3.89996 5.79961 2.69995 6.79961 2.69995H9.09961"))
    private val arrow = checkNotNull(PathParser.createPathFromPathData(
        "M8.39941 5.29996L12.8994 2.69995L8.39941 0.199951V5.29996Z"))
    private var forecast: StaticLayout? = null

    fun draw(c: Canvas, estimate: String?, distance: String, gifts: String, visiting: Boolean,
             city: String, country: String, timer: String, waiting: Boolean = false) {
        paint.color = 0x3213314b
        c.drawRoundRect(468f, 431f, 1068f, 619f, 21f, 21f, paint)
        paint.color = 0xff00cc81.toInt()
        c.drawRoundRect(465f, 418f, 1065f, 611f, 21f, 21f, paint)
        paint.color = 0xff007453.toInt()
        c.drawRoundRect(465f, 425f, 1065f, 611f, 21f, 21f, paint)
        paint.color = 0x4dffffff
        c.drawRect(484f, 514f, 1046f, 516f, paint)
        c.drawRect(794f, 439f, 796f, 501f, paint)
        c.drawRect(835f, 527f, 837f, 597f, paint)

        if (estimate == null) {
            label(c, ui["tracker_distance_travelled"], 630f, 450f, 300f, 21f)
            label(c, distance, 630f, 484f, 300f, 32f, lemon)
        } else {
            label(c, ui["tracker_arrival"], 630f, 442f, 300f, 20f)
            val block = forecast?.takeIf { it.text == estimate } ?: layout(estimate).also { forecast = it }
            c.save()
            c.translate(480f, 481f - block.height / 2f)
            block.draw(c)
            c.restore()
        }
        label(c, ui["journey_gifts"], 930f, 450f, 240f, 21f)
        label(c, gifts, 930f, 484f, 240f, 32f, lemon)

        val phase = if (visiting) VillageJourneyPhase.STOP else VillageJourneyPhase.FLIGHT
        label(c, ui[phase.heading], 650f, 533f, 330f, 20f)
        val y = if (country.isEmpty()) 573f else 562f
        label(c, city, phase.cityCenter, y, phase.cityWidth, 32f, lemon)
        c.save()
        c.translate(phase.iconLeft(paint.measureText(city)), y - phase.iconHeight / 2f)
        c.scale(phase.scale, phase.scale)
        paint.color = 0xfffffeab.toInt()
        if (visiting) {
            c.drawPath(pin, paint)
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2353f
            c.drawPath(trail, paint)
            paint.style = Paint.Style.FILL
            c.drawPath(arrow, paint)
        }
        c.restore()
        label(c, country, 650f, 590f, 330f, 20f)
        val timeLabel = if (waiting) ui["departure"] + " · TV" else ui[phase.countdown]
        label(c, timeLabel, 950f, 537f, 195f, 21f)
        label(c, timer, 950f, 576f, 195f, 34f, lemon)
    }

    /** Wrap the whole Google message, including scripts without spaces and fallback fonts. */
    private fun layout(estimate: String): StaticLayout {
        val text = TextPaint(paint).apply {
            color = lemon
            textAlign = Paint.Align.LEFT
            textSize = 25f
        }
        while (true) {
            val block = StaticLayout.Builder.obtain(estimate, 0, estimate.length, text, 300)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED)
                .setUseLineSpacingFromFallbacks(true)
                .setIncludePad(false)
                .build()
            if (block.height <= 56 || text.textSize <= 1f) return block
            text.textSize -= 1f
        }
    }

    private fun label(c: Canvas, value: String, x: Float, y: Float, width: Float, size: Float,
                      color: Int = Color.WHITE) {
        paint.color = color
        paint.textSize = size
        paint.fitLabel(value, width)
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }
}
