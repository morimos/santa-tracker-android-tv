// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** An original winter room. Only the fire, fairy lights and family pictures need repainting. */
internal class CinemaFireplace(screen: VillageScreen) : CinemaScene {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()
    private val stage = RectF(0f, 0f, 1600f, 900f)
    private val frameArea = RectF(352f, 64f, 1248f, 568f)
    private val light = RadialGradient(0f, 0f, 1f, 0xffffe18b.toInt(), 0x00ffca46, Shader.TileMode.CLAMP)
    private val coals = RadialGradient(0f, 0f, 1f, 0xffffbb19.toInt(), 0x00ff4600, Shader.TileMode.CLAMP)
    private val bulbs = ArrayList<Pair<Float, Float>>()

    // Cache one display-sized layer, capped at 5.5 MiB even on 4K TVs.
    private val room = screen.resources.displayMetrics.widthPixels.coerceIn(960, 1600).let { width ->
        Bitmap.createBitmap(width, width * 9 / 16, Bitmap.Config.ARGB_8888).also {
            with(Canvas(it)) {
                scale(width / 1600f, it.height / 900f)
                windows()
                fireplace()
                fir()
                armchair()
                gift(15f, 713f, 121f, 92f, 0xd33949, 0xffc549)
                gift(113f, 670f, 114f, 121f, 0xffaf39, 0xfff0d7)
                gift(179f, 742f, 159f, 87f, 0x168997, 0xffe6bc)
                gift(84f, 767f, 82f, 67f, 0xf75455, 0xffda73)
                cat()
            }
        }
    }

    override fun draw(canvas: Canvas, frame: CinemaFrame) {
        ink.color = -1
        canvas.drawBitmap(room, null, stage, ink)
        if (frame.animate && frame.direction != 0 && frame.count > 1 && frame.elapsedMs < 900L) {
            val t = frame.elapsedMs / 900f
            val alpha = (255f * t * t * (3f - 2f * t)).roundToInt()
            // Fade both borders too when the aspect ratio changes between pictures.
            frame.picture(canvas, -frame.direction, frameArea, 255 - alpha)
            frame.picture(canvas, 0, frameArea, alpha)
        } else frame.picture(canvas, 0, frameArea)

        val seconds = if (frame.animate) frame.timeMs / 1000.0 else 0.0
        for (i in bulbs.indices) {
            val bulb = bulbs[i]
            val alpha = 115 + (66 * sin(i * 1.89 + seconds * 2.2)).toInt()
            canvas.glow(light, bulb.first, bulb.second, 23f, 23f, alpha)
        }
        canvas.fire(seconds)
    }

    private fun color(rgb: Int) = rgb or -0x1000000

    private fun fill(rgb: Int, alpha: Int = 255): Paint {
        ink.style = Paint.Style.FILL
        ink.color = color(rgb)
        ink.alpha = alpha
        return ink
    }

    private fun Canvas.box(x: Float, y: Float, w: Float, h: Float, rgb: Int, radius: Float = 0f) {
        drawRoundRect(x, y, x + w, y + h, radius, radius, fill(rgb))
    }

    private fun Canvas.gradient(x: Float, y: Float, w: Float, h: Float, from: Int, to: Int) {
        ink.shader = LinearGradient(x, y, x, y + h, color(from), color(to), Shader.TileMode.CLAMP)
        drawRect(x, y, x + w, y + h, fill(0xffffff))
        ink.shader = null
    }

    private fun Canvas.glow(shader: Shader, x: Float, y: Float, w: Float, h: Float, alpha: Int) {
        save()
        translate(x, y)
        scale(w, h)
        ink.shader = shader
        drawCircle(0f, 0f, 1f, fill(0xffffff, alpha))
        ink.shader = null
        restore()
    }

    private fun Canvas.line(x: Float, y: Float, x2: Float, y2: Float, rgb: Int, width: Float) {
        ink.strokeWidth = width
        drawLine(x, y, x2, y2, fill(rgb))
    }

