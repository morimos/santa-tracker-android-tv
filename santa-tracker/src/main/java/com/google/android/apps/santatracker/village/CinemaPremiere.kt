// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.google.android.apps.santatracker.R
import java.text.NumberFormat
import kotlin.math.roundToInt

/** A velvet stage and a moving film leader frame the show. The artwork gets the entire screen. */
internal class CinemaPremiere(screen: VillageScreen) : CinemaScene {
    private val timing = CinemaPremiereTiming
    private val screenArea = RectF(0f, 0f, 1600f, 900f)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val gold = 0xfffbc056.toInt()
    private val cream = 0xfffff3c8.toInt()
    private val shadow = 0xff520920.toInt()
    private val script = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = screen.resources.getFont(R.font.lobster)
        textAlign = Paint.Align.CENTER
        textLocale = screen.ui.locale
    }
    private class Caption(val text: String, val size: Float, val baseline: Float)
    private val openingTitle = fit(screen.ui["cinema_premiere"])
    private val closingTitle = fit(screen.ui["cinema_greeting"])

    private fun fit(value: String): Caption {
        val box = Rect()
        script.textSize = 154f
        script.textSize *= minOf(1f, 1320f / script.measureText(value))
        script.getTextBounds(value, 0, value.length, box)
        return Caption(value, script.textSize, 450f - box.exactCenterY())
    }

    private val number = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(screen.resources.getFont(R.font.sans), 750, false)
        textLocale = screen.ui.locale
        textSize = 328f
        color = cream
    }
    private val digits = NumberFormat.getIntegerInstance(screen.ui.locale).let { format ->
        Array(3) { format.format(3 - it) }
    }
    private val baselines = FloatArray(3) {
        val box = Rect()
        number.getTextBounds(digits[it], 0, digits[it].length, box)
        450f - box.exactCenterY()
    }
    private val projector = RadialGradient(800f, 450f, 890f, 0xff266384.toInt(), 0xff071734.toInt(), Shader.TileMode.CLAMP)
    private val iris = Path()

    // Two unequal pleats per repeat. The material and its shadows compress as a panel gathers.
    private val velvet = LinearGradient(0f, 0f, 228f, 0f, intArrayOf(
        0xff64051c.toInt(), 0xffa70a25.toInt(), 0xfff63744.toInt(), 0xffcf0c2e.toInt(),
        0xff770720.toInt(), 0xffad0425.toInt(), 0xffff4750.toInt(), 0xffe42237.toInt(),
        0xffb2062d.toInt(), 0xff64051c.toInt()
    ), floatArrayOf(0f, .06f, .23f, .37f, .43f, .49f, .70f, .83f, .94f, 1f), Shader.TileMode.REPEAT)
    private val shading = RadialGradient(800f, 392f, 925f, 0x160f0010, 0xa3330013.toInt(), Shader.TileMode.CLAMP)
    private val panel = Path()
    private val trim = Path()
    private val valance = Path().apply {
        moveTo(-320f, -20f)
        quadTo(0f, 306f, 320f, -20f)
    }
    private val satin = LinearGradient(0f, 0f, 0f, 146f, intArrayOf(
        0xff700420.toInt(), 0xffed2436.toInt(), 0xff930027.toInt(),
        0xfff33b42.toInt(), 0xffa30828.toInt()
    ), null, Shader.TileMode.CLAMP)

    override fun draw(canvas: Canvas, frame: CinemaFrame) {
        canvas.drawColor(0xff07101f.toInt())
        when {
            !frame.animate -> frame.picture(canvas, 0, screenArea)
            frame.introLeftMs > 0L -> {
                val ms = CinemaReel.INTRO - frame.introLeftMs
                val open = timing.opening(ms)
                if (open > 0f) {
                    canvas.save()
                    val radius = 920f * timing.iris(ms)
                    if (radius > 0f) {
                        frame.picture(canvas, 0, screenArea)
                        iris.rewind()
                        iris.addCircle(800f, 450f, radius, Path.Direction.CW)
                        canvas.clipOutPath(iris)
                    }
                    canvas.leader(timing.leaderMs(ms))
                    canvas.restore()
                }
                if (open < 1f) canvas.stage(open, timing.title(ms), openingTitle)
            }
            frame.outroMs > 0L -> {
                val open = timing.closing(frame.outroMs)
                if (open > 0f) frame.picture(canvas, 0, screenArea)
                canvas.stage(open, timing.greeting(frame.outroMs), closingTitle)
            }
            frame.count > 1 && frame.direction != 0 && frame.elapsedMs < 650L -> {
                frame.picture(canvas, -frame.direction, screenArea, (255f * timing.outgoing(frame.elapsedMs)).roundToInt())
                frame.picture(canvas, 0, screenArea, (255f * timing.incoming(frame.elapsedMs)).roundToInt())
            }
            else -> frame.picture(canvas, 0, screenArea)
        }
    }

    private fun Canvas.leader(tick: Long) {
        ink.shader = projector
        drawRect(screenArea, ink)
        ink.shader = null
        ink.color = 0x4470e4e6
        drawArc(-120f, -470f, 1720f, 1370f, -90f, tick % 1000L * .36f, true, ink)
        stroke.color = 0x93d5fafc.toInt()
        stroke.strokeWidth = 3f
        drawLine(0f, 450f, 1600f, 450f, stroke)
        drawLine(800f, 0f, 800f, 900f, stroke)
        drawCircle(800f, 450f, 273f, stroke)
        stroke.strokeWidth = 7f
        stroke.color = cream
        drawCircle(800f, 450f, 247f, stroke)
        ink.color = 0xff13314c.toInt()
        drawCircle(800f, 450f, 221f, ink)
        val digit = (tick / 1000L).toInt()
        drawText(digits[digit], 800f, baselines[digit], number)
        ink.color = 0xff060f22.toInt()
        drawRect(0f, 0f, 98f, 900f, ink)
        drawRect(1502f, 0f, 1600f, 900f, ink)
        ink.color = 0xffb1d0df.toInt()
        val feed = (tick % 500L) * .16f
        for (i in -1..11) {
            val y = i * 80f + feed
            drawRoundRect(26f, y, 72f, y + 34f, 6f, 6f, ink)
            drawRoundRect(1528f, y, 1574f, y + 34f, 6f, 6f, ink)
        }
    }

    private fun Canvas.stage(open: Float, opacity: Float, caption: Caption) {
        // The middle of the silk is pulled towards the wings before the hem follows.
        val pull = open * (1f - open) * 680f
        trim.rewind()
        trim.moveTo(804f, -10f)
        trim.cubicTo(804f, 215f, 804f - pull, 332f, 804f - pull, 548f)
        trim.cubicTo(804f - pull, 645f, 804f, 816f, 804f, 910f)
        panel.set(trim)
        panel.lineTo(0f, 910f)
        panel.lineTo(0f, -10f)
        panel.close()
        for (side in 0..1) {
            save()
            if (side == 1) scale(-1f, 1f, 800f, 450f)
            translate(-518f * open, 0f)
            scale(1f - .4f * open, 1f)
            ink.shader = velvet
            drawPath(panel, ink)
            ink.shader = shading
            drawPath(panel, ink)
            ink.shader = null
            if (open > 0f) {
                stroke.strokeWidth = 7f
                stroke.color = gold
                stroke.alpha = (open * 1800f).toInt().coerceAtMost(255)
                drawPath(trim, stroke)
            }
            restore()
        }
        save()
        translate(0f, -190f * open)
        translate(200f, 0f)
        repeat(3) {
            ink.shader = satin
            drawPath(valance, ink)
            ink.shader = null
            stroke.color = shadow
            stroke.strokeWidth = 22f
            drawPath(valance, stroke)
            stroke.color = gold
            stroke.strokeWidth = 7f
            drawPath(valance, stroke)
            for (i in -7..7) {
                val x = i * 40f
                val y = 143f - 163f * (x / 320f) * (x / 320f)
                ink.color = 0x43ffed99
                drawCircle(x, y, 16f, ink)
                ink.color = cream
                drawCircle(x, y, 7f, ink)
            }
            translate(600f, 0f)
        }
        restore()
        if (opacity > 0f) lettering(opacity, caption)
    }

    private fun Canvas.lettering(opacity: Float, caption: Caption) {
        val alpha = (255f * opacity).roundToInt()
        script.textSize = caption.size
        script.color = shadow
        script.alpha = alpha
        drawText(caption.text, 800f, caption.baseline + 9f, script)
        script.color = cream
        script.alpha = alpha
        drawText(caption.text, 800f, caption.baseline, script)

        // A gilt snow crystal above the lettering and paired spruce branches below.
        stroke.color = gold
        stroke.alpha = alpha
        stroke.strokeWidth = 6f
        save()
        translate(800f, 266f)
        repeat(6) {
            drawLine(0f, 0f, 0f, -47f, stroke)
            drawLine(-13f, -40f, 0f, -27f, stroke)
            drawLine(13f, -40f, 0f, -27f, stroke)
            rotate(60f)
        }
        restore()
        save()
        translate(800f, 645f)
        repeat(2) {
            stroke.color = gold
            stroke.alpha = alpha
            stroke.strokeWidth = 4f
            drawLine(61f, -379f, 240f, -379f, stroke)
            drawLine(142f, -12f, 338f, -12f, stroke)
            stroke.color = 0xff3ace9b.toInt()
            stroke.alpha = alpha
            stroke.strokeWidth = 9f
            drawLine(10f, 0f, 110f, -16f, stroke)
            for (i in 0..4) {
                val x = 20f + i * 16f
                val dy = -.16f * x
                drawLine(x, dy, x + 24f, dy - 21f, stroke)
                drawLine(x, dy, x + 26f, dy + 12f, stroke)
            }
            scale(-1f, 1f)
        }
        ink.color = gold
        ink.alpha = alpha
        drawCircle(-11f, -10f, 10f, ink)
        drawCircle(11f, -10f, 10f, ink)
        drawCircle(0f, 9f, 10f, ink)
        ink.alpha = 255
        restore()
    }
}
