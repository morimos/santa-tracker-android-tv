/*
 * Copyright 2019. Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Adapted from Google Santa Tracker Android's TrackerMapFragment. Retain the
 * follow camera, past, next and active pins on a native offline TV canvas.
 */
package com.google.android.apps.santatracker.tracker

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import java.io.DataInputStream
import java.util.concurrent.ForkJoinPool
import kotlin.math.abs
import kotlin.math.sin

/** The host draws the localized callout and remote controls after the map. */
class JourneyMap(context: Context, route: SantaRoute, private val art: SantaArt) {
    private val points = route.mapPoints
    private val atlas = JourneyAtlas(context.assets)
    private val sea = Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, 900f, intArrayOf(
            0xff81dce1.toInt(), 0xff5dcec9.toInt(), 0xff7be0cd.toInt()
        ), null, Shader.TileMode.CLAMP)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trail = Path()
    private val flown = Path()
    private val ahead = Path()
    private var lastReached = 0
    private var camera: JourneyProjection? = null
    private var lastDraw = 0L
    private var dashes: DashPathEffect? = null
    private val focus = PointF()

    /** Read-only logical coordinates of the focused marker until the next draw. */
    fun focusPoint(): PointF = focus

    fun draw(
        c: Canvas, frame: JourneyFrame, selectedIndex: Int?, zoom: Int,
        panelVisible: Boolean, timeMs: Long
    ) {
        val target = selectedIndex?.let { points[it] } ?: frame.position
        val view = JourneyProjection.follow(target, zoom, panelVisible, camera, timeMs - lastDraw)
        if (view.scale != camera?.scale) {
            dashes = DashPathEffect(floatArrayOf(5f / view.scale, 12f / view.scale), 0f)
        }
        camera = view
        lastDraw = timeMs
        focus.set(view.x(target.lng), view.y(target.lat))
        c.drawRect(0f, 0f, 1600f, 900f, sea)
        grid(c, view, zoom)
        atlas.draw(c, view)
        snow(c, timeMs)
        val reached = if (frame.visiting) frame.stopIndex else frame.stopIndex - 1
        drawRoute(c, view, frame, reached)
        pins(c, view, frame, reached, selectedIndex)

        val x = view.x(frame.position.lng)
        val y = view.y(frame.position.lat)
        var santaX = x
        if (selectedIndex != null && abs(x - focus.x) < 100f && abs(y - focus.y) < 108f) {
            // Separate coincident artwork but retain the geographic anchor.
            santaX = focus.x + if (x >= focus.x) 124f else -124f
            line.color = 0xe6ffffff.toInt()
            line.strokeWidth = 3f
            c.drawLine(x, y, santaX, y, line)
        }
        if (santaX in -180f..1780f && y in -180f..1080f) {
            art.drawSanta(c, santaX, y, frame.heading, frame.visiting, timeMs)
        }
        if (selectedIndex != null) art.drawPin(c, focus.x, focus.y, true)
    }

    private fun grid(c: Canvas, view: JourneyProjection, zoom: Int) {
        val spacing = when (zoom) { 0 -> 45; 1 -> 30; 2 -> 15; 3 -> 10; else -> 5 } * view.scale
        fill.color = 0x40ffffff
        var x = view.x(0.0) % spacing
        while (x < 1600f) {
            c.drawLine(x, 0f, x, 900f, fill)
            x += spacing
        }
        var y = view.y(0.0) % spacing
        while (y < 900f) {
            c.drawLine(0f, y, 1600f, y, fill)
            y += spacing
        }
    }

    private fun snow(c: Canvas, timeMs: Long) {
        fill.color = 0x96ffffff.toInt()
        val seconds = (timeMs % 900000L) / 1000f
        for (i in 0 until 54) {
            val x = (i * 977 % 1600) + 10f * sin(seconds * .45f + i)
            val y = (i * 433 + seconds * (11 + i % 9)) % 900f
            c.drawCircle(x, y, 1.3f + i % 4 * .55f, fill)
            if (i % 6 == 0) {
                c.drawLine(x - 5, y, x + 5, y, fill)
                c.drawLine(x, y - 5, x, y + 5, fill)
            }
        }
    }

    private fun drawRoute(c: Canvas, view: JourneyProjection, frame: JourneyFrame, reached: Int) {
        if (lastReached > reached) {
            trail.rewind()
            lastReached = 0
        }
        while (lastReached < reached) {
            arc(trail, points[lastReached], points[lastReached + 1])
            lastReached++
        }
        if (!frame.visiting) {
            flown.rewind()
            ahead.rewind()
            arc(flown, points[reached], frame.position)
            arc(ahead, frame.position, points[frame.stopIndex])
        }
        for (wrap in -1..1) {
            val origin = view.x(0.0) + wrap * 360f * view.scale
            // A wrapped flight may extend past ±180° by one more half-turn.
            if (origin + 360 * view.scale < 0 || origin - 360 * view.scale > 1600) continue
            c.save()
            c.translate(origin, view.y(0.0))
            c.scale(view.scale, view.scale)
            line.color = 0xdbffffff.toInt()
            line.strokeWidth = 5f / view.scale
            c.drawPath(trail, line)
            if (!frame.visiting) c.drawPath(flown, line)
            line.color = 0xffec6657.toInt()
            line.strokeWidth = 2.5f / view.scale
            c.drawPath(trail, line)
            if (!frame.visiting) {
                c.drawPath(flown, line)
                line.pathEffect = dashes
                line.strokeWidth = 4f / view.scale
                line.color = 0xff167d86.toInt()
                c.drawPath(ahead, line)
                line.pathEffect = null
            }
            c.restore()
        }
    }

    // Use the same great-circle interpolation as the live position. Keep a leg
    // continuous over the date line and repeat it with the land on either side.
    private fun arc(path: Path, from: GeoPoint, to: GeoPoint) {
        path.moveTo(from.lng.toFloat(), -from.lat.toFloat())
        if (from.lng == to.lng) {
            path.lineTo(to.lng.toFloat(), -to.lat.toFloat())
            return
        }
        val span = maxOf(abs(to.lat - from.lat), abs(longitudeNear(to.lng, from.lng) - from.lng))
        val samples = maxOf(4, (2 * span).toInt())
        for (i in 1..samples) {
            val p = from.interpolate(to, i.toDouble() / samples)
            path.lineTo(longitudeNear(p.lng, from.lng).toFloat(), -p.lat.toFloat())
        }
    }

    private fun pins(
        c: Canvas, view: JourneyProjection, frame: JourneyFrame, reached: Int, selected: Int?
    ) {
        for (i in 0..frame.stopIndex) {
            if (i == selected || (i == frame.stopIndex && frame.visiting)) continue
            val point = points[i]
            val x = view.x(point.lng)
            val y = view.y(point.lat)
            if (x !in -20f..1620f || y !in 0f..940f) continue
            // Keep the entire history legible at world scale, reserving the
            // original gift pins for the latest stops and the destination.
            if (i >= reached - 2 || view.scale > 40f) {
                art.drawPin(c, x, y, false)
            } else {
                fill.color = 0xffffffff.toInt()
                c.drawCircle(x, y, 4.5f, fill)
                fill.color = 0xffd9483e.toInt()
                c.drawCircle(x, y, 3f, fill)
            }
        }
    }
}

