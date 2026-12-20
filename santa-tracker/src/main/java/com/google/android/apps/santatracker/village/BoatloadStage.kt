/* Google Santa Tracker Boatload, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.abs

/** Desktop SVG layers at twice their CSS size. The moving parts share the game's coordinate space. */
internal class BoatloadStage(assets: AssetManager, private val game: BoatloadGame, sans: Typeface) {
    private fun image(assets: AssetManager, name: String) = assets.open("boatload/$name").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    private val boats = Array(3) { image(assets, "boat${it + 1}.webp") }
    private val floes = Array(6) { image(assets, "iceberg${it + 1}.webp") }
    private val crossbow = image(assets, "player-crossbow.webp")
    private val elf = image(assets, "player-elf.webp")
    private val rail = image(assets, "rail.png")
    private val left = image(assets, "trees-left.webp")
    private val right = image(assets, "trees-right.webp")
    private val top = image(assets, "trees-top.webp")
    private val bottom = image(assets, "trees-bottom.webp")
    private val target = RectF()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = sans
        textAlign = Paint.Align.CENTER
    }
    private val palette = intArrayOf(0xfffedf00.toInt(), 0xffd94736.toInt(), 0xfff68b37.toInt())

    private fun Canvas.sprite(bitmap: Bitmap, x: Float, y: Float, scale: Float = .5f) {
        target.set(x, y, x + bitmap.width * scale, y + bitmap.height * scale)
        drawBitmap(bitmap, null, target, bitmapPaint)
    }

    fun draw(c: Canvas) = with(c) {
        save()
        // .view left: 42% and margin-left: -440px on the 1600px TV design canvas.
        translate(232f, 0f)
        scenery()
        launcher()
        if (game.phase == BoatloadPhase.INTRO) {
            // A still preview of the route from the sling to the moving target.
            sprite(floes[2], 410f, 578f)
            sprite(floes[1], 590f, 364f)
            sprite(boats[0], 806f, 354f)
            sprite(boats[1], 810f, 640f)
            gift(525f, 440f, 1, 1.45f)
        }
        for (i in game.icebergs.indices) {
            val ice = game.icebergs[i]
            sprite(floes[ice.kind.ordinal], ice.left.toFloat(), ice.top.toFloat())
            for (j in ice.cargo.indices) parcel(ice.cargo[j])
        }
        for (i in game.boats.indices) {
            val boat = game.boats[i]
            wake(boat)
            sprite(boats[boat.kind.ordinal], BoatloadGame.BOAT_X - boat.kind.width * .5f, boat.top.toFloat())
        }
        for (i in game.gifts.indices) parcel(game.gifts[i])
        for (i in game.impacts.indices) impact(game.impacts[i])
        restore()
    }

    private fun Canvas.scenery() {
        drawColor(0xffd3e4ed.toInt())
        ink.color = Color.WHITE
        drawRect(286f, 0f, 988f, 900f, ink)
        ink.color = 0xff00abeb.toInt()
        drawRect(294f, 0f, 980f, 900f, ink)
        ink.color = 0xff0098d2.toInt()
        drawRect(294f, 0f, 314.58f, 900f, ink)
        sprite(top, 100f, 10f)
        sprite(bottom, 0f, 850f)
        sprite(left, -215f, 28f)
        sprite(right, 1020f, 39f)
        for (i in 0 until 34) sprite(rail, 100f, 110f + i * 20f, 1f)
        ink.color = 0xff939597.toInt()
        drawRect(110f, 100f, 114f, 790f, ink)
        drawRect(148f, 100f, 152f, 790f, ink)
    }

    private fun Canvas.launcher() {
        save()
        translate(0f, game.y.toFloat() - 79f)
        val tension = game.pull
        val shift = tension * 20
        sprite(crossbow, 0f, 0f)
        sprite(elf, 128.25f - shift, 62.5f)
        // The two ropes are transformed CSS rectangles anchored at opposite ends.
        ink.color = 0xffed1c24.toInt()
        val stretch = .48f + .07f * tension
        val angle = 14f + 12f * tension
        save()
        translate(193f, 12f)
        scale(1f, stretch)
        rotate(angle)
        drawRect(0f, 0f, 5f, 110f, ink)
        restore()
        save()
        translate(193f, 155f)
        scale(1f, stretch)
        rotate(-angle)
        drawRect(0f, -110f, 5f, 0f, ink)
        restore()
        if (game.reload == 0) gift(166f - shift, 69f, game.color, 1f)
        restore()
    }

    private fun Canvas.wake(boat: BoatloadGame.Boat) {
        val speed = game.boatSpeed * boat.kind.speed
        val offset = boat.kind.ordinal * 3
        // Reconstruct the short-lived motor bubbles without allocating particles each frame.
        for (age in (game.tick + offset) % 8 until 36 step 8) {
            val index = (game.tick + offset - age) / 8
            val side = if (index % 2 == 0) 1 else -1
            val x = BoatloadGame.BOAT_X + side * (3 + age * .28f)
            val y = boat.bottom.toFloat() - 6f + age * (speed.toFloat() / 60 + .33f)
            ink.color = 0xff7ccaef.toInt()
            ink.alpha = 255 * (36 - age) / 36
            drawCircle(x, y, if (index % 3 == 0) 4f else 2.5f, ink)
        }
    }

    private fun Canvas.parcel(p: BoatloadGame.Gift) {
        val distance = (p.x - BoatloadGame.START_X) / (BoatloadGame.END_X - BoatloadGame.START_X)
        gift(p.x.toFloat(), p.y.toFloat(), p.color, 1.5f - abs(distance.toFloat() - .5f))
    }

    /** The inline gift in present.js and its three _presents.scss palettes. */
    private fun Canvas.gift(x: Float, y: Float, color: Int, size: Float, alpha: Int = 255) {
        save()
        translate(x + 10, y + 10)
        scale(size, size)
        ink.color = palette[color]
        ink.alpha = alpha
        drawRect(-4.9f, -2.9f, 10.22f, 12.22f, ink)
        ink.color = palette[if (color == 1) 2 else 1]
        ink.alpha = alpha
        drawRect(1.48f, -2.9f, 3.51f, 12.22f, ink)
        drawRect(-4.9f, 3.52f, 10.22f, 5.54f, ink)
        restore()
    }

    private fun Canvas.impact(effect: BoatloadGame.Impact) {
        val age = game.tick - effect.tick
        val x = effect.gift.x.toFloat()
        val y = effect.gift.y.toFloat()
        if (effect.points > 0) {
            val progress = age / 24f
            ink.textSize = 24f * (1 + progress)
            ink.color = Color.WHITE
            ink.alpha = (510 * (1 - progress)).toInt().coerceAtMost(255)
            ink.setShadowLayer(3f, 1f, 2f, 0x90003662.toInt())
            drawText(effect.label, x + 10, y + 10 - 24 * progress, ink)
            ink.clearShadowLayer()
        } else {
            gift(x + 20f * age / 36, y, effect.gift.color, 1f, (36 - age) * 255 / 36)
            if (age >= 30) return
            val progress = age / 30f
            ink.style = Paint.Style.STROKE
            ink.color = 0xff3e9bd2.toInt()
            ink.alpha = (255 * (1 - progress)).toInt()
            for (i in 0..3) {
                ink.strokeWidth = (4 - i) * (1 - progress)
                drawCircle(x + 10, y + 10, (5 + 6 * i) * (1 + .3f * progress), ink)
            }
            ink.style = Paint.Style.FILL
        }
    }
}
