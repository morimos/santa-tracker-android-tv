/* Licensed under Apache-2.0. Native remote adaptation of Google Santa Tracker Web,
 * Copyright 2020 Google LLC. See assets/legal/family-guide-sources.json. */
package com.google.android.apps.santatracker.village

import android.graphics.*
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import com.google.android.apps.santatracker.R
import java.util.concurrent.ForkJoinPool

/** Four illustrated topics and the original TV help. No WebView or external links. */
@android.annotation.SuppressLint("ViewConstructor")
internal class FamilyGuideView(screen: VillageActivity, saved: Bundle?) : View(screen) {
    private val ui = screen.ui
    private val model = FamilyGuide(saved?.getInt("topic") ?: 0, saved?.getIntArray("columns"))
    val selected get() = model.card?.stop
    private val title = resources.getFont(R.font.lobster)
    private val body = resources.getFont(R.font.sans)
    private val bold = Typeface.create(body, 700, false)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val blue = 0xff244d71.toInt()
    private val accent = 0xff0069bd.toInt()
    private val sky = 0xffb7eef6.toInt()
    private val paper = 0xffecf5ff.toInt()
    private val images = mutableMapOf<Stop, Bitmap>()
    private var hero: Bitmap? = null

    init {
        isFocusableInTouchMode = true
        describe()
    }

    private fun describe() {
        contentDescription = model.card?.let { ui[it.stop.labelKey] + ". " + ui[it.description] } ?: ui["help"]
    }

    fun move(way: Way): Boolean {
        if (!model.move(way)) return false
        describe()
        invalidate()
        return true
    }

