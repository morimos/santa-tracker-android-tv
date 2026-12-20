// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.atan2
import kotlin.math.hypot

/** Intersect the shortest wrapped screen vector with the area clear of the picker controls. */
internal class HomeMapTarget(px: Float, py: Float, val actionsOpen: Boolean = false) {
    val dx = px - CX
    val dy = py - CY
    private val rightSpace = if (actionsOpen) 240f else 700f
    private val divisor = maxOf(1f, dx / rightSpace, -dx / 240f, dy / 280f, -dy / 280f)
    val clipped = divisor > 1f
    val x = CX + dx / divisor
    val y = CY + dy / divisor
    // At the cursor keep the house above its anchor so even a one-unit pan is visible.
    val houseY = if (hypot(dx, dy) < 70f) minOf(y - 35f, CY - 72f) else y

    companion object {
        const val CX = 800f
        const val CY = 440f
    }
}

/** Candidates use dots instead of the flight's delivered-gift pins. */
internal class HomeMapLayer(private val house: JourneyHouse) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val cursor = Path().apply {
        addCircle(0f, 0f, 23f, Path.Direction.CW)
        moveTo(-38f, 0f)
        lineTo(-14f, 0f)
        moveTo(38f, 0f)
        lineTo(14f, 0f)
        moveTo(0f, -38f)
        lineTo(0f, -14f)
        moveTo(0f, 38f)
        lineTo(0f, 14f)
    }
    private val arrow = Path().apply {
        moveTo(-12f, -15f)
        lineTo(11f, 0f)
        lineTo(-12f, 15f)
    }

    fun drawPoints(c: Canvas, pins: JourneyPins, target: HomeMapTarget) {
        paint.style = Paint.Style.FILL
        pins.draw { index, x, y, scale ->
            if (index != 0 && x in 525f..1540f && y in 112f..748f &&
                !(target.actionsOpen && x > 1084f && y in 146f..704f) &&
                hypot(x - target.x, y - target.houseY) > 32f) {
                paint.color = Color.WHITE
                c.drawCircle(x, y, 7f * scale, paint)
                paint.color = 0xff478486.toInt()
                c.drawCircle(x, y, 4.5f * scale, paint)
            }
        }
        paint.color = Color.WHITE
        paint.strokeWidth = 7f
        c.drawLine(HomeMapTarget.CX, HomeMapTarget.CY, target.x, target.y, paint)
        paint.color = JourneyHouse.PURPLE
        paint.strokeWidth = 3f
        c.drawLine(HomeMapTarget.CX, HomeMapTarget.CY, target.x, target.y, paint)
    }

    fun drawCursor(c: Canvas, target: HomeMapTarget) {
        if (target.clipped) {
            c.save()
            c.translate(target.x, target.y)
            c.rotate(Math.toDegrees(atan2(target.dy, target.dx).toDouble()).toFloat())
            stroke(c, arrow, JourneyHouse.PURPLE)
            c.restore()
        } else {
            house.pin(c, target.x, target.y, target.x, target.houseY)
        }
        c.save()
        c.translate(HomeMapTarget.CX, HomeMapTarget.CY)
        stroke(c, cursor, 0xff103959.toInt())
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        c.drawCircle(0f, 0f, 6f, paint)
        paint.color = 0xff103959.toInt()
        c.drawCircle(0f, 0f, 3f, paint)
        c.restore()
    }

    private fun stroke(c: Canvas, path: Path, color: Int) {
        paint.style = Paint.Style.STROKE
        paint.color = Color.WHITE
        paint.strokeWidth = 10f
        c.drawPath(path, paint)
        paint.color = color
        paint.strokeWidth = 5f
        c.drawPath(path, paint)
    }
}
