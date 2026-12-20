/* SPDX-License-Identifier: Apache-2.0
 * Adapted from Google Santa Tracker Android, Copyright 2019 Google LLC.
 * SantaMarker.kt and PresentMarker.kt now draw on a TV canvas with camera-relative headings.
 * Layering, motion and markers adapted from Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Graphics CC BY 4.0. See assets/legal/tracker-{art,map}.json for sources and changes. */
package com.google.android.apps.santatracker.tracker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.util.Xml
import androidx.core.graphics.PathParser
import org.xmlpull.v1.XmlPullParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.abs

/** Clockwise from north. Keyframes follow santa-santa.scss in the pinned Web source. */
internal object MarkerMotion {
    // SantaMarker.setMovingIcon uses the bearing of the camera relative to true north.
    fun direction(heading: Double, bearing: Float = 0f): Int {
        if (!heading.isFinite() || !bearing.isFinite()) return 4
        val angle = ((heading - bearing) % 360.0 + 360.0) % 360.0
        return (angle / 45.0).roundToInt() % 8
    }

    fun chimney(heading: Double) = (abs(heading) % 2).toInt()

    private val stops = intArrayOf(0, 600, 1200, 1800, 2400, 3300, 3900, 4800, 5400, 6000)
    private val rider = intArrayOf(0, -3, 3, -2, 2, -6, 7, -3, 3, 0)
    private val sled = intArrayOf(0, -4, 4, -3, 3, -7, 8, -4, 4, 0)

    fun lift(timeMs: Long, outer: Boolean): Float {
        val t = Math.floorMod(timeMs, 6000L).toInt()
        var i = 0
        while (stops[i + 1] <= t) i++
        val phase = (t - stops[i]).toDouble() / (stops[i + 1] - stops[i])
        val eased = (1 - cos(PI * phase)) * 0.5
        val y = if (outer) sled else rider
        return (y[i] + (y[i + 1] - y[i]) * eased).toFloat()
    }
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

internal fun Context.mapImage(name: String, sample: Int = 1): Bitmap =
    assets.open("tracker/map/$name").use {
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        requireNotNull(BitmapFactory.decodeStream(it, null, options))
    }

/** The TV uses a 1600 × 900 logical canvas. Decode the artwork once per tracker visit. */
class SantaArt(context: Context) {
    private class Layers(val back: Bitmap, val santa: Bitmap, val front: Bitmap)
    private val flying = listOf("n", "ne", "e", "se", "s", "sw", "w", "nw").map { dir ->
        fun layer(part: String) = context.mapImage("sleigh-$dir-$part.webp")
        Layers(layer("back"), layer("santa"), layer("front"))
    }
    private val effects = context.mapImage("effects.webp")
    private val pin = context.mapImage("marker.png")
    private val pole = context.mapImage("northpole.png")
    private val gifts = arrayOf("blue", "purple", "yellow", "red", "green").map {
        context.sprite(it + "_100")
    }
    private val present = JourneyPresents()
    private val chimney = Array(2) { i ->
        val source = ImageDecoder.createSource(context.assets, "tracker/map/chimney$i.gif")
        val image = ImageDecoder.decodeDrawable(source) { decoder, _, _ -> decoder.setTargetSampleSize(2) }
        (image as AnimatedImageDrawable).apply {
            repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            setBounds(0, 0, intrinsicWidth, intrinsicHeight)
        }
    }
    private var running: AnimatedImageDrawable? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bounds = RectF()
    private val shadow = PorterDuffColorFilter(0x30153946, PorterDuff.Mode.SRC_IN)

    fun pause() {
        running?.stop()
        running = null
    }

    private fun image(c: Canvas, bitmap: Bitmap, x: Float, y: Float, width: Float, alpha: Int = 255) {
        val h = width * bitmap.height / bitmap.width / 2f
        bounds.set(x - width / 2, y - h, x + width / 2, y + h)
        paint.alpha = alpha
        c.drawBitmap(bitmap, null, bounds, paint)
    }

    /** The home iceberg is centered. Other markers use their tip as the anchor. */
    fun drawPin(c: Canvas, x: Float, y: Float, selected: Boolean, home: Boolean, scale: Float) {
        if (home) {
            image(c, pole, x, y, if (selected) 128f else 104f)
            return
        }
        val width = if (selected) 42f else 24f * scale
        if (selected) {
            paint.color = 0xff007258.toInt()
            c.drawCircle(x, y, 10f, paint)
            paint.color = Color.WHITE
            c.drawCircle(x, y, 6f, paint)
        }
        image(c, pin, x, y - width * .6f, width)
    }

    /** Android's 60% destination marker. Cities use the pin tip, the iceberg uses its center. */
    internal fun drawNext(c: Canvas, x: Float, y: Float, pole: Boolean) {
        if (pole) image(c, this.pole, x, y, 104f, 153)
        else image(c, pin, x, y - 34f * .6f, 34f, 153)
    }

    /** Draw behind Santa so each parcel emerges from the sleigh or chimney. */
    internal fun drawPresents(c: Canvas, x: Float, y: Float, visiting: Boolean, zoom: Int, timeMs: Long,
                              view: JourneyProjection) {
        for (slot in 0 until JourneyPresents.SLOTS) {
            if (!present.sample(slot, timeMs, visiting, zoom)) continue
            val bitmap = gifts[present.sprite]
            val width = present.size * bitmap.width / maxOf(bitmap.width, bitmap.height)
            // Project the parcel's path with the map but keep its own tumble and shadow.
            val cx = x + view.projectX(present.dx, present.dy)
            val cy = y + view.projectY(present.dx, present.dy)
            c.save()
            c.rotate(present.angle, cx, cy)
            paint.colorFilter = shadow
            image(c, bitmap, cx + 1f, cy + 3f, width, present.alpha)
            paint.colorFilter = null
            image(c, bitmap, cx, cy, width, present.alpha)
            c.restore()
        }
    }

    fun drawSanta(c: Canvas, x: Float, y: Float, heading: Double, visiting: Boolean, timeMs: Long,
                  bearing: Float = 0f) {
        if (visiting) {
            // The chimney is tied to this visit, even when the camera rotates.
            val current = chimney[MarkerMotion.chimney(heading)]
            if (running !== current) {
                pause()
                running = current
                current.start()
            }
            c.save()
            // Some Android TV 11 renderers ignore the offset and size of GIF drawable
            // bounds. Use the same logical rectangle on both software and hardware canvases.
            c.translate(x - 76f, y - 66f)
            c.scale(152f / current.intrinsicWidth, 132f / current.intrinsicHeight)
            current.draw(c)
            c.restore()
            return
        }
        if (running != null) pause()
        val layers = flying[MarkerMotion.direction(heading, bearing)]
        val body = y + MarkerMotion.lift(timeMs, true) * 1.6f
        val rider = y + MarkerMotion.lift(timeMs, false) * 1.6f
        val width = 102f * .85f * 1.6f
        paint.colorFilter = shadow
        image(c, layers.back, x + 4f, body + 7f, width)
        image(c, layers.santa, x + 4f, rider + 7f, width)
        image(c, layers.front, x + 4f, body + 7f, width)
        paint.colorFilter = null
        image(c, layers.back, x, body, width)
        image(c, layers.santa, x, rider, width)
        image(c, effects, x, rider + 126f * .42f * 1.6f, 126f * .52f * 1.6f)
        image(c, layers.front, x, body, width)
    }
}
