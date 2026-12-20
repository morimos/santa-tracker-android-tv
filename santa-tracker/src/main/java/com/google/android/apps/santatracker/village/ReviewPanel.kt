/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
 * Google Santa Tracker Web artwork © 2020, 2026 Google LLC, CC BY 4.0.
 * See assets/legal/tracker-map.json and tracker-postcards.json for sources and changes. */
package com.google.android.apps.santatracker.village

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.JourneyHouse
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToLong

/** Snapshot after the final delivery. Include the return flight but neither polar stop. */
internal class ReviewStats(
    route: SantaRoute, mail: JourneyMailbox, departure: Instant, locale: Locale, hourUnit: String
) {
    val year = departure.atOffset(ZoneOffset.UTC).year.toString()
    val cities: String
    val gifts: String
    val distance: String
    val duration: String
    val cards: String
    val notes: String

    init {
        val number = NumberFormat.getIntegerInstance(locale)
        val stops = route.stops.size - 2
        val elapsed = route.stops.last().arrival
        val landing = route.at(elapsed)
        cities = number.format(stops)
        gifts = number.format(landing.gifts)
        distance = number.format(landing.distanceKm.roundToLong()) + " km"
        duration = number.format(Duration.ofMillis(elapsed).toHours()) + " " + hourUnit
        cards = number.format(mail.count)
        notes = number.format(stops - mail.count)
    }
}