    private fun Canvas.star(x: Float, y: Float, radius: Float, points: Int, rgb: Int) {
        path.rewind()
        path.moveTo(x, y - radius)
        for (i in 1 until points * 2) {
            val r = radius * if (i % 2 == 0) 1f else .44f
            path.lineTo(x + r * sin(PI * i / points).toFloat(), y - r * cos(PI * i / points).toFloat())
        }
        path.close()
        drawPath(path, fill(rgb))
    }

    private fun Canvas.snowflake(x: Float, y: Float, size: Float, rgb: Int) {
        save()
        translate(x, y)
        scale(size, size)
        repeat(6) {
            line(0f, 0f, 0f, -23f, rgb, 3f)
            line(-6f, -18f, 0f, -12f, rgb, 3f)
            line(6f, -18f, 0f, -12f, rgb, 3f)
            rotate(60f)
        }
        restore()
    }

    private fun Canvas.windows() {
        gradient(0f, 0f, 1600f, 500f, 0x112352, 0x437db6)
        glow(light, 1392f, 187f, 110f, 110f, 52)
        drawCircle(1392f, 187f, 40f, fill(0xffefd0))
        for (side in 0..1) {
            save()
            translate(side * 1280f, 0f)
            for (i in 0..60) {
                val x = (97 * i % 319).toFloat()
                val y = (73 * i * i % 359).toFloat()
                if (i % 7 == 0) star(x, y, 7f, 4, 0xbbf6ff)
                else drawCircle(x, y, 1f + i % 3, fill(0xe4faff))
            }
            // Distant snow-capped cottages, framed by dark window mullions.
            drawOval(-241f, 316f, 412f, 648f, fill(0x82b1d5))
            for (i in 0..4) {
                val x = i * 89f - 14f
                val y = if (i % 2 == 0) 317f else 352f
                box(x, y, 70f, 107f, if (i % 2 == 0) 0x325080 else 0x415e9e)
                path.rewind()
                path.moveTo(x - 6, y)
                path.lineTo(x + 35, y - 43)
                path.lineTo(x + 76, y)
                drawPath(path, fill(0x355187))
                line(x - 6, y, x + 35, y - 43, 0xbfe9fc, 12f)
                line(x + 35, y - 43, x + 76, y, 0xbfe9fc, 12f)
                repeat(2) { box(x + 12 + it * 27, y + 18, 18f, 23f, 0xffce74, 3f) }
            }
            drawOval(-112f, 392f, 446f, 640f, fill(0xbde7fb))
            box(195f, 0f, 16f, 456f, 0x452542)
            box(0f, 238f, 320f, 16f, 0x452542)
            box(0f, 456f, 320f, 354f, 0x783044)
            box(0f, 443f, 320f, 24f, 0xdf7653)
            box(0f, 443f, 320f, 6f, 0xffb56b)
            path.rewind()
            path.moveTo(-12f, 32f)
            path.quadTo(160f, 167f, 332f, 32f)
            ink.strokeWidth = 6f
            fill(0x16323e).style = Paint.Style.STROKE
            drawPath(path, ink)
            repeat(7) {
                val x = 14f + it * 48f
                val t = (x + 12) / 344
                val y = 32f + 270 * t * (1 - t)
                box(x - 4, y - 1, 8f, 13f, 0x16323e, 3f)
                drawOval(x - 7f, y + 7f, x + 7f, y + 26f, fill(if (it % 2 == 0) 0xffd065 else 0xff7664))
                bulbs.add((x + side * 1280f) to (y + 16))
            }
            restore()
        }
        gradient(0f, 756f, 1600f, 144f, 0x622340, 0xa53d43)
        for (i in -4..4) line(800f + i * 180f, 756f, 800f + i * 332f, 900f, 0x67223c, 4f)
        drawOval(148f, 789f, 1452f, 998f, fill(0x541e39))
        drawOval(170f, 785f, 1430f, 992f, fill(0xcd3042))
        drawOval(199f, 798f, 1401f, 980f, fill(0xea654f))
        drawOval(223f, 806f, 1377f, 965f, fill(0xb32440))
        glow(coals, 800f, 810f, 470f, 167f, 115)
    }

