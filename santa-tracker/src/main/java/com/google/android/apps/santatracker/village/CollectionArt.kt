// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Android illustrations and credits: assets/legal/collection-sources.json
package com.google.android.apps.santatracker.village

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** Static decorations only. Neither village surface needs access to a family's pictures or scores. */
internal class CollectionArt {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target = RectF()
    private val path = Path()

    fun drawScene(c: Canvas, art: DorfArt, ready: Boolean) {
        if (ready) art.image(c, "bg_finalscore.webp", 0f, 0f, VW.toFloat(), VH.toFloat())
        else c.drawColor(0xff145cb8.toInt())

        // Keep the finish line between the two focus rings. The snow meets the elves' feet.
        ink.color = 0xff9adcef.toInt()
        c.drawOval(-630f, 510f, 1180f, 1220f, ink)
        c.drawOval(450f, 495f, 2220f, 1240f, ink)
        ink.color = 0xffe6faff.toInt()
        c.drawOval(-480f, 574f, 2080f, 1250f, ink)
        pine(c, 81f, 735f, 1.1f)
        pine(c, 198f, 774f, .72f)
        pine(c, 1385f, 729f, .63f)
        pine(c, 1505f, 756f, 1.16f)
        ink.color = 0xffb7e7f6.toInt()
        c.drawOval(587f, 584f, 677f, 604f, ink)
        c.drawOval(920f, 584f, 1010f, 604f, ink)
        if (ready) art.image(c, "penguin_swim_banner.webp", 570f, 264f, 460f, 334f)
    }

    private fun pine(c: Canvas, x: Float, y: Float, scale: Float) {
        c.save()
        c.translate(x, y)
        c.scale(scale, scale)
        ink.color = 0xffb7e7f6.toInt()
        c.drawOval(-59f, -10f, 59f, 10f, ink)
        ink.color = 0xff275776.toInt()
        c.drawRect(-6f, -42f, 6f, 0f, ink)
        for (i in 0..2) {
            val base = -22f - i * 36f
            val radius = 65f - i * 12f
            path.rewind()
            path.moveTo(-radius, base)
            path.lineTo(0f, base - 83f)
            path.lineTo(radius, base)
            path.quadTo(0f, base + 13f, -radius, base)
            ink.color = if (i == 0) 0xff007e89.toInt() else 0xff00a6a4.toInt()
            c.drawPath(path, ink)
            c.save()
            c.clipRect(-radius, base - 83f, radius, base - 42f)
            ink.color = 0xffffffff.toInt()
            c.drawPath(path, ink)
            c.restore()
        }
        c.restore()
    }

    /** Fit the same illustration to the square menu and the wider village cards. */
    fun drawCard(c: Canvas, stop: Stop, bitmap: Bitmap, w: Float, h: Float) {
        c.save()
        val scale = h / 200f
        c.scale(scale, scale)
        val width = w / scale
        if (stop == Stop.PICTURES) {
            // The camera is drawn into the upper right corner of the original avatar.
            target.set(width - 177f, 0f, width, 177f)
            c.drawBitmap(bitmap, null, target, ink)
            c.save()
            c.translate(width * .29f, 81f)
            c.rotate(-12f)
            ink.color = 0xffffffff.toInt()
            c.drawRoundRect(-38f, -39f, 38f, 43f, 4f, 4f, ink)
            ink.color = 0xff81e6ff.toInt()
            c.drawRect(-32f, -33f, 32f, 29f, ink)
            ink.color = 0xffffce39.toInt()
            c.drawCircle(15f, -17f, 8f, ink)
            path.rewind()
            path.moveTo(-32f, 15f)
            path.lineTo(-12f, -11f)
            path.lineTo(9f, 16f)
            path.lineTo(20f, 3f)
            path.lineTo(32f, 19f)
            path.lineTo(32f, 29f)
            path.lineTo(-32f, 29f)
            ink.color = 0xff2866af.toInt()
            c.drawPath(path, ink)
            c.restore()
        } else {
            val half = 70f * bitmap.width / bitmap.height
            target.set(width / 2 - half, 1f, width / 2 + half, 141f)
            c.drawBitmap(bitmap, null, target, ink)
            ink.color = 0xffffdf69.toInt()
            c.drawCircle(width * .16f, 30f, 4f, ink)
            c.drawCircle(width * .84f, 94f, 5f, ink)
        }
        ink.color = if (stop == Stop.PICTURES) 0xff007574.toInt() else 0xffb6264b.toInt()
        c.drawRect(0f, 138f, width, 200f, ink)
        c.restore()
    }
}