/** Adapted from TraditionsAtlas. Paths belong to one worker at a time. Publish
 * only complete bitmaps, keeping one global fallback and one oversized detail. */
private class JourneyAtlas(private val assets: AssetManager) {
    private class Land(val path: Path, val bounds: RectF, val color: Int)
    private class Page(val image: Bitmap, val lng: Double, val lat: Double, val scale: Float)
    private val land by lazy { readLand() }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()
    @Volatile private var overview: Bitmap? = null
    @Volatile private var detail: Page? = null
    @Volatile private var busy = true

    init {
        ForkJoinPool.commonPool().execute {
            overview = render(2048, 1024, 0.0, 0.0, 2048f / 360)
            busy = false
        }
    }

    fun draw(c: Canvas, view: JourneyProjection) {
        val page = detail
        if (page != null && page.scale == view.scale) {
            val x = view.x(page.lng) - page.image.width / 2f
            val y = view.y(page.lat) - page.image.height / 2f
            if (x <= 0f && y <= 0f && x + page.image.width >= 1600 && y + page.image.height >= 900) {
                c.drawBitmap(page.image, x, y, bitmapPaint)
                if (x > -64f || y > -64f || x + page.image.width < 1664 || y + page.image.height < 964) {
                    request(view)
                }
                return
            }
        }
        if (view.scale > 2048f / 360) request(view)
        val world = overview ?: return
        val halfWidth = 180f * view.scale
        for (wrap in -1..1) {
            val x = view.x(0.0) + wrap * 2 * halfWidth
            rect.set(x - halfWidth, view.y(90.0), x + halfWidth, view.y(-90.0))
            if (rect.left < 1600 && rect.right > 0) c.drawBitmap(world, null, rect, bitmapPaint)
        }
    }

