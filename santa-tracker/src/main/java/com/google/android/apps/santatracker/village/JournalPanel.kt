/*
 * Copyright 2019. Google LLC
 * Copyright 2026 Christmas Village TV contributors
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
 * TV adaptation of Google Santa Tracker Android's card_destination.xml and
 * DestinationViewHolder. Bundled postcards replace remote destination photos.
 * Google Santa Tracker Web artwork © 2026 Google LLC, CC BY 4.0.
 * See assets/legal/tracker-postcards.json for artwork sources and changes.
 */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.util.LruCache
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.JourneyHouse
import com.google.android.apps.santatracker.tracker.JourneyJournal
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.io.IOException
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** The five visible destinations occupy the left side of the tracker's 1600 × 900 canvas. */
internal class JournalPanel(
    context: Context, private val ui: TvText, private val route: SantaRoute,
    private val places: JourneyPlaces, private val mail: JourneyMailbox, private val departure: Instant
) {
    private val sans = context.resources.getFont(R.font.sans)
    private val regular = Typeface.create(sans, 540, false)
    private val bold = Typeface.create(sans, 740, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = ui.locale
        fontFeatureSettings = "tnum"
    }
    private val house = JourneyHouse()
    private val navy = 0xff103959.toInt()
    private val teal = 0xff00785a.toInt()
    private val gold = 0xffffdc6a.toInt()
    private val light = 0xffd5ecfa.toInt()
    private val title = ui["journey_journal"]
    private val visited = ui["tracker_travelogue"]
    private val tvArrival = ui["tracker_arrival"] + " · TV"
    private val number = NumberFormat.getIntegerInstance(ui.locale)
    private val date = DateTimeFormatter.ofPattern("dd MMM  HH:mm:ss", ui.locale)
    private var tvZone = ZoneId.systemDefault()
    private var checkZoneAt = 0L
    private val stickers = listOf("cookie", "santa", "reindeer", "sleigh", "presents")
    private val thumbnails = Thumbnails(context)
    private val bounds = RectF()

    private class Row(
        val index: Int, val ordinal: String, val city: String, val country: String, val status: String,
        val localLabel: String, val localTime: String, val tvTime: String,
        val kind: String?, val picture: Boolean, val file: String
    )

    private var rows = emptyList<Row>()
    private var current = -1
    private var through = -1
    private var count = ""

    fun draw(c: Canvas, journal: JourneyJournal, frame: JourneyFrame, home: Int?) {
        if (!journal.open) return
        val newest = journal.newest
        val top = minOf(newest, maxOf(5, journal.selected + 2))
        val visiting = if (frame.visiting) frame.stopIndex else -1
        val inFlight = newest == frame.stopIndex && !frame.visiting
        val reached = if (!inFlight && mail.delivered(newest)) newest else newest - 1
        val now = SystemClock.uptimeMillis()
        if (now >= checkZoneAt) {
            checkZoneAt = now + 1000
            val zone = ZoneId.systemDefault()
            if (zone != tvZone) {
                tvZone = zone
                rows = emptyList()
            }
        }
        if (rows.firstOrNull()?.index != top || current != visiting || through != reached) {
            current = visiting
            through = reached
            count = number.format(through) + " / " + number.format(route.stops.size - 2)
            rows = List(minOf(5, top)) { row(top - it) }
            thumbnails.request(rows)
        }

        val bottom = 140f + rows.size * 142f
        box(c, 63f, 53f, 650f, bottom, 24f, 0x4013314b)
        box(c, 60f, 48f, 647f, bottom - 5f, 24f, 0xffe6f1f7.toInt())
        box(c, 60f, 48f, 647f, 125f, 24f, navy)
        c.drawRect(60f, 84f, 647f, 125f, paint)
        label(c, title, 86f, 86f, 341f, 35f, Color.WHITE)
        label(c, visited, 535f, 70f, 188f, 18f, light, Paint.Align.CENTER, regular)
        label(c, count, 535f, 99f, 188f, 25f, Color.WHITE, Paint.Align.CENTER)
        for (i in rows.indices) {
            val item = rows[i]
            drawRow(c, item, 136f + 142f * i, item.index == journal.selected, item.index == home)
        }
        if (newest > rows.size) {
            val track = 698f
            val thumb = maxOf(36f, track * rows.size / newest)
            val y = 136f + (track - thumb) * (newest - top) / (newest - rows.size)
            box(c, 635f, 136f, 641f, 136f + track, 3f, 0xffc7dae7.toInt())
            box(c, 635f, y, 641f, y + thumb, 3f, JourneyHouse.PURPLE)
        }
    }

    private fun row(index: Int): Row {
        val stop = route.stops[index]
        val arrival = departure.plusMillis(stop.arrival)
        val zone = places.zone(stop)
        val local = if (zone == ZoneOffset.UTC) "UTC" else ui["journey_local"]
        // The flight destination is visible before arrival. Do not even look up its artwork yet.
        val delivered = index <= through && mail.delivered(index)
        val key = if (delivered) mail.picture(index) else null
        val status = when {
            !delivered -> ui["tracker_next_stop"]
            index == current -> ui["tracker_current_stop"]
            else -> ui["home_visited"]
        }
        val kind = when {
            !delivered -> null
            key != null -> ui["home_postcard"]
            else -> ui["home_note"]
        }
        val file = when {
            !delivered -> "sticker_sleigh.png"
            key != null -> "$key.webp"
            else -> "sticker_" + stickers[mail.noteVariant(index) - 1] + ".png"
        }
        return Row(index, "#" + number.format(index), places.name(stop), places.country(stop), status,
            ui["tracker_arrival"] + " · " + local, date.format(arrival.atZone(zone)),
            date.format(arrival.atZone(tvZone)), kind, key != null, file)
    }

    private fun drawRow(c: Canvas, item: Row, y: Float, focus: Boolean, home: Boolean) {
        val ink = if (focus) Color.WHITE else navy
        val detail = if (focus) light else 0xff405e74.toInt()
        val accent = if (focus) gold else if (item.kind == null) JourneyHouse.PURPLE else teal
        if (focus) box(c, 69f, y - 3f, 631f, y + 133f, 19f, gold)
        box(c, 72f, y, 628f, y + 130f, 16f, if (focus) JourneyHouse.PURPLE else Color.WHITE)
        preview(c, item, y, home)
        label(c, item.city, 222f, y + 23f, 317f, 28f, ink)
        label(c, item.ordinal, 612f, y + 23f, 64f, 21f, detail, Paint.Align.RIGHT)
        val statusWidth = label(c, item.status, 612f, y + 53f, 191f, 20f, accent, Paint.Align.RIGHT)
        label(c, item.country, 222f, y + 53f, 378f - statusWidth, 21f, detail, face = regular)
        paint.color = if (focus) 0x40ffffff else 0xffdce9f1.toInt()
        c.drawRect(222f, y + 68f, 612f, y + 70f, paint)
        time(c, item.localLabel, item.localTime, y + 85f, ink, detail)
        time(c, tvArrival, item.tvTime, y + 111f, ink, detail)
        if (item.kind != null) {
            label(c, item.kind, 146f, y + 111f, 122f, 19f, ink, Paint.Align.CENTER)
        }
    }

    private fun time(c: Canvas, name: String, value: String, y: Float, ink: Int, detail: Int) {
        val width = label(c, value, 612f, y, 204f, 21f, ink, Paint.Align.RIGHT)
        label(c, name, 222f, y, 378f - width, 19f, detail, face = regular)
    }

    private fun preview(c: Canvas, item: Row, y: Float, home: Boolean) {
        val pending = item.kind == null
        val center = y + if (pending) 65f else 54f
        box(c, 86f, center - 46f, 206f, center + 46f, 8f, if (pending) light else 0xfff5e8cb.toInt())
        if (!pending && !item.picture) {
            // A ruled note with the same sticker the viewer will find in the mailbox.
            box(c, 94f, center - 37f, 198f, center + 37f, 4f, Color.WHITE)
            for (line in 0..2) {
                val top = center - 20f + line * 14f
                box(c, 102f, top, if (line == 0) 150f else 132f, top + 4f, 2f, 0xffa4bac8.toInt())
            }
        }
        val image = thumbnails.get(item.file)
        if (image != null) {
            if (item.picture) bounds.set(90f, center - 42f, 202f, center + 42f)
            else {
                val scale = (if (pending) 84f else 56f) / maxOf(image.width, image.height)
                val x = if (pending) 146f else 166f
                val cy = if (pending) center else center + 6f
                bounds.set(x, cy, x, cy)
                bounds.inset(-image.width * scale / 2f, -image.height * scale / 2f)
            }
            paint.color = Color.WHITE
            c.drawBitmap(image, null, bounds, paint)
        }
        if (home) {
            paint.color = Color.WHITE
            c.drawCircle(102f, center - 26f, 21f, paint)
            paint.color = JourneyHouse.PURPLE
            c.drawCircle(102f, center - 26f, 18f, paint)
            house.draw(c, 102f, center - 25f)
        }
    }

    private fun box(c: Canvas, left: Float, top: Float, right: Float, bottom: Float, r: Float, color: Int) {
        paint.color = color
        c.drawRoundRect(left, top, right, bottom, r, r, paint)
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, width: Float, size: Float, color: Int,
                      align: Paint.Align = Paint.Align.LEFT, face: Typeface = bold): Float {
        paint.typeface = face
        paint.textAlign = align
        paint.color = color
        paint.textSize = size
        val measured = paint.measureText(text)
        if (measured > width) paint.textSize *= width / measured
        c.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
        return minOf(width, measured)
    }

    fun close() {
        rows = emptyList()
        thumbnails.close()
    }

    /** Keep one pending viewport during key repeat. Never decode a full postcard on the UI thread. */
    private class Thumbnails(context: Context) {
        private val assets = context.assets
        private val cache = LruCache<String, Bitmap>(12)
        private var worker: ThreadPoolExecutor? = null
        @Volatile private var wanted: List<Row>? = null

        fun get(file: String): Bitmap? = cache.get(file)

        fun request(rows: List<Row>) {
            wanted = rows
            val executor = worker ?: ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                ArrayBlockingQueue<Runnable>(1), ThreadPoolExecutor.DiscardOldestPolicy()).also { worker = it }
            executor.execute {
                for (row in rows) {
                    if (wanted !== rows) return@execute
                    if (cache.get(row.file) != null) continue
                    val options = BitmapFactory.Options().apply { inSampleSize = if (row.picture) 8 else 4 }
                    val bitmap = try {
                        assets.open("tracker/postcards/" + row.file).use {
                            BitmapFactory.decodeStream(it, null, options)
                        }
                    } catch (_: IOException) {
                        null // The stop, times and delivery status remain usable without a preview.
                    } ?: continue
                    synchronized(cache) {
                        if (wanted === rows) cache.put(row.file, bitmap)
                    }
                }
            }
        }

        fun close() {
            wanted = null
            worker?.shutdownNow()
            worker = null
            synchronized(cache) { cache.evictAll() }
        }
    }
}
