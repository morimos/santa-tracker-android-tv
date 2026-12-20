// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/** A moving line of instant prints above a snowy village, drawn from the slideshow clock. */
internal class CinemaElves(@Suppress("UNUSED_PARAMETER") screen: VillageScreen) : CinemaScene {
    private val rail = CinemaElvesRail()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val rect = RectF()
    private val sky = LinearGradient(0f, 0f, 0f, 770f,
        intArrayOf(0xff142365.toInt(), 0xff275bb6.toInt(), 0xff54c9e6.toInt(), 0xffffe7bf.toInt()),
        floatArrayOf(0f, .4f, .76f, 1f), Shader.TileMode.CLAMP)
    private val halo = RadialGradient(0f, 0f, 40f, 0xaaffdf87.toInt(), 0x00ffdf87, Shader.TileMode.CLAMP)
    private val wire = Path().apply { moveTo(0f, 42f); quadTo(800f, 200f, 1600f, 42f) }
    private val star = Path().apply {
        moveTo(0f, -1f)
        quadTo(.08f, -.13f, .75f, 0f)
        quadTo(.08f, .13f, 0f, 1f)
        quadTo(-.08f, .13f, -.75f, 0f)
        quadTo(-.08f, -.13f, 0f, -1f)
    }
    private val bulbs = longArrayOf(0xffffcc39, 0xffff5173, 0xff5dffe0, 0xfffff4d0)
    private val hat = Path().apply {
        moveTo(-38f, -18f)
        quadTo(-32f, -83f, 54f, -64f)
        quadTo(26f, -51f, 38f, -18f)
        close()
    }
    // Record the landscape once. It contains no personal images and needs no bitmap cache.
    private val background = android.graphics.Picture().apply {
        val c = beginRecording(1600, 900)
        c.village()
        endRecording()
    }

    override fun draw(canvas: Canvas, frame: CinemaFrame) {
        val t = if (frame.animate) frame.timeMs / 1000f else 0f
        canvas.drawPicture(background)
        canvas.flurries(t)
        canvas.lights(t)
        rail.arrange(frame.count, frame.direction, frame.elapsedMs, frame.animate)
        for (slot in rail.first..rail.last) {
            val offset = rail.pictureOffset(slot)
            rail.fit(slot, frame.aspect(offset))
            if (rail.x + rail.width * .5f < -50f || rail.x - rail.width * .5f > 1650f) continue
            canvas.print(frame, offset, t)
        }
        canvas.elf(190f, t, false)
        canvas.elf(1410f, t, true)
    }

    private fun Canvas.print(frame: CinemaFrame, offset: Int, t: Float) {
        val x = rail.x
        val w = rail.width * .5f
        val h = rail.height
        val bend = (800f - x) / 800f
        save()
        translate(x, rail.cordY(x))
        rotate(2.4f * bend + 1.15f * sin(t * 1.45f + x * .004f))
        // Leave the bottom margin wider than the sides, like a paper instant print.
        box(6f-w-14f, 22f, w+20f, h+82f, 10f, 0x33222058)
        box(-w-14f, 14f, w+14f, h+76f, 8f, 0xffb5cce6)
        box(-w-14f, 10f, w+14f, h+72f, 8f, 0xfffffcf5)
        box(-w-1f, 23f, w+1f, h+25f, 2f, 0xffdae5ed)
        rect.set(-w, 24f, w, h+24f)
        frame.picture(this, offset, rect)
        // The small coloured seal follows the print, even when it slides into a new slot.
        val seal = bulbs[Math.floorMod(frame.index + offset, frame.count) % bulbs.size]
        dot(0f, h+48f, 13f, seal)
        sparkle(0f, h+48f, 9f, 0xffffffff)
        rotate(-5f)
        box(-5f, 10f, 14f, 38f, 4f, 0x3334264d)
        box(-9f, -24f, 10f, 33f, 4f, 0xffbe6c41)
        box(-9f, -24f, 6f, 31f, 4f, 0xffffcc80)
        box(-6f, -21f, -3f, 27f, 1f, 0xffffe6af)
        dot(0f, -2f, 5f, 0xff825e52)
        dot(-1f, -3f, 3f, 0xffddd8c9)
        restore()
    }

