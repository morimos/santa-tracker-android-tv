/* SPDX-License-Identifier: Apache-2.0
 * Google Santa Tracker Web, Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * The native belts, frame and gears follow static/scenes/postcard/sass and js/scene.js.
 * Original images and TV crops are listed in assets/legal/postcard-sources.json. */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.animation.PathInterpolator

/** Design coordinates are relative to the centre of the 900 × 550 Web frame. */
internal class PostcardStudioArt(private val assets: AssetManager, studio: PostcardStudio) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val dest = RectF()
    private val ease = PathInterpolator(.25f, .1f, .25f, 1f)
    private val sprite = image("sprite")
    private val backgrounds = image("bgs-small")
    private val characters = image("fgs-small")
    private val bg = Belt("bg", studio.background)
    private val fg = Belt("fg", studio.character)

    private fun image(name: String) = assets.open("postcard/$name.png").use {
        requireNotNull(BitmapFactory.decodeStream(it)).apply { density = Bitmap.DENSITY_NONE }
    }

    /** Keep only the selected layers and, during a transition, their outgoing neighbours. */
    private inner class Belt(private val prefix: String, initial: Int) {
        var index = initial
        var current = image(prefix + index)
        var outgoing: Bitmap? = null
        var offset = 0f
        var angle = 0f
        var step = 0
        private var startAngle = 0f
        private var started = 0L

        fun change(to: Int, delta: Int, now: Long) {
            val next = image(prefix + to)
            index = to
            outgoing = current
            current = next
            startAngle = angle
            started = now
            step = delta
        }

        fun advance(now: Long, animate: Boolean) {
            if (outgoing == null) return
            val fraction = if (animate) ((now - started).toFloat() / PostcardStudio.SLIDE_MS)
                .coerceIn(0f, 1f) else 1f
            offset = step * (1f - ease.getInterpolation(fraction))
            // A wheel turns once per ten active seconds in the reference.
            angle = (startAngle + 18f * fraction) % 360f
            if (fraction == 1f) outgoing = null
        }
    }

    fun move(key: StudioKey, studio: PostcardStudio, now: Long) {
        if (key.dx != 0) bg.change(studio.background, key.dx, now)
        if (key.dy != 0) fg.change(studio.character, key.dy, now)
    }

    fun settle() {
        bg.advance(0L, false)
        fg.advance(0L, false)
    }

    /** Always export the final two layers, without the factory, bevel or TV controls. */
    fun snapshot(): Bitmap = Bitmap.createBitmap(850, 500, Bitmap.Config.ARGB_8888).also {
        val c = Canvas(it)
        c.drawBitmap(bg.current, 0f, 0f, null)
        c.drawBitmap(fg.current, 0f, 0f, null)
    }

    fun draw(c: Canvas, now: Long): Boolean {
        val animate = ValueAnimator.areAnimatorsEnabled()
        bg.advance(now, animate)
        fg.advance(now, animate)
        environment(c)
        belts(c)
        fill(c, -440f, -265f, 460f, 285f, 0x26000000)
        fill(c, -450f, -275f, 450f, 275f, Color.WHITE)
        c.save()
        c.clipRect(-425f, -250f, 425f, 250f)
        val x = bg.offset * 850f - 425f
        val y = fg.offset * 500f - 250f
        bg.outgoing?.let { c.drawBitmap(it, x - bg.step * 850f, -250f, paint) }
        c.drawBitmap(bg.current, x, -250f, paint)
        fg.outgoing?.let { c.drawBitmap(it, -425f, y - fg.step * 500f, paint) }
        c.drawBitmap(fg.current, -425f, y, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 20f
        paint.color = 0x1a000000
        c.drawRect(-425f, -250f, 425f, 250f, paint)
        paint.style = Paint.Style.FILL
        c.restore()
        return bg.outgoing != null || fg.outgoing != null
    }

    fun preview(c: Canvas) {
        dest.set(205f, 48f, 1395f, 748f)
        paint.color = Color.WHITE
        c.drawRect(189f, 32f, 1411f, 764f, paint)
        c.drawBitmap(bg.current, null, dest, paint)
        c.drawBitmap(fg.current, null, dest, paint)
    }

    private fun fill(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        paint.color = color
        c.drawRect(l, t, r, b, paint)
    }

    private fun belts(c: Canvas) {
        fill(c, -800f, -97f, 800f, 97f, 0xffb0d0e1.toInt())
        fill(c, -800f, -62f, 800f, 62f, 0xff77787b.toInt())
        for (i in -4..4) {
            val position = i + bg.offset
            val x = if (position < 0f) -450f + position * 140f else 450f + (position - 1f) * 140f
            val u = ((bg.index + PostcardStudio.COUNT + i) % PostcardStudio.COUNT) * 140
            source.set(u, 0, u + 140, 140)
            dest.set(x, -70f, x + 140f, 70f)
            c.drawBitmap(backgrounds, source, dest, paint)
        }
        fill(c, -87f, -420f, 87f, 480f, 0xffa7a9ac.toInt())
        fill(c, -67f, -420f, 67f, 480f, Color.WHITE)
        // Fit a full figure above the remote legend and keep the original thumbnail proportions.
        for (i in -3..3) {
            val position = i + fg.offset
            val y = if (position < 0f) -275f + position * 103f else 275f + (position - 1f) * 103f
            val v = ((fg.index + PostcardStudio.COUNT + i) % PostcardStudio.COUNT) * 118
            source.set(0, v, 200, v + 118)
            dest.set(-87.3f, y, 87.3f, y + 103f)
            c.drawBitmap(characters, source, dest, paint)
        }
    }

    private fun part(c: Canvas, u: Int, v: Int, w: Int, h: Int, x: Float, y: Float, rotation: Float = 0f) {
        source.set(u, v, u + w, v + h)
        dest.set(x, y, x + w, y + h)
        c.save()
        c.rotate(rotation, dest.centerX(), dest.centerY())
        c.drawBitmap(sprite, source, dest, paint)
        c.restore()
    }

    private fun environment(c: Canvas) {
        c.drawColor(0xffc7eafc.toInt())
        val blue = 0xffb0d0e1.toInt()
        fill(c, -800f, 440f, 800f, 480f, blue)
        for (x in wires) fill(c, x, -420f, x + 6f, 480f, blue)
        paint.style = Paint.Style.STROKE
        paint.color = 0xff58585a.toInt()
        paint.strokeWidth = 11f
        c.drawRoundRect(-880f, -404f, 650f, -338f, 33f, 33f, paint)
        paint.strokeWidth = 5f
        c.drawRoundRect(143f, -500f, 176f, -350f, 17f, 17f, paint)
        paint.strokeWidth = 6f
        c.drawRoundRect(-880f, 133f, -493f, 167f, 17f, 17f, paint)
        paint.strokeWidth = 10f
        c.drawRoundRect(555f, 265f, 607f, 560f, 26f, 26f, paint)
        paint.style = Paint.Style.FILL
        part(c, 335, 2, 150, 150, 541f, -446f, fg.angle)
        part(c, 242, 16, 86, 86, 116f, -413f, fg.angle)
        part(c, 186, 21, 52, 52, 90f, -340f, -fg.angle)
        part(c, 249, 104, 86, 86, -553f, 107f, bg.angle)
        part(c, 493, 1, 114, 114, 524f, 234f, bg.angle)
        part(c, 186, 21, 52, 52, -512f, 58f, -bg.angle)
        for (x in cables) {
            fill(c, x - 3f, -420f, x + 3f, 480f, 0xffd0d0d3.toInt())
            for (y in mounts) {
                fill(c, x - 31f, y, x + 32f, y + 50f, 0xff8e9192.toInt())
                part(c, 190, 221, 63, 50, x - 31f, y)
            }
        }
        part(c, 225, 0, 60, 15, -350f, -300f)
        part(c, 270, 212, 390, 151, -250f, 329f)
        part(c, 0, 223, 151, 175, 205f, 305f)
    }

    private val wires = floatArrayOf(-610f, -574f, 658f, 694f)
    private val cables = floatArrayOf(-403f, 403f)
    private val mounts = floatArrayOf(-336f, 297f)
}
