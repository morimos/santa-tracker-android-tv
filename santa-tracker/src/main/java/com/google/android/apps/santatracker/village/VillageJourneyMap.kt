// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Typeface
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.GeoPoint
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.JourneyHouse
import com.google.android.apps.santatracker.tracker.JourneyMap
import com.google.android.apps.santatracker.tracker.SantaArt
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.text.NumberFormat

/** Owned by the visible village preview. The host supplies the same frame used by its stats. */
internal class VillageJourneyMap(
    activity: VillageScreen, private val route: SantaRoute, private val places: JourneyPlaces
) {
    private val art = SantaArt(activity)
    private val sans = activity.resources.getFont(R.font.sans)
    private val map = JourneyMap(activity, route, art, activity.ui.locale, sans)
    val zoomLevel get() = map.level
    private val reticle = ExplorerReticle()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(sans, 740, false)
        textLocale = activity.ui.locale
        textAlign = Paint.Align.CENTER
    }
    private val number = NumberFormat.getIntegerInstance(activity.ui.locale)
    private var count = 0
    private var more = ""

    fun draw(canvas: Canvas, frame: JourneyFrame, now: Long, effects: Boolean, anchor: PointF,
             selectedIndex: Int? = null, center: GeoPoint? = null, zoom: Int = 2,
             hits: List<Int> = emptyList()) {
        val waiting = frame.stopIndex == 0
        val explorer = if (waiting) null else center
        val selected = when {
            waiting -> null
            explorer != null -> hits.firstOrNull()
            else -> selectedIndex
        }
        val level = if (explorer != null) zoom else if (JourneyTime.rate > 1) 0 else 2
        canvas.save()
        // Crop the 1600 × 900 compact camera without stretching the geography. Its usual
        // sleigh anchor at y=330 now sits at y=250, between the header and the action row.
        canvas.clipRect(0f, 0f, 1600f, 678f)
        val crop = 80f
        canvas.translate(0f, -crop)
        map.draw(canvas, frame, selectedIndex = selected, zoom = level, explorer = explorer,
            panelVisible = false, timeMs = now, automatic = effects, presents = effects,
            showPole = !waiting || frame.remainingMs > LAUNCH_WINDOW_MS,
            compact = true, villagePreview = true)
        canvas.restore()
        val focus = map.focusPoint()
        anchor.set(focus.x, focus.y - crop)
        if (explorer != null) {
            reticle.draw(canvas, 250f, selected != null)
            if (selected != null) target(canvas, selected, hits.size)
        }
    }

    /** The purple label belongs to the cursor. The green dashboard still follows Santa. */
    private fun target(c: Canvas, index: Int, size: Int) {
        val city = route.stops[index]
        if (size != count) {
            count = size
            more = if (count > 1) "+" + number.format(count - 1) else ""
        }
        val gold = 0xffffdc6a.toInt()
        ink.color = gold
        c.drawRoundRect(530f, 313f, 1070f, 393f, 40f, 40f, ink)
        ink.color = JourneyHouse.PURPLE
        c.drawRoundRect(535f, 318f, 1065f, 388f, 35f, 35f, ink)
        val x = if (count > 1) 758f else 800f
        val width = if (count > 1) 375f else 460f
        label(c, places.name(city), x, 340f, width, 31f, Color.WHITE)
        label(c, places.country(city), x, 370f, width, 22f, Color.WHITE)
        if (count > 1) {
            ink.color = gold
            c.drawRoundRect(960f, 332f, 1045f, 374f, 21f, 21f, ink)
            label(c, more, 1002f, 353f, 72f, 25f, 0xff103959.toInt())
        }
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, width: Float, size: Float, color: Int) {
        ink.color = color
        ink.textSize = size
        ink.fitLabel(text, width)
        c.drawText(text, x, y - (ink.ascent() + ink.descent()) / 2f, ink)
    }

    fun close() {
        map.releaseDetail()
        art.pause()
    }
}
