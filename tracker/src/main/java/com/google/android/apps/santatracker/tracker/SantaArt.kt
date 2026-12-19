/* SPDX-License-Identifier: Apache-2.0
 * Adapted from Google Santa Tracker Android, Copyright 2019 Google LLC.
 * SantaMarker.kt and PresentMarker.kt now draw on a north-up TV canvas.
 * Graphics CC BY 4.0. See assets/legal/tracker-art.json for sources and changes. */
package com.google.android.apps.santatracker.tracker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.Xml
import androidx.core.graphics.PathParser
import org.xmlpull.v1.XmlPullParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Degrees clockwise from north. The original delivery loop advances every six 17 ms ticks. */
internal object MarkerMotion {
    fun direction(heading: Double): Int {
        if (!heading.isFinite()) return 0
        val angle = (heading % 360.0 + 360.0) % 360.0
        return (angle / 45.0).roundToInt() % 8
    }

    fun delivery(timeMs: Long): Int = (Math.floorMod(timeMs, 816L) / 102L).toInt()
}

internal fun Context.sprite(name: String): Bitmap =
    assets.open("tracker/art/$name.webp").use { requireNotNull(BitmapFactory.decodeStream(it)) }

/** The four archived icons use solid, untransformed paths. Rasterize once at double TV size. */
internal fun Context.trackerIcon(name: String, height: Int): Bitmap {
    val ns = "http://schemas.android.com/apk/res/android"
    val parser = Xml.newPullParser()
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    return assets.open("tracker/art/$name.xml").use { input ->
        parser.setInput(input, null)
        parser.nextTag()
        parser.require(XmlPullParser.START_TAG, null, "vector")
        val width = parser.getAttributeValue(ns, "viewportWidth").toFloat()
        val scale = height / parser.getAttributeValue(ns, "viewportHeight").toFloat()
        val bitmap = Bitmap.createBitmap((width * scale).roundToInt(), height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            parser.require(XmlPullParser.START_TAG, null, "path")
            fill.color = Color.parseColor(parser.getAttributeValue(ns, "fillColor"))
            val path = PathParser.createPathFromPathData(parser.getAttributeValue(ns, "pathData"))
            canvas.drawPath(requireNotNull(path), fill)
        }
        bitmap
    }
}

/** Logical coordinates are relative to the 1600 × 900 map. */
class SantaArt(context: Context) {
    private val flying = listOf("n", "ne", "e", "se", "s", "sw", "w", "nw")
        .map { context.sprite("santa_$it") }
    private val delivering = List(8) { context.sprite("marker_santa_presents${it + 1}") }
    private val gifts = listOf("blue", "purple", "yellow", "red", "green")
        .map { context.sprite("${it}_100") }
    private val pin = context.trackerIcon("marker_pin", 68)
    private val activePin = context.trackerIcon("marker_pin_active", 96)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bounds = RectF()

    /** The bottom tip of the ribbon pin is the geographic point. */
    fun drawPin(c: Canvas, x: Float, y: Float, selected: Boolean) {
        val image = if (selected) activePin else pin
        if (selected) {
            paint.color = 0x30114d56
            c.drawOval(x - 16f, y - 5f, x + 16f, y + 5f, paint)
            paint.color = 0xfffcfff5.toInt()
            c.drawCircle(x, y, 5f, paint)
        }
        bounds.set(x - image.width / 4f, y - image.height / 2f, x + image.width / 4f, y)
        paint.alpha = 255
        c.drawBitmap(image, null, bounds, paint)
    }

    /** Keep the sleigh and chimney centered on the same point during a landing. */
    fun drawSanta(c: Canvas, x: Float, y: Float, heading: Double, visiting: Boolean, timeMs: Long) {
        val direction = MarkerMotion.direction(heading)
        val image = if (visiting) delivering[MarkerMotion.delivery(timeMs)] else flying[direction]
        val width = if (visiting) 150f else 146f
        val halfHeight = width * image.height / image.width / 2f
        val lift = if (visiting) 0f else 4f * sin((timeMs % 2600L) * PI / 1300.0).toFloat()
        val ground = y + halfHeight + if (visiting) 0f else 12f
        paint.color = 0x32174456
        c.drawOval(x - 59f, ground - 8f, x + 59f, ground + 8f, paint)
        drawGifts(c, x, y, direction, visiting, timeMs)
        bounds.set(x - width / 2f, y - halfHeight + lift, x + width / 2f, y + halfHeight + lift)
        paint.alpha = 255
        c.drawBitmap(image, null, bounds, paint)
    }

    // The original scattered markers across a Google Maps viewport. Keep the trail close to
    // the sled so presents never point to a distant stop when the TV map is zoomed out.
    private fun drawGifts(c: Canvas, x: Float, y: Float, direction: Int, visiting: Boolean, timeMs: Long) {
        val angle = direction * PI / 4.0
        val dx = sin(angle).toFloat()
        val dy = -cos(angle).toFloat()
        for (i in gifts.indices) {
            val age = Math.floorMod(timeMs + i * 780L, 3900L)
            if (age >= 1850L) continue
            val t = age / 1850f
            val side = if (i % 2 == 0) 1f else -1f
            val px = if (visiting) x + side * (55 + 105 * t)
                else x - dx * (45 + 110 * t) + dy * side * 32 * t
            val py = if (visiting) y - 32 - 62 * t + 190 * t * t
                else y - dy * (45 + 110 * t) + 108 * t * t
            val size = 10f - 3f * t
            bounds.set(px - size, py - size, px + size, py + size)
            paint.alpha = (255f * ((1f - t) * 3f).coerceIn(0f, 1f)).roundToInt()
            c.save()
            c.rotate(side * (15f + 48f * t), px, py)
            c.drawBitmap(gifts[i], null, bounds, paint)
            c.restore()
        }
    }
}
