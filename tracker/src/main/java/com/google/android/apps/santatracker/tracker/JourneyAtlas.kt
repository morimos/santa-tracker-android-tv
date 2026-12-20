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
 * Offline Natural Earth rendering with colors from Google Santa Tracker Web,
 * Copyright 2020 Google LLC, static/src/deps/mapstyles.json.
 */
package com.google.android.apps.santatracker.tracker

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Rect
import android.graphics.Region
import android.graphics.RegionIterator
import java.io.DataInputStream
import java.util.concurrent.ForkJoinPool
import kotlin.math.abs

/** Adapted from TraditionsAtlas. Paths belong to one worker at a time. Publish
 * only complete bitmaps, keeping one global fallback and one oversized detail. */
internal class JourneyAtlas(private val assets: AssetManager) {
    private class Land(val path: Path, val bounds: RectF, val code: Int)
    class Country(val code: String, val center: GeoPoint, val span: Float)
    @Volatile var countries: List<Country> = emptyList()
        private set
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
            countries = countryCenters()
            busy = false
        }
    }

    /** A still map needs another frame if this one used a temporary atlas page. */
    fun draw(c: Canvas, view: JourneyProjection): Boolean {
        val loading = busy
        val page = detail
        // A square centred on Santa covers every angle with the same pixel budget
        // as a normal detail page. Leave slack for travel while the worker renders.
        val pageScale = if (!view.transformed) view.scale else
            view.scale * (ORBIT_SIDE / 2f) / (view.radius + 160f)
        val detailed = pageScale > 2048f / 360
        if (page != null && detailed) {
            // Reproject the current page during continuous zoom. Refresh only near
            // an edge or when magnification would blur the detail substantially.
            val ratio = view.scale / page.scale
            val x = view.x(page.lng)
            val y = view.y(page.lat)
            val dx = page.image.width * ratio / 2f
            val dy = page.image.height * ratio / 2f
            rect.set(x - dx, y - dy, x + dx, y + dy)
            if (rect.contains(view.left, view.top, view.right, view.bottom)) {
                c.drawBitmap(page.image, null, rect, bitmapPaint)
                if (pageScale > 1.32f * page.scale ||
                    !rect.contains(view.left - 64f, view.top - 64f, view.right + 64f, view.bottom + 64f)) {
                    request(view, pageScale)
                    return true
                }
                return loading
            }
        }
        if (detailed) request(view, pageScale)
        val world = overview ?: return true
        val width = 360f * view.scale
        val west = view.x(0.0) - width / 2f
        for (wrap in view.worldAt(view.left)..view.worldAt(view.right)) {
            rect.set(west + wrap * width, view.y(90.0), west + (wrap + 1) * width, view.y(-90.0))
            c.drawBitmap(world, null, rect, bitmapPaint)
        }
        return loading || detailed
    }

    private fun request(view: JourneyProjection, pageScale: Float) {
        if (busy) return
        busy = true
        val lng = longitudeNear(view.lng + (view.pivotX - view.anchorX) / view.scale, 0.0)
        val lat = view.lat - (view.pivotY - 440f) / view.scale
        ForkJoinPool.commonPool().execute {
            val image = if (!view.transformed) render(1984, 1280, lng, lat, pageScale)
                else render(ORBIT_SIDE, ORBIT_SIDE, lng, lat, pageScale)
            detail = Page(image, lng, lat, pageScale)
            busy = false
        }
    }

    private companion object {
        const val ORBIT_SIDE = 1584
    }

    // tools/import-traditions.cjs encodes Natural Earth polygons as outer rings and holes.
    private fun readLand() = DataInputStream(assets.open("traditions/land.bin").buffered()).use { input ->
        require(input.readInt() == 0x4e453530) // NE50
        val result = ArrayList<Land>()
        repeat(input.readInt()) {
            val country = input.readUnsignedShort()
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
                result.add(Land(path, bounds, country))
            }
        }
        result
    }

    // Find an interior label anchor in each country's largest polygon, once on the atlas
    // worker. A bounding-box midpoint alone would put labels in lakes or offshore.
    private fun countryCenters(): List<Country> {
        val scale = 8f
        val matrix = Matrix().apply { setScale(scale, scale) }
        val clip = Region(-1440, -720, 1441, 721)
        val region = Region()
        val path = Path()
        val row = Rect()
        val largest = land.filter { it.bounds.width() >= 1.5f && it.bounds.height() >= 1f }
            .groupBy { it.code }.mapValues { (_, parts) ->
                parts.maxBy { it.bounds.width() * it.bounds.height() }
            }
        return largest.mapNotNull { (country, shape) ->
            val raw = "" + (country shr 8).toChar() + (country and 255).toChar()
            if (raw == "--" || raw == "aq") return@mapNotNull null
            val code = if (raw == "uk") "GB" else raw.uppercase()
            shape.path.transform(matrix, path)
            region.setPath(path, clip)
            val rows = RegionIterator(region)
            var best = 0f
            var anchor: Country? = null
            while (rows.next(row)) {
                val y = row.exactCenterY() / scale
                val span = row.width() / scale
                val score = span * (1f - abs(y - shape.bounds.centerY()) / shape.bounds.height())
                if (score > best) {
                    best = score
                    anchor = Country(code, GeoPoint(-y.toDouble(), row.exactCenterX().toDouble() / scale), span)
                }
            }
            anchor
        }.sortedByDescending { it.span }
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
            stroke.color = 0xffb3ebe4.toInt()
            stroke.strokeWidth = 5f / scale
            for (shape in visible) c.drawPath(shape.path, stroke)
            stroke.color = 0xffcecdc9.toInt()
            stroke.strokeWidth = 1.45f / scale
            for (shape in visible) {
                // Use the original warm neutral fill. Keep the two ice sheets distinct.
                fill.color = when (shape.code) {
                    0x6171, 0x676c -> 0xfff6fbfb.toInt()
                    else -> 0xffede7dc.toInt()
                }
                c.drawPath(shape.path, fill)
                c.drawPath(shape.path, stroke)
            }
            c.restore()
        }
        bitmap.prepareToDraw()
        return bitmap
    }
}
