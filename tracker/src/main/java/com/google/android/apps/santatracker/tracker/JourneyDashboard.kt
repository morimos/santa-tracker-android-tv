/* SPDX-License-Identifier: Apache-2.0
 * TV adaptation of Google Santa Tracker Android card_dashboard.xml, Copyright 2019 Google LLC.
 * The location and both counters stay visible alongside distance and the previous stop.
 * Includes local Tracker illustrations and stats colors from Google Santa Tracker Web,
 * Copyright 2020 Google LLC. See assets/legal/tracker-art.json and tracker-map.json. */
package com.google.android.apps.santatracker.tracker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface

/** All text, including units, separators and place names, comes from the current TV locale. */
data class DashboardData(
    val heading: String,
    val city: String,
    val region: String,
    val countdownLabel: String,
    val countdown: String,
    val giftsLabel: String,
    val gifts: String,
    val distanceLabel: String,
    val distance: String,
    val previousLabel: String,
    val previous: String,
    val browsing: Boolean,
    val illustration: Int,
)

/** Left-hand sidebar in the 1600 × 900 map scene. */
class JourneyDashboard(context: Context, font: Typeface = Typeface.DEFAULT) {
    private val medium = Typeface.create(font, 580, false)
    private val bold = Typeface.create(font, 760, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = context.resources.configuration.locales[0]
        fontFeatureSettings = "tnum"
    }
    private val scenes = Array(4) { context.mapImage("default$it.png", 2) }
    private val clock = context.trackerIcon("ic_arrival", 88)
    private val gift = context.trackerIcon("ic_gift", 84)
    private val sleigh = context.sprite("follow_santa")
    private val pin = context.mapImage("marker.png")
    private val frame = RectF(60f, 130f, 484f, 754f)
    private val shape = Path().apply { addRoundRect(frame, 23f, 23f, Path.Direction.CW) }
    private val flight = LinearGradient(
        60f, 284f, 484f, 418f, 0xff007453.toInt(), 0xff008556.toInt(), Shader.TileMode.CLAMP
    )
    private val history = LinearGradient(
        60f, 284f, 484f, 418f, 0xff36438e.toInt(), 0xff6153b6.toInt(), Shader.TileMode.CLAMP
    )
    private val destination = RectF()

    fun draw(c: Canvas, data: DashboardData) {
        paint.color = 0x25183c4b
        c.drawRoundRect(63f, 137f, 487f, 761f, 23f, 23f, paint)
        c.save()
        c.clipPath(shape)
        c.drawColor(WHITE)
        // The Web tracker's local fallback illustrations depict the village, not city photos.
        val scene = scenes[data.illustration]
        val height = frame.width() * scene.height / scene.width
        destination.set(frame.left, 284f - height, frame.right, 284f)
        paint.alpha = 255
        c.drawBitmap(scene, null, destination, paint)
        paint.shader = if (data.browsing) history else flight
        c.drawRect(60f, 283f, 484f, 418f, paint)
        paint.shader = null
        paint.color = if (data.browsing) 0xffb8a4ff.toInt() else 0xff00cc81.toInt()
        c.drawRect(60f, 280f, 484f, 286f, paint)
        text(c, data.heading, 85f, 309f, 374f, 22f, 0xffeefda5.toInt(), bold)
        text(c, data.city, 83f, 348f, 376f, 43f, WHITE, bold)
        text(c, data.region, 85f, 390f, 374f, 23f, WHITE, medium, 17f)
        c.restore()

        paint.color = 0xffdce9e7.toInt()
        for (i in 1..3) {
            val y = 418f + i * 84f
            c.drawRect(83f, y, 461f, y + 1.5f, paint)
        }
        row(c, 460f, clock, 39f, CRANBERRY, data.countdownLabel, data.countdown, 37f, CRANBERRY)
        row(c, 544f, gift, 38f, TEAL, data.giftsLabel, data.gifts, 36f, NAVY)
        row(c, 628f, sleigh, 46f, 0xffe8f7ff.toInt(), data.distanceLabel, data.distance, 34f, NAVY)
        row(c, 712f, pin, 36f, 0xfffff2cf.toInt(), data.previousLabel, data.previous, 31f, NAVY)
    }

