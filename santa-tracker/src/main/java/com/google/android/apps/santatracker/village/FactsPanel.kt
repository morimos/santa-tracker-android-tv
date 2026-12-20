/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
 * Holiday Traditions artwork and text from Google Santa Tracker Web.
 * Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * See assets/legal/traditions-sources.json and languages-sources.json. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.JourneyFacts
import java.util.concurrent.Executors

/** The arrival badge and the reader share one illustration on the 1600 × 900 tracker canvas. */
internal class FactsPanel(context: Context, private val ui: TvText) {
    private val assets = context.assets
    private val globe = assets.traditionImage("icon")
    private val worker = Executors.newSingleThreadExecutor()
    private val images = LruCache<String, Bitmap>(2)
    @Volatile private var wanted: String? = null
    private val bounds = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
    }
    private val sans = context.resources.getFont(R.font.sans)
    private val bold = Typeface.create(sans, 720, false)
    private val script = context.resources.getFont(R.font.lobster)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textLocale = ui.locale
        typeface = sans
        textSize = 32f
        color = NAVY
    }
    private val title = ui["tracker_world_facts"]
    private val previous = "←   " + ui["traditions-prev"]
    private val next = ui["traditions-next"] + "   →"
    private val read = ui["traditions_scroll"]
    private val back = ui["back"] + "   ·   " + ui["close"]
    private var current: String? = null
    private var country = ""
    private var count = -1
    private var progress = ""
    private lateinit var body: StaticLayout
    private var lastLine = 0
    var scroll = 0
    var description = ""
        private set

    /** Prepare the accessibility text before the next draw, including after a saved-state restore. */
    fun prepare(facts: JourneyFacts) {
        val id = facts.selected
        if (count == facts.count && current == id) return
        current = id
        count = facts.count
        progress = "$count / ${facts.total}"
        country = if (id == null) ui["scene_traditions"] else ui["${id}_country_name"]
        val message = if (id == null) ui["journey_facts_empty"] else ui["${id}_tradition"]
        body = StaticLayout.Builder.obtain(message, 0, message.length, text, 688)
            .setLineSpacing(0f, 1.13f).setUseLineSpacingFromFallbacks(true).build()
        lastLine = (0 until body.lineCount).firstOrNull {
            body.height - body.getLineTop(it) <= VIEWPORT
        } ?: body.lineCount - 1
        scroll = scroll.coerceIn(0, lastLine)
        description = buildString {
            append("$title · $progress · $country. $message")
            if (count > 1) append(" · $previous · $next")
            if (lastLine > 0) append(" · $read")
            append(" · $back")
        }
    }

    fun move(lines: Int) {
        scroll = (scroll + lines).coerceIn(0, lastLine)
    }

    fun draw(canvas: Canvas, facts: JourneyFacts, preview: String?) {
        if (facts.open) {
            prepare(facts)
            reader(canvas, facts)
        } else if (preview != null) {
            // Leave the mailbox, menu and all map controls in place during the brief arrival.
            box(canvas, 1170f, 246f, 1528f, 518f, 24f, 0x40103959)
            box(canvas, 1170f, 240f, 1528f, 512f, 24f, Color.WHITE)
            box(canvas, 1170f, 240f, 1528f, 299f, 24f, TEAL)
            canvas.drawRect(1170f, 274f, 1528f, 299f, paint)
            label(canvas, title, 1349f, 269f, 319f, 34f, Color.WHITE, script)
            image(canvas, artwork(preview), 1349f, 381f, 140f)
            label(canvas, ui["${preview}_country_name"], 1349f, 478f, 316f, 28f, NAVY)
        }
    }

    private fun reader(c: Canvas, facts: JourneyFacts) {
        c.drawColor(0xb4072133.toInt())
        box(c, 137f, 99f, 1463f, 815f, 36f, 0x66072133)
        box(c, 137f, 89f, 1463f, 805f, 36f, Color.WHITE)
        box(c, 137f, 89f, 1463f, 202f, 36f, TEAL)
        c.drawRect(137f, 160f, 1463f, 202f, paint)
        image(c, globe, 210f, 146f, 96f)
        label(c, title, 532f, 144f, 543f, 50f, Color.WHITE, script)
        // The newest card is on the left. A white ring tracks selection as new countries unlock.
        for (i in 1..facts.total) {
            val x = 854f + 391f * (i - 1) / maxOf(1, facts.total - 1)
            if (i == facts.position) {
                paint.color = Color.WHITE
                c.drawCircle(x, 146f, 10f, paint)
                paint.color = TEAL
                c.drawCircle(x, 146f, 7.5f, paint)
            }
            paint.color = if (i <= count) GOLD else 0x55ffffff
            c.drawCircle(x, 146f, 5f, paint)
        }
        box(c, 1278f, 116f, 1424f, 176f, 30f, GOLD)
        label(c, progress, 1351f, 146f, 122f, 30f, NAVY)

        paint.color = 0xffe6f8f6.toInt()
        c.drawCircle(414f, 450f, 218f, paint)
        image(c, artwork(current), 414f, 450f, if (current == null) 248f else 434f)
        val top = 450f - (103f + minOf(body.height, VIEWPORT)) / 2f
        label(c, country, 1038f, top + 32f, 688f, 51f, NAVY)
        paint.color = 0xff91d6cc.toInt()
        for (i in 0..68) c.drawCircle(698f + i * 10, top + 79f, 2f, paint)
        story(c, top + 103f)

        paint.color = 0xffdaeeeb.toInt()
        c.drawRect(176f, 700f, 1424f, 702f, paint)
        val slots = 1 + (if (count > 1) 2 else 0) + (if (lastLine > 0) 1 else 0)
        val step = minOf(402f, 1268f / slots)
        var x = 800f - (slots - 1) * step / 2f
        if (count > 1) {
            label(c, previous, x, 753f, step - 24f, 26f, TEAL)
            x += step
            label(c, next, x, 753f, step - 24f, 26f, TEAL)
            x += step
        }
        if (lastLine > 0) {
            label(c, read, x, 753f, step - 24f, 26f, TEAL)
            x += step
        }
        box(c, x - 143f, 724f, x + 143f, 782f, 29f, NAVY)
        label(c, back, x, 753f, 250f, 25f, Color.WHITE)
    }

    /** Scroll by whole lines. Glyph heights may vary even within the same paragraph. */
    private fun story(c: Canvas, top: Float) {
        val offset = body.getLineTop(scroll)
        var end = scroll + 1
        while (end < body.lineCount && body.getLineTop(end + 1) - offset <= VIEWPORT) end++
        c.save()
        c.translate(694f, top)
        c.clipRect(0, 0, body.width, body.getLineTop(end) - offset)
        c.translate(0f, -offset.toFloat())
        body.draw(c)
        c.restore()
        if (lastLine > 0) {
            val unit = VIEWPORT.toFloat() / body.height
            val thumb = VIEWPORT * unit
            val y = top + (VIEWPORT - thumb) * scroll / lastLine
            box(c, 1405f, top, 1413f, top + VIEWPORT, 4f, 0xffdaeeeb.toInt())
            box(c, 1405f, y, 1413f, y + thumb, 4f, TEAL)
        }
    }

    /** The tracker redraws on each tick. Never display a previous country's image while loading. */
    private fun artwork(id: String?): Bitmap {
        if (id == null) return globe
        if (wanted != id) {
            wanted = id
            if (images.get(id) == null) worker.execute {
                if (wanted == id) {
                    val bitmap = assets.traditionImage(id)
                    if (wanted == id) images.put(id, bitmap)
                }
            }
        }
        return images.get(id) ?: globe
    }

    fun close() {
        wanted = null
        worker.shutdownNow()
        images.evictAll()
    }

    private fun box(c: Canvas, left: Float, top: Float, right: Float, bottom: Float, r: Float, color: Int) {
        paint.color = color
        c.drawRoundRect(left, top, right, bottom, r, r, paint)
    }

    private fun image(c: Canvas, bitmap: Bitmap, x: Float, y: Float, size: Float) {
        bounds.set(x, y, x, y)
        bounds.inset(-size / 2f, -size / 2f)
        paint.color = Color.WHITE
        c.drawBitmap(bitmap, null, bounds, paint)
    }

    private fun label(c: Canvas, value: String, x: Float, y: Float, limit: Float, size: Float,
                      color: Int, face: Typeface = bold) {
        paint.color = color
        paint.typeface = face
        paint.textSize = size
        paint.fitLabel(value, limit)
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private companion object {
        const val VIEWPORT = 342
        const val TEAL = 0xff00785a.toInt()
        const val NAVY = 0xff103959.toInt()
        const val GOLD = 0xffffdc6a.toInt()
    }
}
