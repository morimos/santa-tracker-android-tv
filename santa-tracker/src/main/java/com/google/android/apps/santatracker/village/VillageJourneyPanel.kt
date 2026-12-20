/*
 * Copyright 2020 Google LLC
 * Copyright 2026 Christmas Village TV contributors
 * SPDX-License-Identifier: Apache-2.0
 *
 * Native TV adaptation of modvil-tracker, modvil-tracker-stats and modvil-arrow.
 * Only Fullscreen is available until takeoff. The latest local postcard takes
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
import android.graphics.PointF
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
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import kotlin.math.roundToLong

/** The map occupies the upper part of the village's 1600 × 900 viewport. */
internal class VillageJourneyPanel(
    activity: VillageScreen, private val route: SantaRoute, private val mail: JourneyMailbox,
    private val places: JourneyPlaces, private val departure: Instant, lastPicture: Int
) {
    private val ui = activity.ui
    private val stats = VillageJourneyStats(activity)
    private val flight = VillagePostFlight(lastPicture)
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
    private val gold = 0xffffdc6a.toInt()
    private val header = LinearGradient(0f, 0f, 0f, 185f, 0x8c103959.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    private val shade = LinearGradient(0f, 517f, 0f, 600f, Color.TRANSPARENT, 0xdb10263e.toInt(), Shader.TileMode.CLAMP)
    private val chevron = Path().apply {
        moveTo(-18f, -7f)
        lineTo(0f, 10f)
        lineTo(18f, -7f)
    }
    private val number = NumberFormat.getIntegerInstance(ui.locale)
    private val date = DateTimeFormatter.ofPattern("dd MMM", ui.locale)
    private val takeoff by lazy {
        DateTimeFormatter.ofPattern("dd MMM  ·  HH:mm", ui.locale).format(departure.atZone(ZoneId.systemDefault()))
    }
    private val zero = number.format(0)
    private val exploreMap = ui["journey_explore"]
    private val levels = (1..5).map { ui["box_zoom"] + "  ·  $it / 5" }
    private val fullscreen = ui["fullscreen"]
    private val explore = ui["explore"]
    private val cards = ui["journey_cards"]
    private val visited = ui["journey_places"]
    private val follow = ui["journey_return"]
    private var selected: Int? = null
    private var pinName = ""
    private var pinCountry = ""
    private var pinCount = ""
    private val mailbox = image("mailbox.png", 2)
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var wanted: String? = null
    private data class Front(val stop: Int, val image: Bitmap?, val city: String, val date: String)
    @Volatile private var decoded: Front? = null
    private var displayed: Front? = null
    private var lastSample = -1L
    private var seconds = -1L
    private var index = -1
    private var visiting = false
    private var lastCount = -1
    private var reading = false
    private var exploreFocused = false
    private var freeZoom = -1
    private var target = -1
    private var actionLabel = ""
    private var city = ""
    private var country = ""
    private var heading = ""
    private var timer = ""
    private var gifts = ""
    private var distance = ""
    private var count = ""
    private var postcardCity = ""
    private var caption: String? = null
    var description = ""
        private set

    private fun image(file: String, sample: Int): Bitmap? =
        assets.open("tracker/postcards/$file").use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }

    /** Decode off the UI thread. Keep the previous front until the next delivery starts. */
    private fun updatePostcard() {
        lastCount = mail.count
        count = number.format(lastCount)
        val stop = mail.latestPicture
        val key = mail.picture(stop)
        wanted = key
        decoded = null
        if (key == null) {
            displayed = null
            return
        }
        val destination = route.stops[stop]
        val name = places.name(destination)
        postcardCity = name
        val day = date.format(departure.plusMillis(destination.arrival).atZone(places.zone(destination)))
        worker.execute {
            if (wanted != key) return@execute
            val bitmap = try { image("$key.webp", 4) } catch (_: IOException) { null }
            if (wanted == key) decoded = Front(stop, bitmap, name, day)
        }
    }

    fun close() {
        wanted = null
        worker.shutdownNow()
        decoded = null
        displayed = null
    }

    private fun update(frame: JourneyFrame, now: Long, nav: VillageJourneyNav, estimate: String?, hits: List<Int>) {
        val pin = nav.selectedIndex
        val mailboxFocused = nav.mailboxFocused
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
        val zoom = if (nav.center != null) nav.zoom else -1
        val hit = hits.firstOrNull() ?: -1
        val action = when {
            hit < 0 -> ui["box_zoom"]
            hits.size > 1 -> ui["home_choose"]
            mail.delivered(hit) -> ui["read"]
            else -> ui["tracker_arrival"]
        }
        if (moved || delivered || reading != mailboxFocused || caption != estimate || selected != pin ||
            exploreFocused != nav.exploreFocused || zoom != freeZoom || hit != target || action != actionLabel) {
            reading = mailboxFocused
            exploreFocused = nav.exploreFocused
            freeZoom = zoom
            target = hit
            actionLabel = action
            caption = estimate
            selected = pin
            if (zoom >= 0) {
                val location = if (hit < 0) "" else places.name(route.stops[hit]) + " · "
                description = "$exploreMap · ${levels[zoom]} · ${location}OK · $actionLabel · " +
                    ui["journey_map_hold"] + " · " + ui["back"] + " · $follow"
                return
            }
            if (pin != null) {
                val destination = route.stops[pin]
                pinName = places.name(destination)
                pinCountry = places.country(destination)
                pinCount = number.format(pin) + " / " + number.format(mail.deliveredThrough)
                val letter = if (mail.picture(pin) != null) cards else ui["journey_notes"]
                description = "$visited · $pinCount · $pinName · $pinCountry · OK · $letter · ↓ $follow"
                return
            }
            val button = when {
                exploreFocused -> exploreMap
                !reading -> fullscreen
                mail.count == 0 -> ui["postcard_mailbox_empty"]
                else -> ui["postcard_mailbox_label"] + " · $count · $postcardCity"
            }
            val personal = estimate?.let { " · $it" }.orEmpty()
            val hint = if (mail.deliveredThrough > 0) " · ↑ $visited" else ""
            description = "$heading · $city$personal · OK · $button$hint · ↓ $explore"
        }
    }

    private fun header(canvas: Canvas) {
        paint.color = Color.WHITE
        paint.shader = header
        canvas.drawRect(0f, 0f, 1600f, 185f, paint)
        paint.shader = null
    }

    /** Keep the departure date in TV time visible even when the countdown spans several days. */
    fun drawPole(canvas: Canvas, finale: Boolean) {
        header(canvas)
        action(canvas, 628f, 972f, fullscreen, true, false)
        if (!finale) {
            stats.draw(canvas, null, "$zero km", zero, true, ui["journey_pole"], "", takeoff, waiting = true)
        }
        downArrow(canvas, explore)
    }

    fun draw(canvas: Canvas, frame: JourneyFrame, now: Long, nav: VillageJourneyNav,
             estimate: String?, motion: Boolean, anchor: PointF, hits: List<Int>) {
        update(frame, now, nav, estimate, hits)
        flight.update(frame, now, mail.latestPicture, motion, anchor.x, anchor.y)
        header(canvas)
        stats.draw(canvas, estimate, distance, gifts, visiting, city, country, timer)
        postcard(canvas)
        if (freeZoom >= 0) {
            explorationHints(canvas, nav.countdownSeconds)
            return
        }
        val pin = nav.selectedIndex
        if (pin == null) {
            action(canvas, 75f, 475f, exploreMap, exploreFocused, false)
            action(canvas, 628f, 972f, fullscreen, !exploreFocused && !reading, false)
        } else {
            text(canvas, visited, 800f, 73f, 728f, 49f, 0x72103959, script)
            text(canvas, visited, 800f, 69f, 728f, 49f, Color.WHITE, script)
            pinLabel(canvas, pin)
        }
        action(canvas, 1190f, 1517f, cards, pin == null && reading, true)
        if (mail.deliveredThrough > 0) {
            val hint = if (pin == null) "↑  $visited" else pinCount
            val y = if (pin == null) 158f else 126f
            paint.typeface = bold
            paint.textSize = 24f
            val half = paint.measureText(hint).coerceAtMost(560f) / 2f + 22f
            rect(canvas, 800f - half, y - 21f, 800f + half, y + 21f, 22f, navy)
            text(canvas, hint, 800f, y, 560f, 24f, Color.WHITE)
        }
        downArrow(canvas, if (pin == null) explore else follow)
    }

    private fun downArrow(canvas: Canvas, label: String) {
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
        text(canvas, label, 332f, 583f, 231f, 28f, navy)
    }

    private fun explorationHints(c: Canvas, seconds: Int) {
        rect(c, 66f, 44f, 449f, 142f, 27f, navy)
        text(c, "←↑↓→   " + ui["move"], 257f, 73f, 348f, 27f, Color.WHITE)
        text(c, levels[freeZoom], 257f, 112f, 343f, 24f, gold)
        rect(c, 523f, 44f, 1077f, 142f, 27f, Color.WHITE)
        text(c, "OK  ·  $actionLabel", 800f, 73f, 510f, 28f, navy)
        text(c, ui["journey_map_hold"], 800f, 112f, 517f, 24f, 0xff007453.toInt())
        rect(c, 1151f, 44f, 1534f, 142f, 27f, navy)
        text(c, if (seconds == 0) ui["back"] else seconds.toString(), 1343f, 73f, 340f, 28f, gold)
        text(c, follow, 1343f, 112f, 340f, 24f, Color.WHITE)
    }

    /** Keep the selected city distinct from the live stop in the green dashboard. */
    private fun pinLabel(c: Canvas, pin: Int) {
        rect(c, 495f, 323f, 1105f, 405f, 41f, 0x42103959)
        rect(c, 495f, 317f, 1105f, 399f, 41f, gold)
        rect(c, 500f, 322f, 1100f, 394f, 36f, JourneyHouse.PURPLE)
        if (pin > 1) text(c, "←", 539f, 358f, 46f, 36f, Color.WHITE)
        if (pin < mail.deliveredThrough) text(c, "→", 1061f, 358f, 46f, 36f, Color.WHITE)
        text(c, pinName, 758f, 345f, 375f, 31f, Color.WHITE)
        text(c, pinCountry, 758f, 376f, 375f, 22f, Color.WHITE)
        rect(c, 960f, 338f, 1022f, 378f, 20f, gold)
        text(c, "OK", 991f, 358f, 50f, 22f, navy)
    }

    private fun action(c: Canvas, left: Float, right: Float, label: String, focused: Boolean, post: Boolean) {
        val ink = if (focused) Color.WHITE else navy
        rect(c, left, 61f, right, 132f, 36f, 0x3213314b)
        if (focused) rect(c, left - 6, 48f, right + 6, 132f, 42f, gold)
        rect(c, left, 54f, right, 126f, 36f, if (focused) JourneyHouse.PURPLE else Color.WHITE)
        if (post) {
            mailbox?.let {
                c.save()
                c.scale(flight.mailboxScale, flight.mailboxScale, left + 38.5f, 116f)
                bitmap(c, it, left + 10, 64f, 57f)
                c.restore()
            }
            paint.color = 0xff007453.toInt()
            c.drawCircle(right - 2, 68f, 25f, paint)
            text(c, count, right - 2, 68f, 40f, 22f, Color.WHITE)
        } else if (label == exploreMap) {
            paint.color = ink
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            c.drawCircle(left + 37f, 86f, 14f, paint)
            c.drawLine(left + 47f, 96f, left + 60f, 109f, paint)
            paint.style = Paint.Style.FILL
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

    private fun postcard(c: Canvas) {
        val latest = mail.latestPicture
        if (flight.visible) decoded?.takeIf { it.stop == latest }?.let { displayed = it }
        val card = displayed
        // A single card moves from Santa to the preview and then to the envelope.
        // Keep the old image still while the new image is pending or being decoded.
        val moving = card != null && card.stop == latest
        if (moving && !flight.visible) return
        c.save()
        if (moving) {
            c.translate(flight.x, flight.y)
            c.rotate(flight.rotation)
            c.scale(flight.scale, flight.scale)
            c.translate(-1216f, -516f)
        } else c.rotate(3f, 1216f, 516f)
        val fade = moving && flight.alpha < 1f
        if (fade) c.saveLayerAlpha(1090f, 420f, 1348f, 619f, (255f * flight.alpha).toInt())
        rect(c, 1097f, 430f, 1345f, 616f, 10f, 0x3213314b)
        rect(c, 1092f, 423f, 1340f, 609f, 10f, Color.WHITE)
        val photo = card?.image
        if (photo != null) {
            bitmap(c, photo, 1098f, 429f, 236f)
            paint.shader = shade
            c.drawRect(1098f, 517f, 1334f, 603f, paint)
            paint.shader = null
            rect(c, 1107f, 438f, 1200f, 468f, 15f, 0xbd103959.toInt())
            text(c, card.date, 1153f, 453f, 79f, 18f, Color.WHITE)
            text(c, card.city, 1216f, 577f, 218f, 33f, Color.WHITE, script)
        } else {
            mailbox?.let { bitmap(c, it, 1165f, 444f, 102f) }
            text(c, card?.city ?: "$cards · $count", 1216f, 568f, 213f, 24f, navy)
        }
        if (fade) c.restore()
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
