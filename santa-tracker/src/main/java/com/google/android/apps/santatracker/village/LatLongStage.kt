/* Google Santa Tracker Present Delivery, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import android.view.animation.PathInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The desktop map, five-by-five intersections and original 144-pixel belt in a TV viewport. */
internal class LatLongStage(assets: AssetManager, private val game: LatLongGame, sans: Typeface) {
    private fun image(assets: AssetManager, name: String) = assets.open("latlong/$name").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    private val map = image(assets, "map.jpg")
    private val loading = image(assets, "loading.webp")
    private val marker = image(assets, "marker-colors.webp")
    private val ribbon = image(assets, "present-ribbon.webp")
    private val tag = image(assets, "present-tag.webp")
    private val shadow = image(assets, "present-shadow.webp")
    private val elves = image(assets, "elfs.webp")
    private val fire = image(assets, "elf-fire.webp")
    private val elfTop = intArrayOf(583, 0, 291, 438, 146)
    private val belt = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(image(assets, "belt.webp"), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    private val texture = Paint(Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val dest = RectF()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = sans
        textAlign = Paint.Align.CENTER
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val pickup = PathInterpolator(.25f, .1f, .25f, 1f)
    private val flight = PathInterpolator(.35f, .16f, .22f, 1f)
    private val navy = 0xff143452.toInt()
    private val gold = 0xffffcc36.toInt()
    private val colors = intArrayOf(0xffef3a3b.toInt(), 0xff1aba33.toInt(), 0xff005be3.toInt(),
        0xffed08eb.toInt(), 0xff00cfe3.toInt())
    private val numbers = Array(5) { (it + 1).toString() }

    // Repeat the same shape on the tab and the parcel, so all five addresses work without colour.
    private val symbols = arrayOf(
        Path().apply { addCircle(0f, 0f, 12f, Path.Direction.CW) },
        Path().apply { moveTo(0f, -15f); lineTo(14f, 11f); lineTo(-14f, 11f); close() },
        Path().apply { addRect(-11f, -11f, 11f, 11f, Path.Direction.CW) },
        Path().apply {
            for (i in 0..9) {
                val angle = PI * (.2 * i - .5)
                val r = if (i % 2 == 0) 16 else 7
                val x = (cos(angle) * r).toFloat()
                val y = (sin(angle) * r).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        },
        Path().apply {
            addRect(-4f, -14f, 4f, 14f, Path.Direction.CW)
            addRect(-14f, -4f, 14f, 4f, Path.Direction.CW)
        }
    )

    private fun x(column: Int) = (column + 1) * LatLongGame.WIDTH / 6f
    // Reserve room for the enlarged focus ring directly below the coloured tabs.
    private fun y(row: Int) = 196f + row * 96f

    private fun Canvas.image(sheet: Bitmap, x: Float, y: Float, width: Float, height: Float) {
        dest.set(x, y, x + width, y + height)
        drawBitmap(sheet, null, dest, texture)
    }

    private fun Canvas.sprite(sheet: Bitmap, sx: Int, sy: Int, w: Int, h: Int, x: Float, y: Float) {
        source.set(sx * 2, sy * 2, (sx + w) * 2, (sy + h) * 2)
        dest.set(x, y, x + w, y + h)
        drawBitmap(sheet, source, dest, texture)
    }

    private fun Canvas.number(row: Int, x: Float, y: Float, size: Float) {
        fill.color = navy
        fill.textSize = size
        drawText(numbers[row], x, y - (fill.ascent() + fill.descent()) * .5f, fill)
    }

    private fun Canvas.symbol(column: Int, x: Float, y: Float) {
        save()
        translate(x, y)
        stroke.color = navy
        stroke.strokeWidth = 4f
        drawPath(symbols[column], stroke)
        fill.color = Color.WHITE
        drawPath(symbols[column], fill)
        restore()
    }

    fun intro(c: Canvas) = with(c) {
        image(map, 0f, 0f, 1600f, 887.5f)
        drawColor(0x70143452)
        fill.color = navy
        drawRoundRect(356f, 75f, 1244f, 755f, 46f, 46f, fill)
        image(loading, 515f, 210f, 570f, 418f)
    }

    fun draw(c: Canvas) = with(c) {
        image(map, 0f, -66f, 1600f, 887.5f)
        grid()
        fill.color = 0xff404040.toInt()
        drawRect(0f, 669f, 1600f, 820f, fill)
        fill.color = 0xff6c6c6c.toInt()
        drawRect(0f, 676f, 1600f, 820f, fill)
        save()
        val shift = game.distance % 240f
        translate(-shift, 676f)
        scale(.5f, .5f)
        drawRect(shift * 2, 0f, (1600 + shift) * 2, 288f, belt)
        restore()
        for (i in game.gifts.indices) {
            val gift = game.gifts[i]
            if (game.visible(gift)) parcel(gift, game.left(gift) + 54f, 748f)
        }
        for (i in game.gifts.indices) {
            val gift = game.gifts[i]
            if (game.flying(gift)) deliver(gift)
        }
    }

    private fun Canvas.grid() {
        val col = game.cell / 5
        val row = game.cell % 5
        for (i in 0..4) {
            stroke.color = if (i == row) navy else 0x40143452
            stroke.strokeWidth = if (i == row) 4f else 2f
            drawLine(0f, y(i), 1600f, y(i), stroke)
            stroke.color = colors[i]
            stroke.alpha = if (i == col) 255 else 112
            stroke.strokeWidth = if (i == col) 5f else 2f
            drawLine(x(i), 80f, x(i), 669f, stroke)

            val xx = x(i)
            val yy = y(i)
            fill.color = if (col == i) navy else 0x33000000
            drawRoundRect(xx - 37f, 40f, xx + 37f, 142f, 37f, 37f, fill)
            fill.color = colors[i]
            drawRoundRect(xx - 33f, 40f, xx + 33f, 137f, 33f, 33f, fill)
            image(marker, xx - 33f, 80f, 66f, 57f)
            symbol(i, xx, 105f)
            fill.color = if (row == i) navy else 0x33000000
            drawRoundRect(-32f, yy - 35f, 114f, yy + 35f, 35f, 35f, fill)
            fill.color = gold
            drawRoundRect(-32f, yy - 30f, 109f, yy + 30f, 30f, 30f, fill)
            number(i, 76f, yy, 38f)
        }

        for (address in 0 until 25) {
            val selected = address == game.cell
            val wrong = address == game.wrongCell && game.wrongTicks > 0
            val shake = if (wrong) (sin(game.wrongTicks * PI / 6) * 10).toFloat() else 0f
            val xx = x(address / 5) + shake
            val yy = y(address % 5)
            val tint = colors[address / 5]
            if (selected || wrong) {
                fill.color = navy
                drawCircle(xx, yy, 39f, fill)
                fill.color = Color.WHITE
                drawCircle(xx, yy, 34f, fill)
                fill.color = if (wrong) colors[0] else tint
                drawCircle(xx, yy, 27f, fill)
                if (wrong) {
                    stroke.color = Color.WHITE
                    stroke.strokeWidth = 6f
                    drawLine(xx - 10, yy - 10, xx + 10, yy + 10, stroke)
                    drawLine(xx - 10, yy + 10, xx + 10, yy - 10, stroke)
                } else symbol(address / 5, xx, yy)
            } else {
                fill.color = 0xe6ffffff.toInt()
                drawCircle(xx, yy, 16f, fill)
                fill.color = tint
                drawCircle(xx, yy, 7f, fill)
                stroke.color = tint
                stroke.strokeWidth = 3f
                drawCircle(xx, yy, 16f, stroke)
            }
        }
    }

    private fun Canvas.parcel(gift: LatLongGame.Gift, cx: Float, cy: Float) {
        save()
        translate(cx, cy)
        rotate(gift.tilt)
        image(shadow, -49f, -49f, 124f, 124f)
        fill.color = colors[gift.column]
        drawRect(-49f, -49f, 49f, 49f, fill)
        image(ribbon, -49f, -49f, 99f, 98f)
        symbol(gift.column, -25f, -24f)
        image(tag, -6f, -29f, 52f, 75f)
        number(gift.row, 16f, 1f, 45f)
        restore()
    }

    private fun Canvas.deliver(gift: LatLongGame.Gift) {
        val elapsed = game.tick - gift.pickedAt
        val portion = elapsed.toFloat() / game.flightTicks
        val lift = pickup.getInterpolation((portion * 5).coerceAtMost(1f))
        val progress = flight.getInterpolation(((portion - .2f) / .8f).coerceAtLeast(0f))
        val start = game.left(gift) + 54f
        val dx = x(gift.column) - start
        val dy = y(gift.row) - 748f
        val size = 1f - progress

        if (elapsed < 30) {
            stroke.color = colors[gift.column]
            stroke.alpha = 255 - elapsed * 8
            stroke.strokeWidth = 6f
            drawCircle(x(gift.column), y(gift.row), 32f + elapsed * 1.5f, stroke)
        }
        save()
        translate(start + dx * progress, 748f + dy * progress)
        rotate((-dx / dy * 45f).coerceIn(-62f, 62f) * progress)
        scale(size, size)
        parcel(gift, 0f, 0f)
        translate(0f, (1f - lift) * 210f - 18f)
        scale(1.7f, 1.7f)
        sprite(elves, 0, elfTop[gift.column], 104, 140, -52f, -70f)
        translate(0f, 27f)
        scale(1f, .84f + .16f * sin(elapsed * 1.9f))
        sprite(fire, 0, 0, 33, 98, -16.5f, 0f)
        sprite(fire, 39, 20, 19, 60, -9.5f, 5f)
        for (i in 0..6) {
            val age = (elapsed + i * 5) % 19
            sprite(fire, if (i % 2 == 0) 60 else 40, 0, 12, 12,
                -6f + sin(i * 5f) * age, 62f + age * 2f)
        }
        restore()
    }
}
