/* Google Santa Tracker Matching, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.animation.PathInterpolator

/** Draw the moving shutters behind the house's actual transparent window cutouts. */
internal class MatchingStage(assets: AssetManager) {
    private fun load(assets: AssetManager, name: String) =
        assets.open("matching/" + name).use { requireNotNull(BitmapFactory.decodeStream(it)) }
    private val house = load(assets, "house.webp")
    private val sheet = load(assets, "sprite-doors.webp")
    private val mountains = load(assets, "mountains.webp")
    private val leftTrees = load(assets, "trees-left.png")
    private val rightTrees = load(assets, "trees-right.png")
    private val cloud = load(assets, "cloud.min.webp")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val from = Rect()
    private val to = RectF()
    private val ease = PathInterpolator(.19f, 1f, .22f, 1f)
    private val shifts = intArrayOf(0,156,311,465,619,772,3,157,310,464,617,771)
    private val tops = intArrayOf(0,0,1,0,1,1,240,240,240,240,240,240)
    private val periods = floatArrayOf(150f,125f,93.75f,75f,300f,300f,93.75f,150f,150f)
    private val offsets = floatArrayOf(7.5f,18.75f,11.25f,34.5f,110f,180f,74f,103f,50f)
    private val sizes = floatArrayOf(.5f,.6f,.8f,1f,.25f,.25f,.8f,1f,1f)
    private val heights = floatArrayOf(.4f,.3f,.15f,.7f,.2f,.35f,.05f,.85f,.55f)

    fun draw(c: Canvas, game: MatchingGame) {
        c.drawColor(0xff80c0dd.toInt())
        for (i in periods.indices) {
            val t = ((game.elapsed / 1000f + offsets[i]) / periods[i]) % 1f
            val x = 1920f - 2112f * t
            val y = 540f * heights[i] + 43.5f - 87f * sizes[i]
            to.set(x, y, x + 145f * sizes[i], y + 87f * sizes[i])
            c.drawBitmap(cloud, null, to, paint)
        }
        paint.color = Color.WHITE
        c.drawRect(0f,860f,1920f,1080f,paint)
        c.drawBitmap(mountains,0f,408f,paint)
        c.save()
        c.clipRect(0f,606f,405f,874f)
        c.drawBitmap(leftTrees,0f,874f - leftTrees.height,paint)
        c.restore()
        c.drawBitmap(rightTrees,1502f,606f,paint)

        c.save()
        c.translate(319f,124f)
        for (i in game.cards.indices) {
            c.save()
            c.translate(103f + 185 * (i % 6), 279f + 252 * (i / 6))
            door(c, game.cards[i], game.slide[i])
            c.restore()
        }
        c.drawBitmap(house,0f,0f,paint)
        for (i in game.cards.indices) {
            c.save()
            c.translate(103f + 185 * (i % 6), 279f + 252 * (i / 6))
            when {
                game.cards[i] < 0 -> boards(c)
                game.solved[i] -> mark(c, true)
                else -> {
                    if (game.active && game.cursor == i) focus(c)
                    if (game.second >= 0 && (i == game.first || i == game.second)) mark(c, false)
                }
            }
            c.restore()
        }
        c.restore()
    }

    private fun door(c: Canvas, card: Int, progress: Int) {
        if (card >= 0 && progress > 0) {
            val x = shifts[card]
            val y = tops[card]
            from.set(x,y,x+121,minOf(y+193,sheet.height))
            to.set(14f,14f,135f,207f)
            c.drawBitmap(sheet,from,to,paint)
        }
        if (progress == MatchingGame.SLIDE) return
        val shift = 60f * ease.getInterpolation(progress.toFloat() / MatchingGame.SLIDE)
        val y = if (card < 0) 8 else 248
        paint.color = if (card < 0) 0xffc2151c.toInt() else 0xff008b44.toInt()
        from.set(913,y,968,y+177)
        to.set(18f-shift,16f,73f-shift,193f)
        c.drawRect(to,paint)
        c.drawBitmap(sheet,from,to,paint)
        val x = if (card < 0) 976 else 977
        from.set(x,y,sheet.width,y+177)
        to.set(72f+shift,16f,127f+shift,193f)
        c.drawRect(to,paint)
        c.drawBitmap(sheet,from,to,paint)
    }

    private fun boards(c: Canvas) {
        for (y in 70..140 step 70) {
            paint.color = 0x1a000000
            c.drawRect(-10f,y+12f,154f,y+32f,paint)
            paint.color = 0xffd29966.toInt()
            c.drawRect(-10f,y.toFloat(),154f,y+20f,paint)
            paint.color = 0xff231f20.toInt()
            c.drawRect(-5f,y+7f,1f,y+25f,paint)
            c.drawRect(143f,y+7f,149f,y+25f,paint)
        }
    }

    /** A high-contrast frame works equally well on the red, yellow and green pictures. */
    private fun focus(c: Canvas) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 16f
        paint.color = 0xff143452.toInt()
        c.drawRoundRect(2f,-1f,143f,209f,22f,22f,paint)
        paint.strokeWidth = 9f
        paint.color = 0xffffdc50.toInt()
        c.drawRoundRect(2f,-1f,143f,209f,22f,22f,paint)
        paint.style = Paint.Style.FILL
    }

    private fun mark(c: Canvas, success: Boolean) {
        paint.color = Color.WHITE
        c.drawCircle(124f,183f,21f,paint)
        paint.color = if (success) 0xff007747.toInt() else 0xffc2151c.toInt()
        c.drawCircle(124f,183f,17.5f,paint)
        paint.color = Color.WHITE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 5f
        if (success) {
            c.drawLine(115f,183f,121f,189f,paint)
            c.drawLine(121f,189f,133f,176f,paint)
        } else {
            c.drawLine(117f,176f,131f,190f,paint)
            c.drawLine(131f,176f,117f,190f,paint)
        }
    }
}
