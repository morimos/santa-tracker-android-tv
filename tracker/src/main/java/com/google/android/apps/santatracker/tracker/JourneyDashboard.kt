/* SPDX-License-Identifier: Apache-2.0
 * TV adaptation of Google Santa Tracker Android card_dashboard.xml, Copyright 2019 Google LLC.
 * The location and both counters stay visible alongside distance and the previous stop.
 * Original art and credits are listed in assets/legal/tracker-art.json. */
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
import kotlin.math.PI
import kotlin.math.sin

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
)

/** Left-hand sidebar in the 1600 × 900 map scene. */
class JourneyDashboard(context: Context, font: Typeface = Typeface.DEFAULT) {
    private val medium = Typeface.create(font, 580, false)
    private val bold = Typeface.create(font, 760, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = context.resources.configuration.locales[0]
        fontFeatureSettings = "tnum"
    }
    private val avatar = context.sprite("avatar_santa")
    private val clock = context.trackerIcon("ic_arrival", 88)
    private val gift = context.trackerIcon("ic_gift", 84)
    private val sleigh = context.sprite("follow_santa")
    private val pin = context.trackerIcon("marker_pin", 88)
    private val frame = RectF(60f, 135f, 484f, 754f)
    private val shape = Path().apply { addRoundRect(frame, 32f, 32f, Path.Direction.CW) }
    private val header = Path().apply {
        moveTo(60f, 135f)
        lineTo(484f, 135f)
        lineTo(484f, 316f)
        cubicTo(379f, 297f, 295f, 345f, 180f, 323f)
        quadTo(107f, 307f, 60f, 321f)
        close()
    }
    private val flight = LinearGradient(
        60f, 140f, 484f, 315f, 0xff124667.toInt(), 0xff007973.toInt(), Shader.TileMode.CLAMP
    )
    private val history = LinearGradient(
        60f, 140f, 484f, 315f, 0xff253d65.toInt(), 0xff53629b.toInt(), Shader.TileMode.CLAMP
    )
    private val destination = RectF()

    fun draw(c: Canvas, data: DashboardData, timeMs: Long) {
        paint.color = 0x25183c4b
        c.drawRoundRect(60f, 143f, 484f, 762f, 32f, 32f, paint)
        paint.color = 0xfffefdf8.toInt()
        c.drawRoundRect(frame, 32f, 32f, paint)
        c.save()
        c.clipPath(shape)
        paint.shader = if (data.browsing) history else flight
        c.drawPath(header, paint)
        paint.shader = null
        val glint = sin(timeMs % 3600L * PI / 1800.0).toFloat()
        star(c, 381f, 174f, 5f + glint)
        star(c, 463f, 264f, 4f - glint)
        icon(c, avatar, 425f, 194f, 118f)
        text(c, data.heading, 90f, 177f, 277f, 23f, 0xffffdd82.toInt(), bold)
        text(c, data.city, 88f, 231f, 348f, 49f, WHITE, bold)
        text(c, data.region, 90f, 282f, 360f, 26f, 0xffdcfffa.toInt(), medium, 19f)
        c.restore()

        paint.color = 0xffdce9e7.toInt()
        for (i in 0..2) {
            val y = 436f + i * 103f
            c.drawRect(91f, y, 453f, y + 1.5f, paint)
        }
        row(c, 384f, clock, 44f, CRANBERRY, data.countdownLabel, data.countdown, 44f, CRANBERRY)
        row(c, 487f, gift, 42f, TEAL, data.giftsLabel, data.gifts, 39f, NAVY)
        row(c, 590f, sleigh, 52f, 0xffffeabe.toInt(), data.distanceLabel, data.distance, 37f, NAVY)
        row(c, 693f, pin, 44f, 0xffd8f3f1.toInt(), data.previousLabel, data.previous, 33f, NAVY)
    }

    private fun row(
        c: Canvas, y: Float, badge: Bitmap, badgeSize: Float, background: Int,
        label: String, value: String, size: Float, color: Int
    ) {
        paint.color = background
        c.drawCircle(119f, y, 30f, paint)
        icon(c, badge, 119f, y, badgeSize)
        text(c, label, 166f, y - 22f, 291f, 22f, 0xff446173.toInt(), medium, 17f)
        text(c, value, 165f, y + 16f, 292f, size, color, bold)
    }

    private fun icon(c: Canvas, image: Bitmap, x: Float, y: Float, height: Float) {
        val h = height / 2f
        val w = h * image.width / image.height
        destination.set(x - w, y - h, x + w, y + h)
        c.drawBitmap(image, null, destination, paint)
    }

    private fun star(c: Canvas, x: Float, y: Float, size: Float) {
        paint.color = 0xffffe4a0.toInt()
        c.drawOval(x - size, y - 1.4f, x + size, y + 1.4f, paint)
        c.drawOval(x - 1.4f, y - size, x + 1.4f, y + size, paint)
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
