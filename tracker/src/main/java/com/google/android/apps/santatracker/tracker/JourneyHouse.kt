// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.abs

/** The same symbol identifies the chosen city on the map and its arrival card. */
class JourneyHouse {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val house = Path().apply {
        moveTo(-15f, -1f)
        lineTo(0f, -14f)
        lineTo(15f, -1f)
        lineTo(11f, -1f)
        lineTo(11f, 11f)
        lineTo(3f, 11f)
        lineTo(3f, 2f)
        lineTo(-3f, 2f)
        lineTo(-3f, 11f)
        lineTo(-11f, 11f)
        lineTo(-11f, -1f)
        close()
    }

    fun draw(c: Canvas, x: Float, y: Float) {
        c.save()
        c.translate(x, y)
        paint.color = Color.WHITE
        c.drawPath(house, paint)
        c.restore()
    }

    internal fun pin(c: Canvas, anchorX: Float, anchorY: Float, x: Float, y: Float) {
        paint.color = Color.WHITE
        paint.strokeWidth = 7f
        c.drawLine(anchorX, anchorY, x, y, paint)
        paint.color = PURPLE
        paint.strokeWidth = 3f
        c.drawLine(anchorX, anchorY, x, y, paint)
        c.drawCircle(anchorX, anchorY, 5f, paint)
        paint.color = Color.WHITE
        c.drawCircle(x, y, 26f, paint)
        paint.color = PURPLE
        c.drawCircle(x, y, 22f, paint)
        draw(c, x, y)
    }

    companion object { const val PURPLE = 0xff5442ae.toInt() }
}

/** Keep the true geographic anchor. Only offset the badge when the sleigh or a pin is close. */
internal class HomeMarker {
    var x = 0f
        private set
    var y = 0f
        private set
    var anchorX = 0f
        private set
    var anchorY = 0f
        private set

    fun place(px: Float, py: Float, panel: Boolean, focusX: Float, focusY: Float,
              santaX: Float, santaY: Float, waiting: Boolean = false, overview: Boolean = false,
              compact: Boolean = false): Boolean {
        if (px !in 0f..1600f || py !in 0f..900f) return false
        anchorX = px
        anchorY = py
        if (overview) {
            // The summary has no city caption. A badge near Alaska can go below
            // its pin instead of moving left into the totals beside the floe.
            x = px.coerceIn(580f, 1510f)
            y = (py - 44f).coerceIn(188f, 680f)
            if (abs(x - focusX) < 84f && abs(y - focusY) < 72f) y = py + 44f
            return true
        }
        val left = if (panel) 523f else 90f
        x = px.coerceIn(left, 1510f)
        y = (py - 44f).coerceIn(150f, 732f)
        if (compact && x in 388f..1212f) y = y.coerceAtMost(540f)
        if (panel && x > 1160f) y = y.coerceAtMost(482f)
        if (x > 1390f) y = y.coerceAtLeast(251f)
        val nearFocus = abs(x - focusX) < 105f && abs(y - focusY) < 119f
        val nearSanta = abs(x - santaX) < 105f && abs(y - santaY) < 119f
        if (nearFocus || nearSanta) {
            val center = if (nearFocus) focusX else santaX
            x = if (center - 120f >= left) center - 120f else center + 120f
            if (nearFocus && abs(x - santaX) < 105f) x = focusX + 120f
        }
        val caption = calloutCenter(focusX, focusY, panel, home = true)
        if (abs(x - caption) < 236f && abs(y - (focusY + 110f)) < 60f) {
            y = focusY + 46f
        }
        if (panel && x > 1160f) y = y.coerceAtMost(482f)
        // The preflight clock is wider than the in-flight mailbox.
        if (waiting && x > 1084f) y = y.coerceAtLeast(274f)
        return true
    }
}