    private fun Canvas.fireplace() {
        gradient(295f, 0f, 1010f, 620f, 0x69213a, 0xba4436)
        for (i in 0..8) {
            box(295f, 11f + i * 73, 1010f, 5f, 0x611e32)
            box(295f, 16f + i * 73, 1010f, 3f, 0xc85942)
        }
        // Gilt frame. The starry mount remains visible around portrait and square pictures.
        box(324f, 44f, 952f, 553f, 0x591e30, 21f)
        box(324f, 36f, 952f, 560f, 0xc36a31, 21f)
        box(324f, 33f, 952f, 553f, 0xffc74d, 20f)
        box(329f, 36f, 942f, 544f, 0xffea92, 17f)
        box(336f, 45f, 928f, 539f, 0xe9a235, 13f)
        box(343f, 53f, 914f, 524f, 0x9e4724, 9f)
        box(346f, 58f, 908f, 516f, 0xffe6aa, 6f)
        gradient(352f, 64f, 896f, 504f, 0x163252, 0x215876)
        for (i in 0..1) {
            for (j in 0..4) {
                val x = if (i == 0) 419f else 1181f
                val y = 114f + 99f * j
                if (j % 2 == 0) snowflake(x, y, 1.2f, 0x396581)
                else star(x, y, 9f, 4, 0x7995a6)
            }
        }

        // Stagger the warm brickwork behind the projecting mantel and hearth.
        box(309f, 610f, 982f, 180f, 0x78303c)
        for (j in 0..3) {
            val y = 624f + 40 * j
            for (i in 0..8) {
                val x = 312f + 108f * i + (j % 2) * 22f
                box(x, y, 103f, 35f, if ((i + j) % 3 == 0) 0xca5143 else 0xb4453e, 6f)
            }
        }
        box(291f, 617f, 1018f, 27f, 0x943038, 6f)
        box(303f, 617f, 994f, 14f, 0xe18b57, 6f)
        box(273f, 595f, 1054f, 28f, 0xffc982, 8f)
        box(273f, 595f, 1054f, 9f, 0xffefbf, 6f)
        box(285f, 791f, 1030f, 27f, 0x82333a, 10f)
        box(285f, 780f, 1030f, 21f, 0xffb66a, 7f)
        box(517f, 636f, 566f, 165f, 0xffcc8b, 35f)
        box(517f, 735f, 566f, 66f, 0xffcc8b)
        box(540f, 650f, 520f, 145f, 0x913537, 23f)
        box(551f, 658f, 498f, 134f, 0x431d30, 19f)
        box(551f, 730f, 498f, 66f, 0x431d30)
        glow(coals, 800f, 777f, 288f, 137f, 193)
        stocking(443f, 0xdd2145, -1f)
        stocking(1157f, 0x008a80, 1f)
    }

    private fun Canvas.stocking(x: Float, color: Int, facing: Float) {
        save()
        translate(x, 615f)
        scale(facing, 1f)
        rotate(-11f)
        line(-18f, 0f, -21f, 21f, 0xffbb60, 6f)
        box(-35f, 16f, 72f, 133f, color, 33f)
        box(-34f, 91f, 113f, 58f, color, 29f)
        drawArc(20f, 91f, 78f, 149f, -90f, 180f, true, fill(0xffedcd))
        snowflake(1f, 66f, .8f, 0xffdca9)
        box(-44f, 8f, 91f, 33f, 0xfff0d7, 9f)
        restore()
    }

