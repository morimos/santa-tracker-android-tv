/*
 * Copyright 2020 Google LLC
 * Copyright 2026 Christmas Village TV contributors
 * SPDX-License-Identifier: Apache-2.0
 *
 * Native TV adaptation of modvil-tracker, modvil-tracker-stats and modvil-arrow.
 * Two remote actions replace the Web buttons. The latest local postcard takes
 * the place of external media. Postcard artwork © 2026 Google LLC, CC BY 4.0.
 * See assets/legal/tracker-postcards.json for artwork sources and changes.
 */
package com.google.android.apps.santatracker.village

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.JourneyHouse
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.io.IOException
import java.text.NumberFormat
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import kotlin.math.roundToLong

/** The map occupies the upper part of the village's 1600 × 900 viewport. */
internal class VillageJourneyPanel(
    activity: VillageScreen, private val route: SantaRoute, private val mail: JourneyMailbox,
    private val places: JourneyPlaces, private val departure: Instant
) {
    private val ui = activity.ui
    private val assets = activity.assets
    private val bold = Typeface.create(activity.resources.getFont(R.font.sans), 740, false)
    private val script = activity.resources.getFont(R.font.lobster)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
        strokeJoin = Paint.Join.ROUND
        fontFeatureSettings = "tnum"
    }
    private val box = RectF()
    private val navy = 0xff103959.toInt()
    private val emerald = 0xff00cc81.toInt()
    private val gold = 0xffffdc6a.toInt()
    private val lemon = 0xffeefda5.toInt()
    private val header = LinearGradient(0f, 0f, 0f, 185f, 0x8c103959.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    private val shade = LinearGradient(0f, 517f, 0f, 600f, Color.TRANSPARENT, 0xdb10263e.toInt(), Shader.TileMode.CLAMP)
    private val chevron = Path().apply {
        moveTo(-18f, -7f)
        lineTo(0f, 10f)
        lineTo(18f, -7f)
    }
    private val number = NumberFormat.getIntegerInstance(ui.locale)
    private val date = DateTimeFormatter.ofPattern("dd MMM", ui.locale)
    private val title = ui["santatracker"]
    private val fullscreen = ui["fullscreen"]
    private val explore = ui["explore"]
    private val cards = ui["journey_cards"]
    private val distanceLabel = ui["tracker_distance_travelled"]
    private val giftsLabel = ui["journey_gifts"]
    private val mailbox = image("mailbox.png", 2)
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var wanted: String? = null
    @Volatile private var thumbnail: Bitmap? = null
    private var lastSample = -1L
    private var seconds = -1L
    private var index = -1
    private var visiting = false
    private var lastCount = -1
    private var reading = false
    private var city = ""
    private var country = ""
    private var heading = ""
    private var timerLabel = ""
    private var timer = ""
    private var gifts = ""
    private var distance = ""
    private var count = ""
    private var postcardCity = ""
    private var postcardDate = ""
    var description = ""
        private set

    private fun image(file: String, sample: Int): Bitmap? =
        assets.open("tracker/postcards/$file").use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }

    /** Keep one 300 px front. Decoding it must not block a flight frame or move the mailbox. */
    private fun updatePostcard() {
        lastCount = mail.count
        count = number.format(lastCount)
        val stop = mail.latestPicture
        val key = mail.picture(stop)
        wanted = key
        thumbnail = null
        if (key == null) return
        val destination = route.stops[stop]
        postcardCity = places.name(destination)
        postcardDate = date.format(departure.plusMillis(destination.arrival).atZone(places.zone(destination)))
        worker.execute {
            if (wanted != key) return@execute
            val bitmap = try { image("$key.webp", 4) } catch (_: IOException) { null }
            if (wanted == key) thumbnail = bitmap
        }
    }

    fun close() {
        wanted = null
        worker.shutdownNow()
        thumbnail = null
    }

    private fun update(frame: JourneyFrame, now: Long, mailboxFocused: Boolean) {
        val moved = index != frame.stopIndex || visiting != frame.visiting
        val delivered = lastCount != mail.count
        if (delivered) updatePostcard()
        if (moved) {
            index = frame.stopIndex
            visiting = frame.visiting
            val stop = route.stops[index]
            city = places.name(stop)
            country = if (stop.region == "ZZ") "" else places.country(stop)
            heading = ui[if (visiting) "tracker_current_stop" else "tracker_next_stop"]
            timerLabel = ui[if (visiting) "tracker_departing_in" else "tracker_arriving_in"]
        }
        val tick = (frame.remainingMs + 999L) / 1000L
        if (seconds != tick) {
            seconds = tick
            timer = countdown(frame.remainingMs).drop(1).joinToString(":")
        }
        if (moved || lastSample < 0 || now - lastSample >= 125L) {
            lastSample = now
            gifts = number.format(frame.gifts)
            distance = number.format(frame.distanceKm.roundToLong()) + " km"
        }
        // Keep the description stable while the one-second clock and gift counter run.
        if (moved || delivered || reading != mailboxFocused) {
            reading = mailboxFocused
            val action = when {
                !reading -> fullscreen
                mail.count == 0 -> ui["postcard_mailbox_empty"]
                else -> ui["postcard_mailbox_label"] + " · $count · $postcardCity"
            }
            description = "$heading · $city · OK · $action · ↓ $explore"
        }
    }

    fun draw(canvas: Canvas, frame: JourneyFrame, now: Long, mailboxFocused: Boolean) {
        update(frame, now, mailboxFocused)
        paint.color = Color.WHITE
        paint.shader = header
        canvas.drawRect(0f, 0f, 1600f, 185f, paint)
        paint.shader = null
        text(canvas, title, 800f, 91f, 738f, 49f, 0x72103959, script)
        text(canvas, title, 800f, 87f, 738f, 49f, Color.WHITE, script)
        action(canvas, 75f, 385f, fullscreen, !mailboxFocused, false)
        action(canvas, 1190f, 1517f, cards, mailboxFocused, true)
        statistics(canvas)
        postcard(canvas)
        // The down arrow is a navigation hint. Only the two top actions take focus.
        paint.color = 0x3213314b
        canvas.drawCircle(332f, 515f, 47f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(332f, 512f, 38f, paint)
        canvas.save()
        canvas.translate(332f, 512f)
        paint.color = 0xff509deb.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 7f
        canvas.drawPath(chevron, paint)
        paint.style = Paint.Style.FILL
        canvas.restore()
        text(canvas, explore, 332f, 583f, 231f, 28f, navy)
    }

    private fun action(c: Canvas, left: Float, right: Float, label: String, focused: Boolean, post: Boolean) {
        val ink = if (focused) Color.WHITE else navy
        rect(c, left, 61f, right, 132f, 36f, 0x3213314b)
        if (focused) rect(c, left - 6, 48f, right + 6, 132f, 42f, gold)
        rect(c, left, 54f, right, 126f, 36f, if (focused) JourneyHouse.PURPLE else Color.WHITE)
        if (post) {
            mailbox?.let { bitmap(c, it, left + 10, 64f, 57f) }
            paint.color = 0xff007453.toInt()
            c.drawCircle(right - 2, 68f, 25f, paint)
            text(c, count, right - 2, 68f, 40f, 22f, Color.WHITE)
        } else {
            // The four corners of the Web fullscreen glyph.
            paint.color = ink
            c.save()
            c.translate(left + 41, 90f)
            repeat(4) {
                c.drawRect(-17f, -17f, -3f, -12f, paint)
                c.drawRect(-17f, -17f, -12f, -3f, paint)
                c.rotate(90f)
            }
            c.restore()
        }
        val end = right - if (post) 34f else 15f
        if (focused) {
            rect(c, end - 58, 71f, end, 109f, 19f, gold)
            text(c, "OK", end - 29, 90f, 46f, 21f, navy)
        }
        val start = left + 72f
        val width = end - start - if (focused) 68f else 0f
        text(c, label, start + width / 2f, 90f, width, 27f, ink)
    }

    private fun statistics(c: Canvas) {
        rect(c, 468f, 431f, 1068f, 619f, 21f, 0x3213314b)
        rect(c, 465f, 418f, 1065f, 611f, 21f, emerald)
        rect(c, 465f, 425f, 1065f, 611f, 21f, 0xff007453.toInt())
        paint.color = 0x4dffffff
        c.drawRect(484f, 507f, 1046f, 509f, paint)
        c.drawRect(764f, 439f, 766f, 494f, paint)
        c.drawRect(835f, 520f, 837f, 597f, paint)
        text(c, distanceLabel, 615f, 449f, 267f, 21f, Color.WHITE)
        text(c, distance, 615f, 481f, 267f, 32f, lemon)
        text(c, giftsLabel, 915f, 449f, 267f, 21f, Color.WHITE)
        text(c, gifts, 915f, 481f, 267f, 32f, lemon)
        text(c, heading, 650f, 529f, 330f, 20f, Color.WHITE)
        text(c, city, 650f, if (country.isEmpty()) 573f else 560f, 330f, 33f, lemon)
        text(c, country, 650f, 589f, 330f, 20f, Color.WHITE)
        text(c, timerLabel, 950f, 537f, 195f, 21f, Color.WHITE)
        text(c, timer, 950f, 576f, 195f, 34f, lemon)
    }

    private fun postcard(c: Canvas) {
        c.save()
        c.rotate(3f, 1216f, 516f)
        rect(c, 1097f, 430f, 1345f, 616f, 10f, 0x3213314b)
        rect(c, 1092f, 423f, 1340f, 609f, 10f, Color.WHITE)
        val photo = thumbnail
        if (photo != null) {
            bitmap(c, photo, 1098f, 429f, 236f)
            paint.shader = shade
            c.drawRect(1098f, 517f, 1334f, 603f, paint)
            paint.shader = null
            rect(c, 1107f, 438f, 1200f, 468f, 15f, 0xbd103959.toInt())
            text(c, postcardDate, 1153f, 453f, 79f, 18f, Color.WHITE)
            text(c, postcardCity, 1216f, 577f, 218f, 33f, Color.WHITE, script)
        } else {
            mailbox?.let { bitmap(c, it, 1165f, 444f, 102f) }
            text(c, if (lastCount == 0) "$cards · $count" else postcardCity, 1216f, 568f, 213f, 24f, navy)
        }
        c.restore()
    }

    private fun bitmap(c: Canvas, image: Bitmap, x: Float, y: Float, width: Float) {
        paint.color = Color.WHITE
        box.set(x, y, x + width, y + width * image.height / image.width)
        c.drawBitmap(image, null, box, paint)
    }

    private fun rect(c: Canvas, x: Float, y: Float, r: Float, b: Float, radius: Float, color: Int) {
        paint.color = color
        c.drawRoundRect(x, y, r, b, radius, radius, paint)
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, maxWidth: Float, size: Float, color: Int,
                     face: Typeface = bold) {
        paint.typeface = face
        paint.color = color
        paint.textSize = size
        paint.fitLabel(value, maxWidth)
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }
}
