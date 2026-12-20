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
 * TV adaptation of Google Santa Tracker Android's destination, factoid and update
 * cards. Bundled postcards replace remote destination photos. The Santa avatar
 * comes from tracker-art.json. Holiday Traditions artwork by Google Santa Tracker
 * Web, Copyright 2015 Google Inc. and 2020 Google LLC. See traditions-sources.json.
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
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.JournalEntry
import com.google.android.apps.santatracker.tracker.JournalKind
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

/** The five-entry journal and the three newest cards beside the moving sleigh. */
internal class JournalPanel(
    context: Context, private val ui: TvText, private val route: SantaRoute,
    private val places: JourneyPlaces, private val mail: JourneyMailbox, private val departure: Instant
) {
    private val sans = context.resources.getFont(R.font.sans)
    private val regular = Typeface.create(sans, 540, false)
    private val bold = Typeface.create(sans, 740, false)
    private val script = context.resources.getFont(R.font.lobster)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = ui.locale
        fontFeatureSettings = "tnum"
    }
    private val house = JourneyHouse()
    private val navy = 0xff103959.toInt()
    private val teal = 0xff00785a.toInt()
    private val gold = 0xffffdc6a.toInt()
    private val light = 0xffd5ecfa.toInt()
    private val title = ui["journey_chronicle"]
    private val news = ui["tracker_santa_update_1"]
    private val fact = ui["tracker_world_facts"]
    private val back = ui["back"] + "   ·   " + ui["close"]
    private val emerald = 0xff16cc82.toInt() // Android trackerPrimary, with dark text for TV.
    private val rowClip = Path().apply { addRoundRect(72f, 0f, 628f, 130f, 16f, 16f, Path.Direction.CW) }
    private val recentClip = Path().apply { addRoundRect(60f, 0f, 484f, 116f, 18f, 18f, Path.Direction.CW) }
    private val cardClip = Path().apply { addRoundRect(239f, 178f, 1361f, 722f, 36f, 36f, Path.Direction.CW) }
    private val visited = ui["tracker_travelogue"]
    private val tvArrival = ui["tracker_arrival"] + " · TV"
    private val number = NumberFormat.getIntegerInstance(ui.locale)
    private val date = DateTimeFormatter.ofPattern("dd MMM  HH:mm:ss", ui.locale)
    private var tvZone = ZoneId.systemDefault()
    private var checkZoneAt = 0L
    private val stickers = listOf("cookie", "santa", "reindeer", "sleigh", "presents")
    private val thumbnails = Thumbnails(context)
    private val bounds = RectF()

    private sealed class Row(val entry: JournalEntry, val file: String, val sample: Int)

    private class City(
        entry: JournalEntry, val ordinal: String, val city: String, val country: String, val status: String,
        val localLabel: String, val localTime: String, val tvTime: String,
        val mailLabel: String?, val picture: Boolean, file: String
    ) : Row(entry, "tracker/postcards/$file", if (picture) 8 else 4)

    private class Fact(entry: JournalEntry, val country: String, val city: String, val stamp: String) :
        Row(entry, "traditions/${entry.factId}.png", 4)

    private class News(entry: JournalEntry, val stamp: String, val body: String, val preview: StaticLayout) :
        Row(entry, "tracker/art/avatar_santa.webp", 1)

    private var rows = emptyList<Row>()
    private var recent = emptyList<Row>()
    private var outgoing = emptyList<Row>()
    private var insertAt = 0L
    private var inserted = 0
    private var current = -1
    private var through = -1
    private var count = ""
    private var detail: StaticLayout? = null

    private fun message(entry: JournalEntry): String {
        val stop = route.stops[entry.stop]
        return when (entry.kind) {
            JournalKind.CITY -> places.name(stop)
            JournalKind.FACT -> ui["${entry.factId}_country_name"]
            JournalKind.TAKEOFF -> ui["tracker_flight_start"]
            JournalKind.CONTINENT -> ui("journey_news_continent", places.name(stop))
            JournalKind.GIFTS -> ui("journey_news_gifts", number.format(entry.gifts))
            JournalKind.NEARBY -> ui["tracker_flight_nearby"]
            JournalKind.HOME -> ui("journey_news_home", places.name(stop))
            JournalKind.LAST_STOP -> ui("journey_news_last", places.name(stop))
            JournalKind.RETURN -> ui["journey_news_return"]
        }
    }

    private fun stamp(entry: JournalEntry) =
        "TV  ·  " + date.format(departure.plusMillis(entry.at).atZone(tvZone))

    fun describe(entry: JournalEntry): String {
        if (entry.kind == JournalKind.CITY) return message(entry)
        val heading = if (entry.kind == JournalKind.FACT) fact else news
        return "$heading · ${message(entry)} · ${stamp(entry)}"
    }

    fun draw(c: Canvas, journal: JourneyJournal, frame: JourneyFrame, home: Int?) {
        if (!journal.open) return
        val size = journal.size
        val visible = minOf(5, size)
        val top = (journal.position - 2).coerceIn(0, size - visible)
        val visiting = if (frame.visiting) frame.stopIndex else -1
        val reached = (if (frame.visiting) frame.stopIndex else frame.stopIndex - 1)
            .coerceIn(0, route.stops.size - 2)
        val now = SystemClock.uptimeMillis()
        if (now >= checkZoneAt) {
            checkZoneAt = now + 1000
            val zone = ZoneId.systemDefault()
            if (zone != tvZone) {
                tvZone = zone
                rows = emptyList()
            }
        }
        // Several entries can have the same location and timestamp. Match the events themselves.
        if (current != visiting || through != reached || rows.size != visible ||
            rows.indices.any { rows[it].entry != journal.entryAt(top + it) }) {
            current = visiting
            through = reached
            count = number.format(through) + " / " + number.format(route.stops.size - 2)
            rows = List(visible) { row(journal.entryAt(top + it)) }
            thumbnails.request(rows)
        }
        val selected = journal.position - top
        if (journal.newsOpen) {
            val item = rows[selected] as? News
            if (item != null) return drawDetail(c, item)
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
            val y = 136f + 142f * i
            val focus = i == selected
            if (focus) box(c, 68f, y - 4f, 632f, y + 134f, 20f, gold)
            when (item) {
                is City -> drawCity(c, item, y, focus, item.entry.stop == home)
                is Fact -> drawFact(c, item, y, focus)
                is News -> drawNews(c, item, y, focus)
            }
        }
        if (size > visible) {
            val track = 698f
            val thumb = maxOf(36f, track * visible / size)
            val y = 136f + (track - thumb) * top / (size - visible)
            box(c, 635f, 136f, 641f, 136f + track, 3f, 0xffc7dae7.toInt())
            box(c, 635f, y, 641f, y + thumb, 3f, JourneyHouse.PURPLE)
        }
    }

    /** A passive window over released entries. Never move or open the journal to update it. */
    fun drawRecent(canvas: Canvas, entries: List<JournalEntry>, home: Int?, now: Long, animate: Boolean) {
        if (entries.size != recent.size || entries.indices.any { entries[it] != recent[it].entry }) {
            val first = recent.firstOrNull()?.entry
            // Only play a forward insertion. A seek or a restored view goes straight to its rows.
            if (animate && first != null && entries.isNotEmpty() && entries.first().at > first.at) {
                insertAt = now
                inserted = entries.indexOf(first).let { if (it < 0) entries.size else it }
                outgoing = recent.drop(entries.size - inserted)
            } else {
                inserted = 0
                outgoing = emptyList()
            }
            recent = entries.map { entry -> recent.firstOrNull { it.entry == entry } ?: row(entry, small = true) }
            if (recent.isNotEmpty()) thumbnails.request(recent)
        }
        val remaining = if (animate && inserted > 0) (1f - (now - insertAt) / 400f).coerceIn(0f, 1f) else 0f
        if (remaining == 0f && inserted > 0) {
            inserted = 0
            outgoing = emptyList()
        }
        canvas.save()
        canvas.clipRect(60f, 382f, 484f, 760f)
        canvas.translate(0f, 382f - 128f * inserted * remaining * remaining)
        for (i in 0 until recent.size + outgoing.size) {
            val item = if (i < recent.size) recent[i] else outgoing[i - recent.size]
            drawRecentRow(canvas, item, home)
            canvas.translate(0f, 128f)
        }
        canvas.restore()
    }

    private fun drawRecentRow(c: Canvas, item: Row, home: Int?) {
        box(c, 60f, 5f, 484f, 121f, 18f, 0x4013314b)
        when (item) {
            is City -> {
                box(c, 60f, 0f, 484f, 116f, 18f, Color.WHITE)
                c.save()
                c.translate(-14f, 4f)
                preview(c, item, 0f, item.entry.stop == home)
                c.restore()
                label(c, item.mailLabel ?: item.status, 207f, 24f, 260f, 22f, teal)
                label(c, item.city, 207f, 58f, 260f, 31f, navy)
                label(c, item.country, 207f, 91f, 260f, 23f, navy, face = regular)
            }
            is Fact -> {
                box(c, 60f, 0f, 484f, 116f, 18f, 0xffd0f4e7.toInt())
                paint.color = Color.WHITE
                c.drawCircle(132f, 58f, 50f, paint)
                thumbnails.get(item.file)?.let {
                    bounds.set(85f, 11f, 179f, 105f)
                    c.drawBitmap(it, null, bounds, paint)
                }
                label(c, fact, 207f, 24f, 260f, 26f, teal, face = script)
                label(c, item.country, 207f, 58f, 260f, 30f, navy)
                label(c, item.city, 207f, 91f, 260f, 23f, navy, face = regular)
            }
            is News -> {
                box(c, 60f, 0f, 484f, 116f, 18f, emerald)
                avatar(c, item, recentClip, 484f, 0f, 103f)
                label(c, news, 78f, 23f, 298f, 23f, navy)
                c.save()
                c.translate(78f, 72f - item.preview.height / 2f)
                item.preview.draw(c)
                c.restore()
            }
        }
    }

    private fun row(entry: JournalEntry, small: Boolean = false): Row {
        val index = entry.stop
        val stop = route.stops[index]
        if (entry.kind == JournalKind.FACT) return Fact(entry, message(entry), places.name(stop), stamp(entry))
        if (entry.kind != JournalKind.CITY) {
            val body = message(entry)
            return News(entry, stamp(entry), body, layout(body, preview = true, small = small))
        }
        val arrival = departure.plusMillis(stop.arrival)
        val zone = places.zone(stop)
        val local = if (zone == ZoneOffset.UTC) "UTC" else ui["journey_local"]
        // The flight destination is visible before arrival. Do not even look up its artwork yet.
        val delivered = (small || index <= through) && mail.delivered(index)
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
        return City(entry, "#" + number.format(index), places.name(stop), places.country(stop), status,
            ui["tracker_arrival"] + " · " + local, date.format(arrival.atZone(zone)),
            date.format(arrival.atZone(tvZone)), kind, key != null, file)
    }

    private fun drawCity(c: Canvas, item: City, y: Float, focus: Boolean, home: Boolean) {
        val ink = if (focus) Color.WHITE else navy
        val detail = if (focus) light else 0xff405e74.toInt()
        val accent = if (focus) gold else if (item.mailLabel == null) JourneyHouse.PURPLE else teal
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
        if (item.mailLabel != null) {
            label(c, item.mailLabel, 146f, y + 111f, 122f, 19f, ink, Paint.Align.CENTER)
        }
    }

    private fun time(c: Canvas, name: String, value: String, y: Float, ink: Int, detail: Int) {
        val width = label(c, value, 612f, y, 204f, 21f, ink, Paint.Align.RIGHT)
        label(c, name, 222f, y, 378f - width, 19f, detail, face = regular)
    }

    private fun drawFact(c: Canvas, item: Fact, y: Float, focus: Boolean) {
        val ink = if (focus) Color.WHITE else navy
        box(c, 72f, y, 628f, y + 130f, 16f, if (focus) JourneyHouse.PURPLE else 0xffd0f4e7.toInt())
        paint.color = Color.WHITE
        c.drawCircle(146f, y + 65f, 55f, paint)
        thumbnails.get(item.file)?.let {
            bounds.set(94f, y + 13f, 198f, y + 117f)
            c.drawBitmap(it, null, bounds, paint)
        }
        label(c, fact, 222f, y + 27f, 390f, 30f, if (focus) gold else teal, face = script)
        label(c, item.country, 222f, y + 66f, 390f, 30f, ink)
        val width = label(c, item.stamp, 612f, y + 104f, 241f, 19f, ink, Paint.Align.RIGHT, regular)
        label(c, item.city, 222f, y + 104f, 378f - width, 20f, ink)
    }

    /** Preserve the Android card's folded corner. The same 320px avatar fits both sizes. */
    private fun avatar(c: Canvas, item: News, clip: Path, right: Float, top: Float, size: Float) {
        val image = thumbnails.get(item.file) ?: return
        c.save()
        c.clipPath(clip)
        bounds.set(right - size, top, right, top + size)
        paint.color = Color.WHITE
        c.drawBitmap(image, null, bounds, paint)
        c.restore()
    }

    private fun drawNews(c: Canvas, item: News, y: Float, focus: Boolean) {
        val ink = if (focus) Color.WHITE else navy
        c.save()
        c.translate(0f, y)
        box(c, 72f, 0f, 628f, 130f, 16f, if (focus) JourneyHouse.PURPLE else emerald)
        avatar(c, item, rowClip, 628f, 0f, 128f)
        label(c, news, 93f, 22f, 402f, 23f, if (focus) gold else navy)
        label(c, item.stamp, 93f, 111f, 402f, 19f, ink)
        c.translate(93f, 67f - item.preview.height / 2f)
        item.preview.paint.color = ink
        item.preview.draw(c)
        c.restore()
    }

    /** Only previews may truncate. Fit even the longest translations in the reader. */
    private fun layout(body: String, preview: Boolean, small: Boolean = false): StaticLayout {
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textLocale = ui.locale
            typeface = regular
            textSize = if (preview) 22f else 42f
            color = navy
        }
        val width = if (small) 298 else if (preview) 402 else 970
        val maxHeight = if (small) 76 else if (preview) 62 else 224
        while (true) {
            val builder = StaticLayout.Builder.obtain(body, 0, body.length, text, width)
                .setUseLineSpacingFromFallbacks(true)
            if (preview) builder.setMaxLines(if (small) 3 else 2).setEllipsize(TextUtils.TruncateAt.END)
            else builder.setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.12f)
            val result = builder.build()
            if (result.height <= maxHeight || text.textSize <= 14f) return result
            text.textSize -= 2f
        }
    }

    private fun drawDetail(c: Canvas, item: News) {
        val body = detail?.takeIf { it.text == item.body }
            ?: layout(item.body, preview = false).also { detail = it }
        c.drawColor(0xb4072133.toInt())
        box(c, 239f, 188f, 1361f, 732f, 36f, 0x66072133)
        box(c, 239f, 178f, 1361f, 722f, 36f, Color.WHITE)
        box(c, 239f, 178f, 1361f, 351f, 36f, emerald)
        c.drawRect(239f, 292f, 1361f, 351f, paint)
        avatar(c, item, cardClip, 1361f, 178f, 244f)
        label(c, news, 300f, 234f, 828f, 52f, navy, face = script)
        label(c, item.stamp, 300f, 305f, 825f, 29f, navy)
        c.save()
        c.translate(315f, 490f - body.height / 2f)
        body.draw(c)
        c.restore()
        paint.color = 0xff91d6cc.toInt()
        for (i in 0..96) c.drawCircle(320f + i * 10, 620f, 2f, paint)
        box(c, 638f, 644f, 962f, 702f, 29f, navy)
        label(c, back, 800f, 673f, 286f, 25f, Color.WHITE, Paint.Align.CENTER)
    }

    private fun preview(c: Canvas, item: City, y: Float, home: Boolean) {
        val pending = item.mailLabel == null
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
        recent = emptyList()
        outgoing = emptyList()
        inserted = 0
        detail = null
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
                    val options = BitmapFactory.Options().apply { inSampleSize = row.sample }
                    val bitmap = try {
                        assets.open(row.file).use {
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