    private fun Canvas.fir() {
        box(140f, 631f, 55f, 143f, 0x5d2732)
        for (i in 3 downTo 0) {
            val x = 168f
            val top = 198f + 97 * i
            val w = 88f + i * 29
            val base = top + 161 + 15 * i
            path.rewind()
            path.moveTo(x, top)
            path.cubicTo(x - .32f * w, top + 45, x - .56f * w, base - 75, x - w, base - 13)
            path.quadTo(x - w - 9, base + 3, x - w + 19, base + 9)
            path.quadTo(x, base + 54, x + w - 19, base + 9)
            path.quadTo(x + w + 9, base + 3, x + w, base - 13)
            path.cubicTo(x + .56f * w, base - 75, x + .32f * w, top + 45, x, top)
            drawPath(path, fill(if (i % 2 == 0) 0x078873 else 0x006962))
            path.rewind()
            path.moveTo(x - w + 19, base - 44)
            path.quadTo(x, base + 2, x + w - 32, base - 62)
            ink.strokeWidth = 5f
            fill(0x074949).style = Paint.Style.STROKE
            drawPath(path, ink)
            for (j in 0..(5 + i * 2)) {
                val t = j.toFloat() / (5 + i * 2)
                val bx = x - (w - 19) * (1 - t) * (1 - t) + (w - 32) * t * t
                val by = base - 44 + 92 * t - 110 * t * t
                drawCircle(bx, by, 5f, fill(0xfff1a0))
                bulbs.add(bx to by)
            }
            for (j in 0..(i + 1)) {
                val bx = x + w * (j.toFloat() / (i + 1) - .5f) * 1.36f
                val by = base - 3 + 13 * (j % 2)
                val rgb = when ((i + j) % 3) {
                    0 -> 0xff4147
                    1 -> 0xffb719
                    else -> 0x85e7db
                }
                box(bx - 5, by - 22, 10f, 12f, 0xfcba65, 3f)
                drawCircle(bx, by, 17f, fill(rgb))
                drawCircle(bx - 6, by - 6, 4.5f, fill(0xfffce8, 205))
            }
        }
        glow(light, 168f, 192f, 92f, 92f, 175)
        star(168f, 192f, 48f, 5, 0xffac20)
        star(168f, 189f, 38f, 5, 0xffec6a)
        star(168f, 190f, 18f, 4, 0xffffce)
    }

    private fun Canvas.gift(x: Float, y: Float, w: Float, h: Float, wrap: Int, ribbon: Int) {
        val center = x + w / 2
        box(x, y, w, h, wrap, 6f)
        box(x, y + 13f, w, 9f, 0x842240)
        box(x - 5, y, w + 10, 16f, wrap, 5f)
        box(center - 9, y, 18f, h, ribbon)
        ink.strokeWidth = 7f
        fill(ribbon).style = Paint.Style.STROKE
        for (side in -1..1 step 2) {
            save()
            rotate(side * 28f, center, y)
            drawOval(center - 10, y - 28, center + 10, y, ink)
            restore()
        }
    }

    private fun Canvas.armchair() {
        drawOval(1265f, 764f, 1610f, 818f, fill(0x532337))
        box(1336f, 725f, 28f, 62f, 0x522138, 8f)
        box(1550f, 725f, 28f, 62f, 0x522138, 8f)
        box(1317f, 471f, 273f, 276f, 0xdb3342, 73f)
        box(1337f, 493f, 233f, 188f, 0xae243e, 61f)
        box(1360f, 647f, 190f, 93f, 0x7d213b, 22f)
        box(1330f, 633f, 249f, 67f, 0xf85146, 26f)
        box(1295f, 590f, 72f, 155f, 0xe93447, 33f)
        box(1540f, 590f, 72f, 155f, 0xe93447, 33f)
        drawCircle(1331f, 627f, 33f, fill(0xff6751))
        drawCircle(1576f, 627f, 33f, fill(0xff6751))
        save()
        rotate(12f, 1460f, 584f)
        box(1392f, 538f, 148f, 111f, 0x0d7670, 20f)
        box(1392f, 531f, 148f, 111f, 0x21a58e, 20f)
        snowflake(1466f, 586f, 1.75f, 0xffebc3)
        restore()
        box(1454f, 665f, 80f, 76f, 0xffb03d, 6f)
        repeat(2) { box(1454f, 711f + it * 11, 80f, 5f, 0xffe6be) }
        repeat(9) { line(1458f + 9 * it, 738f, 1458f + 9 * it, 750f, 0xffc258, 4f) }
    }