/** The full map stays visible to the right of the card, between the greeting and the remote hints. */
internal class ReviewPanel(
    activity: VillageScreen, route: SantaRoute, mail: JourneyMailbox, departure: Instant
) {
    private val ui = activity.ui
    private val assets = activity.assets
    private val sans = activity.resources.getFont(R.font.sans)
    private val regular = Typeface.create(sans, 560, false)
    private val bold = Typeface.create(sans, 740, false)
    private val script = activity.resources.getFont(R.font.lobster)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = ui.locale
        fontFeatureSettings = "tnum"
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val navy = 0xff103959.toInt()
    private val red = 0xffe72948.toInt()
    private val teal = 0xff00785a.toInt()
    private val gold = 0xffffdc6a.toInt()
    private val scene = image("map/default2.png", 2)
    private val santa = image("postcards/sticker_santa.png", 2)
    private val card = RectF(60f, 48f, 540f, 852f)
    private val outline = Path().apply { addRoundRect(card, 24f, 24f, Path.Direction.CW) }
    private val bounds = RectF()
    private val title = ui["journey_review"]
    private val greeting = ui["holidays"]
    private val tracker = ui["santatracker"]
    private val actions = listOf(ui["journey_journal"], ui["postcard_mailbox_label"],
        ui["journey_explore"], ui["tracker_world_facts"])
    // Reserve the gaps and padding before sizing the labels in the TV language.
    private val actionWidths = run {
        paint.typeface = bold
        paint.textSize = 26f
        val widths = actions.map { maxOf(180f, paint.measureText(it)) }
        val scale = (980f - 14f * widths.lastIndex - 32f * widths.size) / widths.sum()
        widths.map { it * scale + 32f }
    }
    private val select = ui["select"]
    private val open = ui["open"]
    private val back = ui["back"]
    private val village = ui["village"]

    private class Row(val label: String, val value: String, val icon: Bitmap?)

    private val stats = ReviewStats(route, mail, departure, ui.locale, ui["countdown_hours"])
    private val rows = listOf(
        Row(ui["journey_cities"], stats.cities, image("map/marker.png", 1)),
        Row(ui["journey_gifts"], stats.gifts, image("postcards/sticker_presents.png", 4)),
        Row(ui["tracker_distance_travelled"], stats.distance, image("postcards/sticker_sleigh.png", 4)),
        Row(ui["journey_duration"], stats.duration, null),
        Row(ui["journey_cards"], stats.cards, image("postcards/sticker_reindeer.png", 4)),
        Row(ui["journey_notes"], stats.notes, image("postcards/mailbox.png", 4))
    )
    private val summary = "$title ${stats.year} · " + rows.joinToString(" · ") { it.label + " " + it.value }
    private val finale = "$greeting · $summary · OK $title · $back $village"
    private val descriptions = actions.mapIndexed { i, action ->
        "$action · ${i + 1} / ${actions.size} · ← → $select · OK $open · $back $village · $summary"
    }

    fun description(selected: Int, automatic: Boolean) = if (automatic) finale else descriptions[selected]

    fun draw(c: Canvas, selected: Int, automatic: Boolean) {
        totals(c)
        banner(c, if (automatic) greeting else tracker, if (automatic) red else teal)
        if (automatic) {
            pill(c, 1050f, 802f, 980f, 88f, Color.WHITE)
            hint(c, 590f, 802f, 440f, "OK", title, red)
            hint(c, 1060f, 802f, 446f, back, village, teal)
        } else {
            var x = 560f
            for (i in actions.indices) {
                val width = actionWidths[i]
                action(c, x + width / 2f, width, actions[i], selected == i)
                x += width + 14f
            }
            pill(c, 1050f, 818f, 980f, 68f, Color.WHITE)
            hint(c, 575f, 818f, 284f, "← →", select, teal)
            hint(c, 870f, 818f, 253f, "OK", open, red)
            hint(c, 1134f, 818f, 386f, back, village, teal)
        }
    }

    private fun totals(c: Canvas) {
        paint.color = 0x3213314b
        c.drawRoundRect(63f, 55f, 543f, 859f, 24f, 24f, paint)
        paint.color = Color.WHITE
        c.drawPath(outline, paint)
        c.save()
        c.clipPath(outline)
        bounds.set(card.left, card.top, card.right, card.top + card.width() * scene.height / scene.width)
        c.drawBitmap(scene, null, bounds, paint)
        c.restore()
        // The illustration leaves a dark sky between the fairy lights and the three screens.
        text(c, title, 300f, 93f, 430f, 38f, Color.WHITE)
        text(c, stats.year, 300f, 137f, 400f, 40f, gold, script)
        paint.color = 0xff00cc81.toInt()
        c.drawRect(60f, 330f, 540f, 336f, paint)
        for (i in rows.indices) {
            val row = rows[i]
            val y = 379f + 86f * i
            if (i > 0) {
                paint.color = 0xffdce9e7.toInt()
                c.drawRect(84f, y - 44f, 516f, y - 42f, paint)
            }
            if (row.icon == null) clock(c, y)
            else if (i == 0) {
                paint.color = 0xfffff2cf.toInt()
                c.drawCircle(117f, y, 29f, paint)
                icon(c, row.icon, 117f, y, 39f)
            } else icon(c, row.icon, 117f, y, 66f)
            text(c, row.label, 168f, y - 19f, 348f, 22f, 0xff446173.toInt(), regular, Paint.Align.LEFT)
            text(c, row.value, 167f, y + 14f, 349f, 36f, navy, bold, Paint.Align.LEFT)
        }
    }

    private fun clock(c: Canvas, y: Float) {
        paint.color = 0xffc33345.toInt()
        c.drawCircle(117f, y, 28f, paint)
        paint.color = Color.WHITE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.5f
        c.drawCircle(117f, y, 15f, paint)
        c.drawLine(117f, y - 8f, 117f, y, paint)
        c.drawLine(117f, y, 124f, y + 4f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun banner(c: Canvas, caption: String, outline: Int) {
        paint.typeface = script
        paint.textSize = 68f
        paint.fitLabel(caption, 810f)
        val width = paint.measureText(caption)
        icon(c, santa, 1040f - width / 2f, 96f, 110f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 8f
        text(c, caption, 1115f, 96f, 810f, 68f, outline, script)
        paint.style = Paint.Style.FILL
        text(c, caption, 1115f, 96f, 810f, 68f, Color.WHITE, script)
    }

    private fun action(c: Canvas, x: Float, width: Float, name: String, focused: Boolean) {
        if (focused) pill(c, x, 737f, width + 8f, 74f, gold)
        pill(c, x, 737f, width, 66f, if (focused) JourneyHouse.PURPLE else Color.WHITE)
        text(c, name, x, 737f, width - 32f, 26f, if (focused) Color.WHITE else navy)
    }

    private fun hint(c: Canvas, left: Float, y: Float, width: Float, key: String, label: String, color: Int) {
        paint.typeface = bold
        paint.textSize = 23f
        val w = if (key == "OK") 75f else (paint.measureText(key) + 24f).coerceIn(95f, 152f)
        paint.textSize = 24f
        val room = minOf(width - w - 18f, paint.measureText(label))
        val x = left + (width - w - room - 18f) / 2f
        pill(c, x + w / 2f, y, w, 44f, color)
        text(c, key, x + w / 2f, y, w - 16f, 23f, Color.WHITE)
        text(c, label, x + w + 18f + room / 2f, y, room, 24f, navy)
    }

    private fun pill(c: Canvas, x: Float, y: Float, width: Float, height: Float, color: Int) {
        val r = height / 2f
        val l = x - width / 2f
        paint.color = 0x3213314b
        c.drawRoundRect(l, y - r + 5f, l + width, y + r + 5f, r, r, paint)
        paint.color = color
        c.drawRoundRect(l, y - r, l + width, y + r, r, r, paint)
    }

    private fun image(file: String, sample: Int): Bitmap = assets.open("tracker/$file").use {
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        requireNotNull(BitmapFactory.decodeStream(it, null, options))
    }

    private fun icon(c: Canvas, bitmap: Bitmap, x: Float, y: Float, size: Float) {
        val scale = size / maxOf(bitmap.width, bitmap.height)
        bounds.set(x, y, x, y)
        bounds.inset(-bitmap.width * scale / 2f, -bitmap.height * scale / 2f)
        paint.color = Color.WHITE
        c.drawBitmap(bitmap, null, bounds, paint)
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, width: Float, size: Float, color: Int,
                     face: Typeface = bold, align: Paint.Align = Paint.Align.CENTER) {
        paint.color = color
        paint.typeface = face
        paint.textAlign = align
        paint.textSize = size
        paint.fitLabel(value, width)
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }
}
