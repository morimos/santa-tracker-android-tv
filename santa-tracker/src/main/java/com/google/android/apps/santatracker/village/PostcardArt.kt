/*
 * Copyright 2026 Google LLC. Licensed under the Apache License, Version 2.0.
 * Native TV adaptation of modvil-tracker-postcard.js and its stylesheet.
 * Local itinerary dates and a reindeer stamp replace the Web date table and branding.
 * Artwork credits in tracker-postcards.json.
 */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

/** Only keep three decoded fronts. Rapid scrolling replaces the pending request. */
internal class PostcardImages(private val assets: AssetManager) {
    private val worker = Executors.newSingleThreadExecutor()
    private val cache = LruCache<String, Bitmap>(3)
    @Volatile private var wanted: String? = null

    fun image(file: String) = assets.open("tracker/postcards/$file").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }

    fun request(key: String?) {
        if (key == wanted) return
        wanted = key
        if (key == null || cache.get(key) != null) return
        worker.execute {
            if (wanted == key) cache.put(key, image("$key.webp"))
        }
    }

    fun get(key: String) = cache.get(key)

    fun close() {
        wanted = null
        worker.shutdownNow()
        cache.evictAll()
    }
}

/** Draw in local 864 × 648 card coordinates. Text shaping is cached until the stop changes. */
internal class PostcardArt(
    private val ui: TvText, private val route: SantaRoute, private val places: JourneyPlaces,
    private val departure: Instant, private val mail: JourneyMailbox,
    private val images: PostcardImages, private val sans: Typeface, private val script: Typeface
) {
    private val bold = Typeface.create(sans, 700, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
    }
    private val paper = RadialGradient(415f, 298f, 552f,
        intArrayOf(0xffefe4cf.toInt(), 0xffeadbc2.toInt(), 0xffe3d3b7.toInt()),
        floatArrayOf(0f, .68f, 1f), Shader.TileMode.CLAMP)
    private val shade = LinearGradient(0f, 448f, 0f, 642f, Color.TRANSPARENT, 0xd0000000.toInt(), Shader.TileMode.CLAMP)
    private val face = Path().apply { addRoundRect(6f, 6f, 858f, 642f, 8f, 8f, Path.Direction.CW) }
    private val box = RectF()
    private val stamp = images.image("postcard_stamp.png")
    private val postmark = images.image("postcard_postmark.png")
    private val stickers = listOf("cookie", "santa", "reindeer", "sleigh", "presents")
        .map { images.image("sticker_$it.png") }
    private val address = listOf("name", "street", "city").map { ui["postcard_recipient_$it"] }
    private val arc = Path().apply { addArc(494f, 164f, 600f, 270f, 165f, 210f) }
    private val ink = 0xff2f2923.toInt()
    private val rule = 0x889e8a6e.toInt()
    private var prepared = -1
    private var city = ""
    private var country = ""
    private var month = ""
    private var day = ""
    private var year = ""
    private var date = ""
    private var message = ""
    private var next = ""
    private var note = false
    private var variant = 0
    private lateinit var body: StaticLayout
    private lateinit var onward: StaticLayout
    private val empty = layout(ui["postcard_mailbox_empty"], 676, 285, 39)
    var description = ""
        private set

    fun prepare(index: Int) {
        if (index == prepared) return
        prepared = index
        if (index == 0) {
            description = ui["postcard_mailbox_empty"]
            return
        }
        val stop = route.stops[index]
        val key = mail.picture(index)
        city = places.name(stop)
        country = places.country(stop)
        val local = departure.plusMillis(stop.arrival).atZone(places.zone(stop))
        month = DateTimeFormatter.ofPattern("MMM", ui.locale).format(local).uppercase(ui.locale)
        day = DateTimeFormatter.ofPattern("d", ui.locale).format(local)
        year = local.year.toString()
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(ui.locale, "MMMd")
        date = DateTimeFormatter.ofPattern(pattern, ui.locale).format(local)
        note = key == null
        variant = mail.noteVariant(index)
        message = if (key != null) ui["postcard_note_$key"]
            else ui["postcard_fallback_note_$variant"].replace("{city}", city)
        next = if (index + 1 == route.stops.lastIndex) "" else
            ui["postcard_next_stop"].replace("{city}", places.name(route.stops[index + 1]))
        description = "$city · $country · $message $next"
        body = if (note) layout(message, 704, 319, 35) else layout(message, 394, 374, 28)
        onward = layout(next, if (note) 480 else 394, 88, 23)
    }

    private fun layout(s: String, width: Int, height: Int, size: Int): StaticLayout {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = sans
            textLocale = ui.locale
        }
        var result: StaticLayout
        var px = size
        do {
            p.textSize = px--.toFloat()
            result = StaticLayout.Builder.obtain(s, 0, s.length, p, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setUseLineSpacingFromFallbacks(true)
                .setLineSpacing(0f, 1.05f).build()
        } while (result.height > height && px > 0)
        return result
    }

    private fun block(c: Canvas, layout: StaticLayout, x: Float, y: Float) {
        c.save()
        c.translate(x, y)
        layout.draw(c)
        c.restore()
    }

    fun label(c: Canvas, text: String, x: Float, y: Float, width: Float, size: Float,
              color: Int = Color.WHITE, font: Typeface = bold) {
        paint.color = color
        paint.textSize = size
        paint.typeface = font
        paint.fitLabel(text, width)
        c.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    fun bitmap(c: Canvas, image: Bitmap, x: Float, y: Float, width: Float) {
        val h = width * image.height / image.width
        box.set(x, y, x + width, y + h)
        paint.color = Color.WHITE
        c.drawBitmap(image, null, box, paint)
    }

    fun front(c: Canvas, key: String) {
        paint.color = Color.WHITE
        c.drawRoundRect(0f, 0f, 864f, 648f, 10f, 10f, paint)
        c.save()
        c.clipPath(face)
        val image = images.get(key)
        if (image != null) bitmap(c, image, 6f, 6f, 852f)
        else {
            c.drawColor(0xff075b59.toInt())
            bitmap(c, stickers[3], 334f, 220f, 196f)
        }
        paint.shader = shade
        c.drawRect(6f, 448f, 858f, 642f, paint)
        paint.shader = null
        paint.textAlign = Paint.Align.LEFT
        label(c, city, 34f, 555f, 783f, 54f, Color.WHITE, script)
        label(c, country, 36f, 608f, 780f, 27f)
        paint.textAlign = Paint.Align.CENTER
        c.restore()
    }

    fun back(c: Canvas) {
        paint.shader = paper
        c.drawRoundRect(0f, 0f, 864f, 648f, 9f, 9f, paint)
        paint.shader = null
        paint.color = rule
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        c.drawRoundRect(19f, 19f, 845f, 629f, 4f, 4f, paint)
        paint.strokeWidth = 1f
        c.drawRoundRect(25f, 25f, 839f, 623f, 3f, 3f, paint)
        paint.style = Paint.Style.FILL
        when {
            prepared == 0 -> block(c, empty, 94f, (648f - empty.height) / 2)
            note -> {
                block(c, body, 80f, (434f - body.height) / 2)
                bitmap(c, stickers[variant - 1], 78f, 409f, 151f)
                block(c, onward, 305f, 414f)
                label(c, ui["postcard_santa_signature"], 548f, 532f, 476f, 42f, ink, script)
                label(c, "$city  ·  $country  ·  $date", 432f, 592f, 735f, 23f, ink)
            }
            else -> {
                paint.strokeWidth = 2f
                c.drawLine(477f, 55f, 477f, 593f, paint)
                val top = (648f - body.height - onward.height - 96f) / 2
                block(c, body, 55f, top)
                if (next.isNotEmpty()) block(c, onward, 55f, top + body.height + 16f)
                label(c, ui["postcard_santa_signature"], 252f, 648f - top - 31f, 390f, 40f, ink, script)
                for ((i, line) in address.withIndex()) {
                    val y = 392f + i * 72f
                    paint.color = rule
                    c.drawLine(508f, y + 23f, 810f, y + 23f, paint)
                    label(c, line, 659f, y, 298f, 27f, ink, sans)
                }
                postage(c)
            }
        }
    }

    private fun postage(c: Canvas) {
        bitmap(c, stamp, 680f, 51f, 130f)
        bitmap(c, stickers[2], 707f, 87f, 76f)
        // The circular cancellation on the original 965 × 562 sheet is at (683.5, 282.5).
        c.save()
        c.translate(153f, 0f)
        bitmap(c, postmark, 331f, 128f, 305f)
        paint.color = 0xff443a32.toInt()
        paint.letterSpacing = .06f
        paint.typeface = bold
        paint.textSize = 17f
        val title = city.uppercase(ui.locale)
        paint.fitLabel(title, 185f)
        c.drawTextOnPath(title, arc, 0f, 0f, paint)
        paint.letterSpacing = 0f
        label(c, month, 547f, 205f, 84f, 17f, ink)
        label(c, day, 547f, 228f, 80f, 21f, ink)
        label(c, year, 547f, 281f, 77f, 16f, ink)
        c.restore()
    }
}