    private fun Canvas.cat() {
        drawOval(1051f, 813f, 1343f, 856f, fill(0x712235))
        drawOval(1117f, 732f, 1318f, 842f, fill(0xe46c24))
        repeat(3) { line(1202f + 19 * it, 743f, 1200f + 21 * it, 764f, 0xb44923, 9f) }
        drawOval(1081f, 819f, 1167f, 842f, fill(0xffdda3))
        path.rewind()
        path.moveTo(1076f, 772f)
        path.lineTo(1073f, 732f)
        path.lineTo(1111f, 754f)
        path.lineTo(1148f, 749f)
        path.lineTo(1178f, 725f)
        path.lineTo(1177f, 785f)
        drawPath(path, fill(0xff9931))
        drawOval(1072f, 746f, 1180f, 831f, fill(0xff9931))
        ink.strokeWidth = 4f
        fill(0x56273a).style = Paint.Style.STROKE
        repeat(2) {
            val x = 1089f + 45 * it
            drawArc(x, 782f, x + 23, 796f, 18f, 144f, false, ink)
        }
        drawOval(1100f, 799f, 1127f, 817f, fill(0xffdda3))
        drawOval(1124f, 799f, 1151f, 817f, fill(0xffdda3))
        drawOval(1119f, 797f, 1131f, 805f, fill(0x552437))
        path.rewind()
        path.moveTo(1298f, 800f)
        path.quadTo(1289f, 838f, 1168f, 826f)
        ink.strokeWidth = 26f
        fill(0xff9931).style = Paint.Style.STROKE
        drawPath(path, ink)
        line(1168f, 826f, 1196f, 828f, 0xffdda3, 26f)
    }

    private fun Canvas.fire(seconds: Double) {
        val pulse = sin(seconds * 5.2) + .55 * sin(seconds * 12.3)
        glow(coals, 800f, 780f, 402f, 229f, 77 + (pulse * 15).toInt())
        for (i in 0..6) {
            val x = 635f + i * 55
            val wave = seconds * (3.4 + i * .38) + i * 4.7
            val height = 60f + 46 * sin(PI * i / 6).toFloat() +
                (sin(wave) * 11 + sin(wave * 1.71) * 6).toFloat()
            val drift = 17 * sin(wave * .74).toFloat()
            tongue(x, 771f, 58f, height, drift, 0xff5818)
            tongue(x, 771f, 41f, height * .78f, -drift * .65f, 0xffb019)
            tongue(x, 766f, 27f, height * .48f, drift * .52f, 0xffed73)
        }
        for (i in 0..13) {
            val t = ((seconds * (.59 + i % 4 * .14) + i * .37) % 1).toFloat()
            val x = 603f + (i * 193 % 390) + 10 * sin(seconds * 4 + i).toFloat()
            drawCircle(x, 758 - 101 * t, 3.5f - 2f * t, fill(0xffed97, (255 * (1 - t)).toInt()))
        }
        // Split logs catch the firelight along their top edges.
        for (i in 0..1) {
            save()
            translate(705f + 190 * i, 766f)
            rotate(if (i == 0) 4f else -5f)
            box(-113f, -16f, 226f, 36f, 0x692432, 17f)
            line(-93f, -14f, 92f, -14f, 0xf57320, 6f)
            line(-61f, 4f, -18f, 4f, 0x9d3730, 5f)
            line(20f, -3f, 56f, -3f, 0x9d3730, 4f)
            val end = if (i == 0) -97f else 97f
            drawCircle(end, 2f, 17f, fill(0xca5632))
            drawCircle(end, 2f, 8f, fill(0x913331))
            restore()
        }
        for (i in 0..4) {
            val wave = seconds * (4 + .25 * i) + 3 * i
            val x = 698f + 51 * i
            val height = 36f + 12 * sin(wave).toFloat()
            tongue(x, 788f, 35f, height, 13 * cos(wave).toFloat(), 0xff891c)
            tongue(x, 788f, 22f, height * .55f, -6 * sin(wave).toFloat(), 0xffde37)
        }
        glow(coals, 800f, 811f, 213f, 67f, 125 + (pulse * 26).toInt())
    }

    private fun Canvas.tongue(x: Float, y: Float, w: Float, h: Float, lean: Float, rgb: Int) {
        val tip = x + lean
        path.rewind()
        path.moveTo(x, y)
        path.cubicTo(x - w, y, x - w * .6f, y - h * .53f, tip, y - h)
        path.cubicTo(tip - lean * .4f, y - h * .55f, x + w, y - h * .62f, x + w * .61f, y - h * .18f)
        path.quadTo(x + w * .52f, y, x, y)
        path.close()
        drawPath(path, fill(rgb))
    }
}
