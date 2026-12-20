/* SPDX-License-Identifier: Apache-2.0
 * Adapted from Google Santa Tracker Android card_dashboard.xml, TrackerViewModel.kt and
 * TrackerActivity.kt, Copyright 2019 Google LLC. The TV version keeps the two columns
 * above the D-pad legend and uses the colors of the Web statistics card,
 * Copyright 2020 Google LLC. See assets/legal/tracker-art.json and tracker-map.json. */
package com.google.android.apps.santatracker.tracker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

/** The route selects the metric. Only the brief transition uses the local frame clock. */
internal class CompactMetric {
    private var countdown = false
    private var changedAt = -1L
    private var lastDraw = -1L

    fun countdownAlpha(remainingMs: Long, nowMs: Long, animate: Boolean, accelerated: Boolean): Int {
        // At ×1000 each five-second interval lasts only 5 ms. Keep the gift total visible.
        val next = !accelerated && (remainingMs / 5_000L) % 2L == 0L
        if (!animate || accelerated || lastDraw < 0 || nowMs - lastDraw !in 0L until FADE_MS) {
            // On first display or after a hidden interval there is nothing to fade out.
            changedAt = -1L
        } else if (countdown != next) {
            changedAt = nowMs
        }
        countdown = next
        lastDraw = nowMs
        val elapsed = nowMs - changedAt
        val alpha = if (changedAt < 0 || elapsed >= FADE_MS) 255 else (elapsed * 255 / FADE_MS).toInt()
        return if (countdown) alpha else 255 - alpha
    }

    private companion object { const val FADE_MS = 200L }
}

/** Live flight only. Browsing, launch and the recap have their own stationary layouts. */
class CompactDashboard(context: Context, font: Typeface) {
    private val metric = CompactMetric()
    private val bold = Typeface.create(font, 760, false)
    private val medium = Typeface.create(font, 580, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = context.resources.configuration.locales[0]
        textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum"
    }
    private val clock = context.trackerIcon("ic_arrival", 56)
    private val gift = context.trackerIcon("ic_gift", 56)
    private val pin = context.mapImage("marker.png")
    private val iconBounds = RectF()

    fun draw(c: Canvas, data: DashboardData, caption: String, remainingMs: Long, nowMs: Long,
             animate: Boolean, accelerated: Boolean) {
        paint.color = 0x3213314b
        c.drawRoundRect(420f, 584f, 1180f, 752f, 23f, 23f, paint)
        paint.color = 0xff00cc81.toInt()
        c.drawRoundRect(420f, 578f, 1180f, 747f, 23f, 23f, paint)
        paint.color = 0xff007453.toInt()
        c.drawRoundRect(420f, 584f, 1180f, 747f, 23f, 23f, paint)
        paint.color = 0xff00594e.toInt()
        c.drawRoundRect(420f, 698f, 1180f, 747f, 23f, 23f, paint)
        c.drawRect(420f, 698f, 1180f, 722f, paint)
        paint.color = 0x55ffffff
        c.drawRect(799f, 598f, 801f, 684f, paint)

        val alpha = metric.countdownAlpha(remainingMs, nowMs, animate, accelerated)
        if (alpha > 0) counter(c, clock, data.countdownLabel, data.countdown, alpha)
        if (alpha < 255) counter(c, gift, data.giftsLabel, data.gifts, 255 - alpha)
        heading(c, pin, data.heading, 990f, 606f, 255)
        text(c, data.city, 990f, 641f, 342f, 36f, bold, LEMON)
        text(c, data.region, 990f, 676f, 342f, 22f, medium, Color.WHITE)
        text(c, caption, 800f, 722f, 710f, 25f, medium, Color.WHITE)
    }

    private fun counter(c: Canvas, icon: Bitmap, label: String, value: String, alpha: Int) {
        heading(c, icon, label, 610f, 617f, alpha)
        text(c, value, 610f, 662f, 342f, 46f, bold, LEMON, alpha)
    }

    private fun heading(c: Canvas, icon: Bitmap, label: String, x: Float, y: Float, alpha: Int) {
        val width = text(c, label, x + 17f, y, 308f, 22f, medium, Color.WHITE, alpha)
        val center = x - width / 2f - 6f
        val halfWidth = 13f * icon.width / icon.height
        iconBounds.set(center - halfWidth, y - 13f, center + halfWidth, y + 13f)
        c.drawBitmap(icon, null, iconBounds, paint)
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, width: Float, size: Float,
                     face: Typeface, color: Int, alpha: Int = 255): Float {
        paint.color = color
        paint.alpha = alpha
        paint.typeface = face
        paint.textSize = size
        val measured = paint.measureText(value)
        if (measured > width) paint.textSize = size * width / measured
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
        return minOf(measured, width)
    }

    private companion object { val LEMON = 0xffeefda5.toInt() }
}