    private fun Canvas.lights(t: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.color = 0xff0a3153.toInt()
        drawPath(wire, paint)
        paint.style = Paint.Style.FILL
        for (i in 0..17) {
            val x = 35f + i * 90f
            save()
            translate(x, rail.cordY(x))
            rotate((i % 3 - 1) * 13f)
            box(-7f, -14f, 7f, 4f, 3f, 0xff113455)
            translate(0f, -21f)
            paint.shader = halo
            paint.alpha = (176f + 70f * sin(t * 1.6f - i)).toInt()
            drawCircle(0f, 0f, 40f, paint)
            paint.shader = null
            box(-9f, -13f, 9f, 10f, 9f, bulbs[i % bulbs.size])
            dot(-3f, -6f, 3f, 0xccffffff)
            restore()
        }
    }

    private fun Canvas.flurries(t: Float) {
        for (i in 0 until 54) {
            val radius = 1.4f + i % 4
            val y = (i * 193f + t * (16f + radius * 9f)) % 930f - 15f
            val x = (i * 353 % 1600) + 22f * sin(t * .7f + i)
            dot(x, y, radius, 0xaaffffff)
        }
        for (i in 0..12) {
            val x = (i * 421 + 48) % 1600
            val y = (i * 173 + 165) % 580
            sparkle(x.toFloat(), y.toFloat(), 9f + 4f * sin(t * 1.2f + i), 0xffdbffff)
        }
    }

    private fun Canvas.village() {
        paint.shader = sky
        drawRect(0f, 0f, 1600f, 900f, paint)
        paint.shader = null
        // Layered banks and pines recede into the mist.
        for (i in 0..7) {
            val x = i * 253f - 160f
            val y = 597f + (i * 37) % 111
            paint.color = 0xff66b6dd.toInt()
            drawOval(x-275f, y-98f, x+275f, y+227f, paint)
        }
        for (i in 0..34) {
            val x = i * 49f
            val height = 72f + i * 83 % 146
            box(x-41f, 729f-height, x+41f, 818f, 41f, 0xff489bc4)
        }
        box(0f, 684f, 1600f, 900f, 0f, 0xff89cae8)
        for (i in 0..9) {
            val x = i * 181f - 14f
            val y = 727f + (i * 21) % 52
            cottage(x, y, i)
            pine(x+73f, y+20f, .45f + (i*37 % 45) * .01f)
        }
        paint.color = 0xffc7eafb.toInt()
        drawOval(-540f, 715f, 1830f, 1340f, paint)
        paint.color = 0xffebfbff.toInt()
        drawOval(-800f, 737f, 1320f, 1240f, paint)
        drawOval(336f, 731f, 2158f, 1480f, paint)
        pine(47f, 794f, 1.35f)
        pine(1553f, 797f, 1.19f)
        pine(369f, 797f, .62f)
        pine(1231f, 793f, .72f)
        present(300f, 854f, 0xffef3778, 0xffffcc48)
        present(1300f, 854f, 0xff7452cb, 0xff5cf1c3)
        for (i in 0..17) {
            val x = (i * 239 % 1600).toFloat()
            val y = 784f + (i * 143 % 108)
            box(x, y, x + 23f, y + 6f, 3f, 0xffc7eafb)
        }
    }

    private fun Canvas.cottage(x: Float, y: Float, i: Int) {
        save()
        translate(x, y)
        val wall = if (i % 2 == 0) 0xff8565bb else 0xff347caf
        box(-57f, -109f, 57f, 10f, 3f, wall)
        box(20f, -139f, 41f, -100f, 2f, wall)
        box(16f, -145f, 45f, -132f, 6f, 0xfff0fdff)
        for (a in -1..1 step 2) {
            stroke(0f, -155f, 58f*a, -103f, 26f, wall)
            stroke(0f, -164f, 63f*a, -109f, 16f, 0xfff0fdff)
            box(29f*a-11f, -71f, 29f*a+11f, -42f, 8f, 0xffffda82)
            box(29f*a-15f, -45f, 29f*a+15f, -38f, 3f, 0xffb7eafb)
        }
        dot(0f, -113f, 10f, 0xffffea9d)
        restore()
    }