    private fun request(view: JourneyProjection) {
        if (busy) return
        busy = true
        val lng = longitudeNear(view.lng + (800f - view.anchorX) / view.scale, 0.0)
        val lat = view.lat - 10f / view.scale
        ForkJoinPool.commonPool().execute {
            val image = render(1984, 1280, lng, lat, view.scale)
            detail = Page(image, lng, lat, view.scale)
            busy = false
        }
    }

    // tools/import-traditions.cjs encodes Natural Earth polygons as outer rings and holes.
    private fun readLand() = DataInputStream(assets.open("traditions/land.bin").buffered()).use { input ->
        require(input.readInt() == 0x4e453530) // NE50
        val colors = intArrayOf(0xfffff2cf.toInt(), 0xffe6f3c8.toInt(), 0xfffff6dc.toInt(),
            0xfff3f5cb.toInt(), 0xffd6efc5.toInt())
        val result = ArrayList<Land>()
        repeat(input.readInt()) {
            val country = input.readUnsignedShort()
            // The two-letter codes aq and gl mark Antarctica and Greenland.
            val color = if (country == 0x6171 || country == 0x676c) 0xffedfcfb.toInt()
                else colors[country % colors.size]
            repeat(input.readInt()) {
                val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
                repeat(input.readInt()) {
                    val points = input.readInt()
                    path.moveTo(input.readFloat(), -atlasLatitude(input.readFloat()))
                    repeat(points - 1) { path.lineTo(input.readFloat(), -atlasLatitude(input.readFloat())) }
                    path.close()
                }
                val bounds = RectF()
                path.computeBounds(bounds, true)
                result.add(Land(path, bounds, color))
            }
        }
        result
    }

    private fun render(width: Int, height: Int, lng: Double, lat: Double, scale: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        val dx = (width / 2f + 5) / scale
        val dy = (height / 2f + 5) / scale
        val cy = -lat.toFloat()
        for (wrap in -1..1) {
            val cx = lng.toFloat() + wrap * 360f
            if (cx - dx > 180 || cx + dx < -180) continue
            c.save()
            c.translate(width / 2f, height / 2f)
            c.scale(scale, scale)
            c.translate(-cx, -cy)
            // Avoid painting a coastal halo over the adjacent half of Russia.
            c.clipRect(-180f, -90f, 180f, 90f)
            val visible = land.filter { it.bounds.intersects(cx - dx, cy - dy, cx + dx, cy + dy) }
            stroke.color = 0xffa4ede1.toInt()
            stroke.strokeWidth = 7f / scale
            for (shape in visible) c.drawPath(shape.path, stroke)
            stroke.color = 0xffa5c9b0.toInt()
            stroke.strokeWidth = 1.2f / scale
            for (shape in visible) {
                fill.color = shape.color
                c.drawPath(shape.path, fill)
                c.drawPath(shape.path, stroke)
            }
            c.restore()
        }
        bitmap.prepareToDraw()
        return bitmap
    }
}
