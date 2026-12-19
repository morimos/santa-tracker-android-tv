/* Apache-2.0. Native adaptation of Santa Tracker Web, static/scenes/traditions.
 * Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Original art, typography and text credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.view.accessibility.AccessibilityEvent
import com.google.android.apps.santatracker.R
import kotlin.math.hypot

@SuppressLint("ViewConstructor") // Created only by TraditionsActivity with its restored model.
internal class TraditionsView(context: VillageScreen, val model: TraditionsModel) : View(context) {
    private val ui = context.ui
    private val script = resources.getFont(R.font.lobster)
    private val regular = resources.getFont(R.font.sans)
    private val medium = Typeface.create(regular, 600, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
    }
    private val icon = context.assets.traditionImage("icon")
    private val small = context.assets.traditionImage("pins_small")
    private val large = context.assets.traditionImage("pins_large")
    private val previous = context.assets.traditionImage("previous")
    private val next = context.assets.traditionImage("next")
    private val globe = context.assets.traditionImage("globe")
    private val atlas = TraditionsAtlas(context.assets)
    private var page: TraditionsAtlas.Page? = null
    private var camera = model.camera
    private var appeared = 0L
    private var story: Story? = null

    init {
        isFocusableInTouchMode = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        showLocation()
    }

    fun press(key: TraditionKey): Boolean {
        val index = model.index
        val detail = model.detail
        val line = model.scroll
        if (!model.handle(key, story?.maxScroll ?: 0, 3)) return false
        if (detail != model.detail || index != model.index) {
            showLocation()
            sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED)
        } else if (line != model.scroll) {
            invalidate()
            sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED)
        }
        return true
    }

    private fun showLocation() {
        val place = model.current
        story = if (model.detail) Story(ui[place.storyKey]) else null
        model.clampScroll(story?.maxScroll ?: 0)
        contentDescription = if (model.detail) {
            listOf(ui[place.titleKey], ui[place.storyKey], ui["traditions_detail"]).joinToString(". ")
        } else {
            listOf(ui["scene_traditions"], ui[place.titleKey], ui["traditions_map"]).joinToString(". ")
        }
        val target = model.camera
        // Moving focus around the world only redraws the markers.
        if (page == null || camera != target) {
            camera = target
            page = null
            atlas.request(target, if (model.detail) place.id else null) {
                page = it
                appeared = SystemClock.uptimeMillis()
                invalidate()
            }
        } else invalidate()
    }

    fun close() {
        atlas.close()
        page = null
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width.toFloat() / VW, height.toFloat() / VH)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width - VW * scale) / 2, (height - VH * scale) / 2)
        canvas.scale(scale, scale)
        canvas.clipRect(0, 0, VW, VH)
        canvas.drawColor(TraditionsAtlas.SEA)
        val location = page
        if (location != null) {
            val remaining = if (model.detail)
                (1f - (SystemClock.uptimeMillis() - appeared) / 200f).coerceIn(0f, 1f) else 0f
            val ease = remaining * remaining
            val x = camera.x(model.current.x)
            val y = camera.y(model.current.y)
            canvas.save()
            canvas.scale(1f + .055f * ease, 1f + .055f * ease, x, y)
            image(canvas, location.map, 0f, 0f, VW.toFloat(), VH.toFloat())
            canvas.restore()
            if (!model.detail) {
                for (other in model.places) if (other != model.current) pin(canvas, other, false)
            }
            // London and Paris are closer than the radius of a full-size selected marker.
            // Keep the focus ring clear of the neighbouring pin's centre on the overview.
            canvas.save()
            if (!model.detail) {
                val distance = model.places.minOf {
                    if (it == model.current) Float.MAX_VALUE else hypot(camera.x(it.x) - x, camera.y(it.y) - y)
                }
                val size = (distance / 40f).coerceIn(.6f, 1f)
                canvas.scale(size, size, x, y)
            }
            pin(canvas, model.current, true)
            canvas.restore()
            if (!model.detail) callout(canvas)
            location.art?.let { image(canvas, it, 1200f + 400 * ease, 48f - 400 * ease, 310f) }
            if (remaining > 0) postInvalidateOnAnimation()
        }
        if (model.detail) {
            story?.draw(canvas)
            controls(canvas)
        } else {
            heading(canvas)
            val hint = ui["traditions_map"]
            val half = measure(hint, medium, 26f, 1360f) / 2 + 38
            box(canvas, 800f - half, 785f, 800f + half, 850f, 33f, TEAL)
            label(canvas, hint, 800f, 818f, Color.WHITE)
        }
        canvas.restore()
    }

    private fun image(c: Canvas, bitmap: Bitmap, x: Float, y: Float, w: Float, h: Float = w) {
        paint.color = Color.WHITE
        c.drawBitmap(bitmap, null, RectF(x, y, x + w, y + h), paint)
    }

    private fun box(c: Canvas, x: Float, y: Float, right: Float, bottom: Float, r: Float, fill: Int) {
        paint.color = 0x2515363c
        c.drawRoundRect(x + 6, y + 7, right + 6, bottom + 7, r, r, paint)
        paint.color = fill
        c.drawRoundRect(x, y, right, bottom, r, r, paint)
    }

    private fun measure(value: String, face: Typeface, size: Float, limit: Float): Float {
        text.typeface = face
        text.textSize = size
        text.fitLabel(value, limit)
        return text.measureText(value)
    }

    private fun label(c: Canvas, value: String, x: Float, y: Float, color: Int) {
        text.color = color
        c.drawText(value, x, y - (text.ascent() + text.descent()) * .5f, text)
    }

    private fun heading(c: Canvas) {
        val title = ui["scene_traditions"]
        val w = measure(title, script, 43f, 738f)
        box(c, 82f, 52f, 198f + w, 128f, 38f, Color.WHITE)
        image(c, icon, 58f, 27f, 123f)
        label(c, title, 166f + w / 2, 88f, INK)
    }

    private fun pin(c: Canvas, place: Tradition, selected: Boolean) {
        val strip = if (selected) large else small
        val w = strip.width / 10
        val offset = w * place.pin
        val cx = camera.x(place.x)
        val cy = camera.y(place.y)
        // The colored discs have different insets inside the equally spaced sprite cells.
        val x = cx - (24f + PIN_INSETS[place.pin]) * if (selected) 1f else .5f
        val y = cy - if (selected) 30.5f else 15f
        if (selected) {
            paint.color = 0x3314374b
            c.drawCircle(cx, cy + 3, 32f, paint)
            paint.color = Color.WHITE
            c.drawCircle(cx, cy, 30f, paint)
        }
        paint.color = Color.WHITE
        c.drawBitmap(strip, Rect(offset, 0, offset + w, strip.height),
            RectF(x, y, x + w * .5f, y + strip.height * .5f), paint)
    }

    private fun callout(c: Canvas) {
        val name = ui[model.current.titleKey]
        val half = measure(name, medium, 27f, 435f) / 2 + 23
        val (cx, cy) = model.labelCenter(half)
        box(c, cx - half, cy - 26, cx + half, cy + 26, 26f, Color.WHITE)
        label(c, name, cx, cy, TEAL)
    }

    private fun controls(c: Canvas) {
        val back = ui["traditions-prev"]
        val forward = ui["traditions-next"]
        val world = "OK   " + ui["traditions-world"]
        val widths = listOf(back, forward, world).map { measure(it, medium, 25f, 380f) }
        val half = (widths.sum() + 300) / 2
        var left = 800f - half + 20
        box(c, 800f - half, 776f, 800f + half, 851f, 38f, TEAL)
        fun item(value: String, bitmap: Bitmap, w: Float) {
            paint.color = if (bitmap == globe) 0xff00a678.toInt() else Color.WHITE
            c.drawCircle(left + 24, 814f, 24f, paint)
            image(c, bitmap, left + 4, 794f, 40f)
            measure(value, medium, 25f, 380f)
            label(c, value, left + 62 + w / 2, 814f, Color.WHITE)
            left += w + 99
        }
        item(back, previous, widths[0])
        item(forward, next, widths[1])
        item(world, globe, widths[2])
    }

    /** Keep whole lines on screen, also for scripts with tall glyphs or fallback fonts. */
    private inner class Story(value: String) {
        private val body = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = regular
            textLocale = ui.locale
            textSize = 27f
            color = INK
        }
        private val layout = StaticLayout.Builder.obtain(value, 0, value.length, body, 465)
            .setLineSpacing(0f, 1.16f).setUseLineSpacingFromFallbacks(true).build()
        private val h = if (layout.height <= 540) layout.height else 485
        val maxScroll = (0 until layout.lineCount).first { layout.height - layout.getLineTop(it) <= h }

        fun draw(c: Canvas) {
            val height = 151f + h + if (maxScroll == 0) 0f else 42f
            val top = 405f - height / 2
            box(c, 84f, top, 621f, top + height, 7f, 0xf6ffffff.toInt())
            val name = ui[model.current.titleKey]
            measure(name, script, 52f, 466f)
            label(c, name, 352f, top + 55f, INK)
            paint.color = 0xffa4afaa.toInt()
            for (i in 0..58) c.drawCircle(120f + i * 8, top + 98f, 1.45f, paint)
            val line = model.scroll
            val offset = layout.getLineTop(line)
            var end = line + 1
            while (end < layout.lineCount && layout.getLineTop(end + 1) - offset <= h) end++
            val y = top + 119f
            c.save()
            c.translate(120f, y)
            c.clipRect(0, 0, layout.width, layout.getLineTop(end) - offset)
            c.translate(0f, -offset.toFloat())
            layout.draw(c)
            c.restore()
            if (maxScroll > 0) {
                paint.color = 0xffd0e7e5.toInt()
                c.drawRoundRect(599f, y, 605f, y + h, 3f, 3f, paint)
                val unit = h.toFloat() / layout.height
                paint.color = 0xff008c83.toInt()
                c.drawRoundRect(599f, y + offset * unit, 605f, y + (offset + h) * unit, 3f, 3f, paint)
                val hint = ui["traditions_scroll"]
                measure(hint, medium, 24f, 465f)
                label(c, hint, 352f, y + h + 34, TEAL)
            }
        }
    }

    companion object {
        private val PIN_INSETS = floatArrayOf(0f, 2f, 3.5f, 5.5f, 7f, 8.5f, 10.5f, 8.5f, 14f, 15.5f)
        private const val TEAL = 0xff134e5c.toInt()
        private const val INK = 0xff424242.toInt()
    }
}