    /** Keep the live destination and counters above the three most recent journal cards. */
    fun drawChronicle(c: Canvas, data: DashboardData) {
        paint.color = 0x4013314b
        c.drawRoundRect(60f, 135f, 484f, 373f, 20f, 20f, paint)
        paint.color = WHITE
        c.drawRoundRect(60f, 130f, 484f, 368f, 20f, 20f, paint)
        paint.color = 0xff007453.toInt()
        c.drawRoundRect(60f, 130f, 484f, 241f, 20f, 20f, paint)
        c.drawRect(60f, 218f, 484f, 241f, paint)
        paint.color = 0xff00cc81.toInt()
        c.drawRect(60f, 239f, 484f, 243f, paint)
        paint.textAlign = Paint.Align.CENTER
        text(c, data.heading, 272f, 151f, 388f, 20f, 0xffeefda5.toInt(), bold)
        text(c, data.city, 272f, 186f, 388f, 38f, WHITE, bold)
        text(c, data.region, 272f, 220f, 388f, 21f, WHITE, medium, 15f)

        paint.color = 0xffdce9e7.toInt()
        c.drawRect(237f, 254f, 239f, 356f, paint)
        paint.color = CRANBERRY
        c.drawCircle(149f, 269f, 19f, paint)
        icon(c, clock, 149f, 269f, 27f)
        paint.color = TEAL
        c.drawCircle(361f, 269f, 19f, paint)
        icon(c, gift, 361f, 269f, 26f)
        text(c, data.countdownLabel, 149f, 304f, 160f, 20f, NAVY, medium, 14f)
        text(c, data.giftsLabel, 361f, 304f, 226f, 20f, NAVY, medium, 14f)
        text(c, data.countdown, 149f, 338f, 160f, 31f, CRANBERRY, bold)
        text(c, data.gifts, 361f, 338f, 226f, 31f, NAVY, bold)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun row(
        c: Canvas, y: Float, badge: Bitmap, badgeSize: Float, background: Int,
        label: String, value: String, size: Float, color: Int
    ) {
        paint.color = background
        c.drawCircle(114f, y, 28f, paint)
        icon(c, badge, 114f, y, badgeSize)
        text(c, label, 157f, y - 19f, 302f, 21f, 0xff446173.toInt(), medium, 15f)
        text(c, value, 156f, y + 13f, 303f, size, color, bold)
    }

    /** Reuse the bundled Android follow button artwork for the return countdown. */
    fun followIcon(c: Canvas, x: Float, y: Float) = icon(c, sleigh, x, y, 52f)

    private fun icon(c: Canvas, image: Bitmap, x: Float, y: Float, height: Float) {
        val h = height / 2f
        val w = h * image.width / image.height
        destination.set(x - w, y - h, x + w, y + h)
        c.drawBitmap(image, null, destination, paint)
    }

    // Break only unusually long headings and regions, leaving localized counters intact.
    private fun text(
        c: Canvas, value: String, x: Float, center: Float, width: Float,
        size: Float, color: Int, face: Typeface, wrapAt: Float = 0f
    ) {
        paint.color = color
        paint.typeface = face
        paint.textSize = size
        val measured = paint.measureText(value)
        val fittedSize = if (measured <= width) size else size * width / measured
        if (fittedSize < wrapAt) {
            val middle = value.length / 2
            val before = value.lastIndexOf(' ', middle)
            val after = value.indexOf(' ', middle)
            val split = when {
                after < 0 -> before
                before < 0 || after - middle < middle - before -> after
                else -> before
            }
            if (split in 1 until value.lastIndex) {
                val gap = wrapAt * .55f
                text(c, value.substring(0, split), x, center - gap, width, wrapAt, color, face)
                text(c, value.substring(split + 1), x, center + gap, width, wrapAt, color, face)
                return
            }
        }
        paint.textSize = fittedSize
        c.drawText(value, x, center - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private companion object {
        const val WHITE = -1
        val CRANBERRY = 0xffc33345.toInt()
        val TEAL = 0xff008077.toInt()
        val NAVY = 0xff153956.toInt()
    }
}
