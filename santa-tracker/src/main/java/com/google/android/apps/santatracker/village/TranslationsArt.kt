/* Apache-2.0. Translations, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Desktop positions and timing from translations-scene.scss,
 * sass/_elves.scss, sass/_google-home.scss and js/constants.js. See assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.animation.PathInterpolator
import kotlin.math.abs

internal class TranslationsArt(private val assets: AssetManager) {
    private val images = HashMap<String, Bitmap>()
    private val dest = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val blink = PathInterpolator(.455f, .03f, .515f, .955f)
    private val down = PathInterpolator(.25f, .46f, .45f, .94f)
    private val release = PathInterpolator(.755f, .05f, .855f, .06f)

    private fun load(key: String) = images.getOrPut(key) {
        assets.open("translations/" + key + ".png").use { requireNotNull(BitmapFactory.decodeStream(it)) }
    }

    fun image(c: Canvas, key: String, x: Float, y: Float, width: Float, alpha: Int = 255) {
        val bitmap = load(key)
        paint.color = Color.WHITE
        paint.alpha = alpha
        dest.set(x, y, x + width, y + width * bitmap.height / bitmap.width)
        c.drawBitmap(bitmap, null, dest, paint)
    }

    // Draw the two eye paths separately instead of stretching the faces. Sleep between blinks.
    private fun eyes(c: Canvas, time: Long, period: Long, start: Long, key: String,
                     x: Float, y: Float): Long {
        val phase = Math.floorMod(time - start, period)
        val duration = period / 50
        val amount = if (phase >= duration) 1f
            else blink.getInterpolation(abs(1f - 2f * phase / duration))
        c.save()
        c.scale(1f, amount, x + 32, y + 12)
        image(c, key, x, y, 64f)
        c.restore()
        return if (phase < duration) 0 else period - phase
    }

    fun room(c: Canvas, clock: Long, speakingMs: Long): Long {
        image(c, "room", 0f, 0f, 1600f)
        image(c, "elves", 435f, -1f, 451f)
        val first = eyes(c, clock, 10000, 3000, "eyes_0", 515f, 110f)
        val second = eyes(c, clock, 11000, 7200, "eyes_1", 745f, 184f)
        image(c, "desk", 337f, 345f, 925.3f)
        if (speakingMs >= 0) {
            val t = (speakingMs % 2000) / 2000f
            val scale = if (t < .6f) .7f + .5f * t else 1f + (t - .6f) * 2.5f
            val dy = if (t < .6f) 1.5f - 2.5f * t else .6f - t
            c.save()
            c.scale(scale, scale, 1062f, 126f)
            image(c, "waves", 1016f, 91f + dy * 69, 92f, (255 * (1f - t)).toInt())
            c.restore()
        }
        image(c, "speaker", 1000f, 165f, 125f)
        image(c, "warm", 1000f, 165f, 125f, if (speakingMs >= 0 && speakingMs % 600 < 300) 255 else 128)
        image(c, "cool", 1000f, 165f, 125f, if (speakingMs >= 0 && speakingMs % 600 >= 300) 255 else 128)
        image(c, "arrows", 792f, 435f, 16f)
        return minOf(first, second)
    }

    fun button(c: Canvas, name: String, x: Float, y: Float, selected: Boolean, age: Long) {
        val play = name == "play"
        val radius = if (play) 44f else 28f
        val depth = when {
            age !in 0L..(if (play) 2050L else 500L) -> 0f
            age < 200 -> down.getInterpolation(age / 200f)
            !play -> 1f - down.getInterpolation((age - 200) / 300f)
            age < 1200 -> 1f
            else -> 1f - release.getInterpolation((age - 1200) / 850f)
        }
        val offset = if (play) 8f else 4f
        val cy = y + offset * depth
        paint.color = 0x30000000
        c.drawCircle(x + offset * 1.4f, y + offset * 1.7f, radius, paint)
        paint.color = when (name) {
            "play" -> 0xffad1457.toInt()
            "shuffle" -> 0xfff52f00.toInt()
            else -> 0xff8f0093.toInt()
        }
        c.drawCircle(x, y + offset, radius, paint)
        if (selected) {
            paint.color = Color.WHITE
            c.drawCircle(x, cy, radius + 5, paint)
        }
        paint.color = when (name) {
            "play" -> 0xffd81b60.toInt()
            "shuffle" -> 0xffff3f00.toInt()
            else -> 0xffad00ad.toInt()
        }
        c.drawCircle(x, cy, radius, paint)
        val half = if (play) 27f else 16f
        image(c, name, x - half, cy - half, 2 * half)
    }
}
