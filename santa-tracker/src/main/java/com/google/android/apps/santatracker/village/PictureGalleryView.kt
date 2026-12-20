// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color.WHITE
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import com.google.android.apps.santatracker.R
import java.text.NumberFormat

/** The full-screen ImageView below this overlay owns the animated drawable and its callbacks. */
@android.annotation.SuppressLint("ViewConstructor")
internal class PictureGalleryView(screen: VillageScreen, private val nav: PictureNavigation) : View(screen) {
    private val ui = screen.ui
    private val title = resources.getFont(R.font.lobster)
    private val sans = Typeface.create(resources.getFont(R.font.sans), 650, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textLocale = ui.locale }
    private val bounds = RectF()
    private var controls = true
    private val hideControls = Runnable { controls = false; invalidate() }
    private val sky = LinearGradient(0f, 0f, 0f, VH.toFloat(),
        0xff101947.toInt(), 0xff175486.toInt(), Shader.TileMode.CLAMP)
    private val gold = 0xffffce4d.toInt()
    private val mint = 0xff75f2d1.toInt()
    private val navy = 0xff10244d.toInt()
    private val mb = NumberFormat.getNumberInstance(ui.locale).apply { maximumFractionDigits = 2 }
    private val back = "↩  ${ui["back"]}"
    private val action get() = when {
        !nav.selecting -> ui["gallery_select"]
        nav.selected.isEmpty() -> ui["cancel"]
        else -> ui["delete"]
    }

    val thumbnails = mutableMapOf<Long, Bitmap?>()
    private var usedBytes: Long? = 0L
    var pictures = emptyList<Picture>()
        set(value) {
            field = value
            usedBytes = PicturePolicy.usedBytes(value.map { it.size })
        }
    var busy = true
    var failed = false
    var unavailable = false
    var decoding = false

    init {
        isFocusableInTouchMode = true
        setDefaultFocusHighlightEnabled(false)
    }

    fun changed() {
        removeCallbacks(hideControls)
        controls = true
        if (nav.fullscreen && !busy && !failed && !unavailable && !decoding) postDelayed(hideControls, 5000L)
        contentDescription = when {
            busy -> ui["gallery_title"]
            failed -> ui["gallery_error"]
            pictures.isEmpty() -> ui["gallery_empty"]
            unavailable -> ui["gallery_unavailable"]
            nav.header -> action
            else -> pictures[nav.index].name + if (nav.selecting) "  " + ui("gallery_selected", nav.selected.size) else ""
        }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(hideControls)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        save()
        val scale = minOf(width.toFloat() / VW, height.toFloat() / VH)
        translate((width - VW * scale) / 2f, (height - VH * scale) / 2f)
        scale(scale, scale)
        if (nav.fullscreen && !busy && !failed) {
            if (decoding) label("…", 800f, 446f, 64f, 100f)
            if (unavailable) label(ui["gallery_unavailable"], 800f, 440f, 42f, 1340f)
            if (controls) {
                pill(290f, 782f, 1020f, 72f, 0xe5091738.toInt())
                label("←   ${nav.index + 1}  /  ${pictures.size}   →          ↓  ${ui["delete"]}          $back",
                    800f, 818f, 28f, 944f)
            }
        } else {
            winter()
            label(ui["gallery_title"], 94f, 80f, 64f, 740f, font = title, left = true)
            if (!busy && !failed) quota()
            when {
                busy -> label("…", 800f, 446f, 64f, 100f)
                failed -> message(ui["gallery_error"], "OK  ${ui["open"]}        $back")
                pictures.isEmpty() -> message(ui["gallery_empty"], back)
                else -> grid()
            }
        }
        restore()
    }

    private fun Canvas.winter() {
        paint.shader = sky
        drawPaint(paint)
        paint.shader = null
        paint.color = 0x45ffffff
        for (i in 0..105) drawCircle((i * 257 % VW).toFloat(), (i * i * 31 % VH).toFloat(), 1f + i % 4, paint)
        paint.color = 0x152dbbea
        drawOval(-550f, 630f, 1200f, 1280f, paint)
        paint.color = 0x2050dcff
        drawOval(620f, 685f, 2120f, 1120f, paint)
    }

    private fun Canvas.message(text: String, hint: String) {
        // A little winter landscape in a white photo frame.
        save()
        rotate(-7f, 800f, 390f)
        pill(670f, 294f, 260f, 204f, WHITE, 22f)
        pill(684f, 308f, 232f, 154f, 0xff5684d6.toInt(), 14f)
        paint.color = gold
        drawCircle(857f, 352f, 21f, paint)
        clipRect(684f, 308f, 916f, 462f)
        paint.color = 0xffb6ecfc.toInt()
        drawOval(634f, 392f, 882f, 568f, paint)
        paint.color = 0xffeffaff.toInt()
        drawOval(745f, 408f, 1018f, 588f, paint)
        restore()
        label(text, 800f, 586f, 38f, 1320f)
        label(hint, 800f, 817f, 28f, 1320f)
    }