    fun save() = Bundle().apply {
        putInt("topic", model.row)
        putIntArray("columns", model.selections())
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // The large desktop illustration only needs to fill a third of a TV.
        ForkJoinPool.commonPool().execute {
            fun decode(file: String, sample: Int) = context.assets.open("dorf/$file.png").use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })!!
            }
            val art = decode("family-bg", 4)
            val gallery = FamilyGuide.topics.flatten().associate {
                val key = it.stop.asset + if (it.stop == Stop.BOOK) "" else "_preview"
                it.stop to decode(key, 2)
            }
            android.os.Handler(context.mainLooper).post {
                if (!isAttachedToWindow) return@post
                hero = art
                images.putAll(gallery)
                invalidate()
            }
        }
    }

    // A guide instance only displays the fixed labels and ten descriptions in its locale.
    private data class Label(val value: String, val w: Int, val h: Int, val size: Int,
                             val font: Typeface, val tint: Int, val center: Boolean)
    private val layouts = mutableMapOf<Label, StaticLayout>()
    private val fallbackSky = LinearGradient(0f, 0f, 0f, 253f, sky, Color.WHITE, Shader.TileMode.CLAMP)
    private val strip = Rect()
    private val skyBounds = Rect(0, -44, 1040, 253)
    private val artBounds = Rect(1040, -44, 1600, 253)
    private val picture = RectF()
    private val clip = Path()

    private fun measureLabel(label: Label): StaticLayout {
        val (value, w, h, size, font, color, center) = label
        val pen = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            textLocale = ui.locale
            this.color = color
        }
        var px = size
        var block: StaticLayout
        do {
            pen.textSize = px.toFloat()
            px--
            block = StaticLayout.Builder.obtain(value, 0, value.length, pen, w)
                .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(true).build()
        } while (block.height > h && px > 0)
        return block
    }

    /** Measure actual wrapped text, including fallback scripts and accents. */
    private fun Canvas.text(value: String, x: Int, y: Int, w: Int, h: Int, size: Int,
                            font: Typeface = body, color: Int = blue, center: Boolean = false) {
        val key = Label(value, w, h, size, font, color, center)
        val block = layouts.getOrPut(key) { measureLabel(key) }
        save()
        translate(x.toFloat(), y + (h - block.height) / 2f)
        block.draw(this)
        restore()
    }

    private fun Canvas.box(x: Int, y: Int, w: Int, h: Int, radius: Float, color: Int) {
        ink.color = color
        drawRoundRect(x.toFloat(), y.toFloat(), (x+w).toFloat(), (y+h).toFloat(), radius, radius, ink)
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        save()
        scale(width.toFloat() / VW, height.toFloat() / VH)
        drawColor(paper)
        ink.shader = fallbackSky
        drawRect(0f, 0f, 1600f, 253f, ink)
        ink.shader = null
        hero?.let {
            ink.color = Color.WHITE
            // Extend the unpainted strip of sky to keep the horizon continuous.
            strip.set(0, 0, 3, it.height)
            drawBitmap(it, strip, skyBounds, ink)
            drawBitmap(it, null, artBounds, ink)
        }
        text(ui["familyguide_title"], 72, 30, 930, 91, 61, title)
        text(ui["familyguide_body"], 74, 122, 930, 111, 26)
        val card = model.card
        for (i in 0..FamilyGuide.topics.size) {
            val label = if (i == FamilyGuide.topics.size) ui["help"] else ui["familyguide_nav_link_0${i + 1}"]
            val y = 298 + i * 96
            val active = i == model.row
            box(70, y, 286, 78, 39f, if (active) accent else Color.WHITE)
            text(label.replaceFirstChar { it.titlecase(ui.locale) }, 84, y + 3, 258, 72, 27, bold,
                if (active) Color.WHITE else blue, true)
        }
        text("↑ ↓    " + ui["select"], 70, 793, 286, 51, 23, bold, blue, true)
        if (card == null) {
            box(402, 295, 1128, 553, 32f, Color.WHITE)
            text(ui["scene_family"], 435, 396, 1062, 85, 52, title, blue, true)
            text("OK   ·   " + ui["help"], 435, 515, 1062, 80, 36, bold, accent, true)
        } else {
            val group = "familyguide_group_0${model.row + 1}"
            val cards = FamilyGuide.topics[model.row]
            val story = model.row == 3
            text(ui[group + "_title"], 404, 272, if (cards.size > 1) 940 else 1120, if (story) 130 else 64, 42, bold)
            if (!story) text(ui[group + "_body"], 405, 337, 1120, 86, 24)
            val step = minOf(369, 1144 / cards.size)
            val w = step - 24
            cards.forEachIndexed { index, item ->
                val x = 405 + (1144 - cards.size * step) / 2 + step * index
                val active = item == card
                val y = if (active) 443 else 451
                box(x, y + 7, w, 221, 21f, 0x18244471)
                if (active) box(x - 6, y - 6, w + 12, 233, 27f, accent)
                box(x, y, w, 221, 21f, Color.WHITE)
                picture.set(x + 6f, y + 6f, x + w - 6f, y + 153f)
                save()
                clip.rewind()
                clip.addRoundRect(picture, 16f, 16f, Path.Direction.CW)
                clipPath(clip)
                drawColor(item.stop.cardColor())
                images[item.stop]?.let {
                    val scale = maxOf(picture.width()/it.width, picture.height()/it.height)
                    // Most Web previews place the characters along the bottom edge.
                    picture.top = picture.bottom - it.height * scale
                    picture.right = picture.left + it.width * scale
                    drawBitmap(it, null, picture, ink)
                }
                restore()
                text(ui[item.stop.labelKey], x + 7, y + 154, w - 14, 64, 26, bold,
                    if (active) accent else blue, true)
            }
            if (cards.size > 1) text("←    →", 1352, 280, 176, 49, 35, bold, accent, true)
            box(398, 701, 1132, 147, 24f, Color.WHITE)
            text(ui[card.description], 424, 709, 805, 130, 25)
            text(ui["familyguide_card_age"], 1250, 708, 251, 51, 22, bold, blue, true)
            box(1249, 763, 255, 64, 32f, 0xffcf0054.toInt())
            text("OK  ·  " + ui["play"], 1261, 765, 231, 59, 24, bold, Color.WHITE, true)
        }
        restore()
    }
}
