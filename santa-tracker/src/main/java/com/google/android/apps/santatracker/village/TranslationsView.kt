/* Apache-2.0. Native adaptation of Google Santa Tracker Web, static/scenes/translations.
 * Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * The artwork, language labels and Elvish recordings are credited in assets/legal. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.animation.PathInterpolator
import com.google.android.apps.santatracker.R
import java.util.Locale

@SuppressLint("ViewConstructor") // Built by TranslationsActivity with the restored language pair.
internal class TranslationsView(context: VillageScreen, val model: TranslationsModel) : View(context) {
    private val ui = context.ui
    private val art = TranslationsArt(context.assets)
    private val font = Typeface.create(resources.getFont(R.font.sans), 600, false)
    private val labels = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = font
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slide = PathInterpolator(.785f, .135f, .15f, .86f)
    private val phrases = HashMap<Pair<String, Int>, StaticLayout>()
    private var previous: TranslationState? = null
    private var pressed = ""
    private var changedAt = 0L
    private var reading = Reading.IDLE
    private var speakingAt = 0L
    private var active = false
    private val createdAt = SystemClock.uptimeMillis()
    private val nextBlink = Runnable { invalidate() }

    init {
        isFocusableInTouchMode = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        describe()
    }

    fun visible(show: Boolean) {
        active = show
        if (show) invalidate() else removeCallbacks(nextBlink)
    }

    fun reading(state: Reading) {
        reading = state
        speakingAt = SystemClock.uptimeMillis()
        describe()
        if (state == Reading.UNAVAILABLE) announceForAccessibility(ui["tr_unavailable"])
        invalidate()
    }

    fun press(key: TranslationKey): TranslationAction {
        val before = model.state()
        val action = model.handle(key)
        if (action == TranslationAction.EXIT) return action
        reading = Reading.IDLE
        previous = before.takeIf { it.phrase != model.phrase }
        pressed = when {
            action == TranslationAction.LISTEN -> "play"
            previous == null -> ""
            key == TranslationKey.LEFT -> "arrow-key-left"
            key == TranslationKey.RIGHT -> "arrow-key-right"
            else -> "shuffle"
        }
        changedAt = SystemClock.uptimeMillis()
        describe()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED)
        invalidate()
        return action
    }

    private fun language(code: String) = ui[code + "_language_name"]
    private fun role() = if (model.focus == TranslationFocus.FROM) ui["tr_source"] else ui["tr_target"]
    private fun panelDescription(code: String) = if (code == PhraseTable.ELVISH)
        language(code) else language(code) + " · " + model.table.text(model.phrase, code)

    private fun describe() {
        contentDescription = when {
            model.choosing -> role() + " · " + language(model.table.languages[model.cursor]) +
                " · " + (model.cursor + 1) + "/" + model.table.languages.size
            model.focus == TranslationFocus.SHUFFLE -> ui["tr_shuffle"]
            model.focus != TranslationFocus.PLAY -> role() + " · " + language(model.selected)
            else -> listOf(ui["scene_translations"], panelDescription(model.source),
                panelDescription(model.target), hint()).joinToString(" · ")
        }
    }

    private fun hint() = when {
        model.focus != TranslationFocus.PLAY -> ui["tr_options"]
        reading == Reading.UNAVAILABLE -> ui["tr_unavailable"]
        reading == Reading.PREPARING -> language(model.target) + " …"
        else -> ui["tr_controls"]
    }

    private fun label(c: Canvas, value: String, x: Float, y: Float, size: Float, width: Float,
                      color: Int = Color.WHITE) {
        labels.textSize = size
        labels.color = color
        labels.fitLabel(value, width)
        c.drawText(value, x, y - (labels.descent() + labels.ascent()) / 2, labels)
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val age = now - changedAt
        val speaking = reading == Reading.SPEAKING
        val scale = minOf(width.toFloat() / VW, height.toFloat() / VH)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width - VW * scale) / 2, (height - VH * scale) / 2)
        canvas.scale(scale, scale)
        canvas.clipRect(0, 0, VW, VH)
        val blinkIn = art.room(canvas, now - createdAt, if (speaking) now - speakingAt else -1)
        val progress = slide.getInterpolation((age / 650f).coerceIn(0f, 1f))
        panel(canvas, true, progress)
        panel(canvas, false, progress)
        fun button(icon: String, x: Float, y: Float, focus: TranslationFocus? = null) {
            art.button(canvas, icon, x, y, model.focus == focus, if (pressed == icon) age else -1L)
        }
        button("shuffle", 1178f, 547f, TranslationFocus.SHUFFLE)
        button("arrow-key-left", 685f, 666f)
        button("play", 800f, 666f, TranslationFocus.PLAY)
        button("arrow-key-right", 915f, 666f)
        paint.color = if (reading == Reading.UNAVAILABLE) 0xff912e3a.toInt() else 0xff814617.toInt()
        canvas.drawRoundRect(401f, 746f, 1199f, 805f, 30f, 30f, paint)
        label(canvas, hint(), 800f, 776f, 26f, 740f)
        if (model.choosing) picker(canvas)
        canvas.restore()
        removeCallbacks(nextBlink)
        if (active) {
            val animating = pressed.isNotEmpty() && age < (if (pressed == "play") 2050 else 650)
            if (speaking || animating || blinkIn == 0L) postInvalidateOnAnimation()
            else postDelayed(nextBlink, blinkIn)
        }
    }

    private fun panel(c: Canvas, left: Boolean, progress: Float) {
        val x = if (left) 386f else 837f
        val code = if (left) model.source else model.target
        val selected = model.focus == (if (left) TranslationFocus.FROM else TranslationFocus.TO)
        paint.color = if (left) 0xff8d23a9.toInt() else 0xffd71a5f.toInt()
        c.drawRect(x, 405f, x + 377, 549f, paint)
        paint.color = 0x4d724826
        c.drawRect(x, 405f, x + 377, 417f, paint)
        c.drawRect(x, 417f, x + 12, 549f, paint)
        c.save()
        c.clipRect(x + 12, 417f, x + 377, 549f)
        val old = previous
        val direction = if (pressed == "arrow-key-left" ||
            (pressed == "shuffle" && old != null && old.phrase > model.phrase)) -1 else 1
        val center = x + if (left) 194f else 186f
        if (old != null && progress < 1f) {
            phrase(c, if (left) old.source else old.target, old.phrase,
                center - direction * progress * 377, 1f - progress)
        }
        val change = if (old == null) 1f else progress
        phrase(c, code, model.phrase, center + direction * (1f - change) * 377, change)
        c.restore()
        if (selected) {
            paint.color = Color.WHITE
            c.drawRoundRect(x - 5, 544f, x + 382, 605f, 8f, 8f, paint)
        }
        paint.color = if (selected) 0xffffe8b6.toInt() else 0xffed7700.toInt()
        c.drawRect(x, 549f, x + 377, 600f, paint)
        val name = language(code) + if (left && code == model.detected) " · " + ui["detected"] else ""
        val available = if (left) 311f else 262f
        label(c, name, x + 14 + available / 2, 575f, 24f, available,
            if (selected) 0xff803410.toInt() else Color.WHITE)
        art.image(c, if (selected) "dropdown-arrow-active" else "dropdown-arrow",
            x + available + 26, 570f, 20f)
    }

    private fun phrase(c: Canvas, code: String, index: Int, x: Float, opacity: Float) {
        val alpha = (255 * opacity).toInt().coerceIn(0, 255)
        if (code == PhraseTable.ELVISH) {
            art.image(c, "elf_" + index, x - 134f, if (index < 2) 451f else 439f, 268f, alpha)
            return
        }
        val layout = phrases.getOrPut(code to index) { layout(code, model.table.text(index, code)) }
        c.save()
        c.translate(x - layout.width / 2f, 480f - layout.height / 2f)
        layout.paint.alpha = alpha
        layout.draw(c)
        c.restore()
    }

    private fun layout(code: String, value: String): StaticLayout {
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = font
            textLocale = Locale.forLanguageTag(code)
            textSize = if (value.length > 12) 34f else 46f
            color = Color.WHITE
        }
        while (true) {
            val block = StaticLayout.Builder.obtain(value, 0, value.length, text, 323)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setUseLineSpacingFromFallbacks(true).build()
            if ((block.height <= 118 && block.lineCount <= 3) || text.textSize <= 16f) return block
            text.textSize -= 1f
        }
    }

    private fun picker(c: Canvas) {
        val codes = model.table.languages
        val start = (model.cursor - 4).coerceIn(0, codes.size - 9)
        c.drawColor(0x940d1826.toInt())
        paint.color = Color.WHITE
        c.drawRoundRect(449f, 76f, 1151f, 824f, 32f, 32f, paint)
        val accent = if (model.focus == TranslationFocus.FROM) 0xff8d23a9.toInt() else 0xffbd154e.toInt()
        label(c, role(), 800f, 136f, 37f, 610f, accent)
        for (row in 0 until 9) {
            val index = start + row
            val code = codes[index]
            val y = 218f + 62 * row
            val selected = index == model.cursor
            if (selected) {
                paint.color = accent
                c.drawRoundRect(471f, y - 30, 1129f, y + 30, 17f, 17f, paint)
            }
            val color = if (selected) Color.WHITE else 0xff423549.toInt()
            if (code == model.selected) label(c, "✓", 514f, y, 29f, 38f, color)
            label(c, language(code), 800f, y, 28f, 515f, color)
        }
        val position = (model.cursor + 1).toString() + " / " + codes.size
        label(c, "↑ ↓    " + position + "       ← →    ±5       OK    " + ui["confirm"],
            800f, 781f, 24f, 617f, accent)
    }
}