    private fun Canvas.pine(x: Float, y: Float, zoom: Float) {
        save()
        translate(x, y)
        scale(zoom, zoom)
        box(-7f, -51f, 7f, 3f, 5f, 0xff3f5773)
        for (i in 0..2) {
            val top = -144f - i * 65f
            val width = 60f - i * 9f
            val shape = Path().apply {
                moveTo(0f, top)
                lineTo(width, top+115f)
                quadTo(0f, top+145f, -width, top+115f)
                close()
            }
            paint.color = 0xff007e8a.toInt()
            drawPath(shape, paint)
            paint.color = 0xffeefaff.toInt()
            save()
            scale(.82f, 1f)
            translate(0f, -23f)
            drawPath(shape, paint)
            restore()
        }
        restore()
    }

    private fun Canvas.present(x: Float, y: Float, color: Long, ribbon: Long) {
        box(x-36f, y-56f, x+36f, y, 4f, color)
        box(x-40f, y-60f, x+40f, y-45f, 4f, color)
        box(x-7f, y-60f, x+7f, y, 1f, ribbon)
        for (a in -1..1 step 2) stroke(x, y-60f, x+16f*a, y-74f, 11f, ribbon)
    }

    private fun Canvas.elf(x: Float, t: Float, camera: Boolean) {
        save()
        translate(x, 851f)
        if (camera) scale(-1f, 1f)
        val coat = if (camera) 0xffff4053 else 0xff00a477
        val scarf = if (camera) 0xffffce4d else 0xffff535c
        val skin = if (camera) 0xffb36b4c else 0xffffbc89
        val ink = 0xff34244b
        box(-54f, -5f, 54f, 9f, 7f, 0xffadddf2)
        for (a in -1..1 step 2) {
            stroke(15f*a, -43f, 15f*a, -8f, 14f, ink)
            box(22f*a-14f, -14f, 22f*a+14f, 0f, 6f, ink)
        }
        translate(0f, 3f * sin(t * 2.5f))
        box(-31f, -103f, 31f, -36f, 15f, coat)
        box(-13f, -105f, 35f, -90f, 7f, scarf)
        box(12f, -96f, 27f, -56f, 6f, scarf)
        save()
        translate(-19f, -85f)
        rotate(if (camera) 0f else 16f * sin(t*3f))
        stroke(0f, 0f, -43f, -29f, 19f, coat)
        dot(-47f, -33f, 12f, scarf)
        restore()
        stroke(23f, -84f, 43f, -59f, 18f, coat)
        dot(44f, -57f, 11f, scarf)
        save()
        translate(0f, -129f)
        rotate(-5f + 3f * cos(t * 1.3f))
        dot(-41f, -2f, 11f, skin)
        dot(41f, -2f, 11f, skin)
        dot(0f, 0f, 39f, skin)
        dot(17f, -4f, 4f, ink)
        dot(-11f, -4f, 4f, ink)
        dot(26f, 9f, 7f, 0x88fa4662)
        dot(-20f, 9f, 7f, 0x88fa4662)
        paint.color = ink.toInt()
        drawArc(-10f, -1f, 17f, 23f, 0f, 180f, false, paint)
        paint.color = coat.toInt()
        drawPath(hat, paint)
        box(-43f, -32f, 43f, -12f, 10f, 0xfffff9ea)
        dot(54f, -62f, 13f, 0xfffff9ea)
        restore()
        if (camera) {
            box(-17f, -91f, 9f, -77f, 5f, ink)
            box(-38f, -85f, 29f, -49f, 7f, ink)
            dot(-3f, -67f, 15f, 0xff71dbf0)
            dot(-3f, -67f, 11f, 0xff164278)
            dot(-7f, -71f, 4f, 0xffffffff)
        }
        restore()
    }

    private fun Canvas.sparkle(x: Float, y: Float, size: Float, color: Long) {
        save()
        translate(x, y)
        scale(size, size)
        paint.color = color.toInt()
        drawPath(star, paint)
        restore()
    }

    private fun Canvas.dot(x: Float, y: Float, radius: Float, color: Long) {
        paint.color = color.toInt()
        drawCircle(x, y, radius, paint)
    }

    private fun Canvas.box(x: Float, y: Float, right: Float, bottom: Float, corner: Float, color: Long) {
        paint.color = color.toInt()
        drawRoundRect(x, y, right, bottom, corner, corner, paint)
    }

    private fun Canvas.stroke(x: Float, y: Float, right: Float, bottom: Float, width: Float, color: Long) {
        paint.color = color.toInt()
        paint.strokeWidth = width
        drawLine(x, y, right, bottom, paint)
    }
}