    private fun Canvas.quota() {
        val used = usedBytes
        val count = pictures.size
        val limits = PicturePolicy
        val full = count >= limits.MAX_COUNT || used == null || used >= limits.MAX_BYTES
        val warning = count >= limits.WARN_COUNT || used == null || used >= limits.WARN_BYTES
        val tone = if (full) 0xffff987e.toInt() else if (warning) gold else mint
        fun meter(x: Float, text: String, fraction: Float) {
            label(text, x + 140f, 59f, 28f, 280f)
            pill(x, 90f, 280f, 12f, 0x45ffffff)
            if (fraction > 0) pill(x, 90f, 280f * minOf(fraction, 1f), 12f, tone)
        }
        meter(900f, "$count  /  ${limits.MAX_COUNT}", count.toFloat() / limits.MAX_COUNT)
        val amount = if (used == null) "?" else mb.format(used / 1e6)
        meter(1226f, "$amount  /  ${mb.format(limits.MAX_BYTES / 1e6)} MB", (used ?: 0L).toFloat() / limits.MAX_BYTES)
        if (warning) {
            val message = when {
                used == null -> ui["gallery_unavailable"]
                full -> ui["gallery_full"]
                else -> ui["gallery_warning"]
            }
            label(message, 94f, 165f, 32f, 560f, tone, left = true)
        }
    }

    private fun Canvas.grid() {
        if (nav.selecting) label(ui("gallery_selected", nav.selected.size), 850f, 165f, 30f, 370f, mint)
        if (nav.header) pill(1073f, 124f, 440f, 82f, gold)
        pill(1080f, 131f, 426f, 68f, if (nav.header) WHITE else 0xff5940bd.toInt())
        label((if (nav.header) "OK   " else "↑   ") + action, 1293f, 165f, 29f, 376f, if (nav.header) navy else WHITE)
        for (index in nav.visible) {
            save()
            translate(94f + index % PictureNavigation.COLUMNS * 362f,
                236f + (index / PictureNavigation.COLUMNS - nav.firstRow) * 272f)
            card(pictures[index], index == nav.index && !nav.header)
            restore()
        }
        val hint = when {
            nav.header -> "↓      OK  $action"
            nav.selecting -> "↔  ↕      OK  ${ui["select"]}"
            else -> "↔  ↕      OK  ${ui["open"]}"
        }
        pill(94f, 786f, 1412f, 66f, 0x88081b44.toInt())
        label("$hint        $back", 130f, 819f, 28f, 1040f, left = true)
        label("${nav.index + 1}  /  ${pictures.size}", 1380f, 819f, 28f, 186f)
    }

    private fun Canvas.card(item: Picture, focused: Boolean) {
        val marked = item.id in nav.selected
        pill(0f, 8f, 326f, 236f, 0x55041b47, 24f)
        if (focused) {
            scale(1.035f, 1.035f, 163f, 118f)
            pill(-8f, -8f, 342f, 252f, gold, 32f)
            pill(-3f, -3f, 332f, 242f, navy, 27f)
        }
        pill(0f, 0f, 326f, 236f, if (marked) mint else WHITE, 24f)
        pill(12f, 12f, 302f, 212f, 0xffedf5fc.toInt(), 15f)
        val bitmap = thumbnails[item.id]
        if (bitmap == null) {
            val text = if (item.id in thumbnails) ui["gallery_unavailable"] else "…"
            label(text, 163f, 118f, 24f, 280f, navy)
        } else {
            val size = minOf(302f / bitmap.width, 212f / bitmap.height)
            val x = (326f - bitmap.width * size) / 2
            val y = (236f - bitmap.height * size) / 2
            bounds.set(x, y, 326f - x, 236f - y)
            drawBitmap(bitmap, null, bounds, paint)
        }
        if (item.name.endsWith(".gif")) {
            pill(18f, 174f, 72f, 42f, 0xdd10244d.toInt())
            label("GIF", 54f, 195f, 21f, 60f)
        }
        if (nav.selecting) {
            pill(250f, 14f, 60f, 60f, navy)
            pill(255f, 19f, 50f, 50f, if (marked) mint else WHITE)
            if (marked) label("✓", 280f, 44f, 35f, 44f, navy)
        }
    }

    private fun Canvas.pill(x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = h / 2) {
        paint.color = color
        drawRoundRect(x, y, x + w, y + h, r, r, paint)
    }

    private fun Canvas.label(value: String, x: Float, y: Float, size: Float, limit: Float,
                             color: Int = WHITE, font: Typeface = sans, left: Boolean = false) {
        paint.typeface = font
        paint.textAlign = if (left) Paint.Align.LEFT else Paint.Align.CENTER
        paint.textSize = size
        paint.fitLabel(value, limit)
        paint.color = color
        drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }
}
