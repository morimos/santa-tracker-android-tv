/* SPDX-License-Identifier: Apache-2.0
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * The remote legend and full-size preview are local TV controls. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import android.view.accessibility.AccessibilityEvent
import com.google.android.apps.santatracker.R

@SuppressLint("ViewConstructor")
internal class PostcardStudioView(
    context: VillageScreen, private val studio: PostcardStudio
) : View(context) {
    private val ui = context.ui
    private val art = PostcardStudioArt(context.assets, studio)
    private val script = resources.getFont(R.font.lobster)
    private val bold = Typeface.create(resources.getFont(R.font.sans), 700, false)
    private val navy = 0xff20355b.toInt()
    private val yellow = 0xffffd132.toInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
    }
    private val title = ui["scene_postcard"]
    private val saveLabel = ui["save"]
    private val editLabel = ui["edit"]
    private val previewHint = "OK   " + ui["preview"]
    private val backHint = ui[context.studioReturn("back_playroom")]
    private var backgroundHint = ""
    private var characterHint = ""
    private var soundHint = ""

    init {
        isFocusableInTouchMode = true
        isSoundEffectsEnabled = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        refresh()
    }

    fun snapshot() = art.snapshot()
    fun move(key: StudioKey, now: Long) = art.move(key, studio, now)

    fun settle() {
        art.settle()
        invalidate()
    }

    private val soundLabel get() = ui[if (studio.muted) "unmute_sound" else "mute_sound"]

    fun refresh() {
        if (studio.preview) art.settle()
        backgroundHint = "← →   " + ui["background"] + "   " + (studio.background + 1) + "/" + PostcardStudio.COUNT
        characterHint = "↑ ↓   " + ui["postcard_character"] + "   " + (studio.character + 1) + "/" + PostcardStudio.COUNT
        soundHint = ui["menu"] + "  ·  " + ui[if (studio.muted) "sound_off" else "sound_on"]
        contentDescription = when (studio.mode) {
            StudioMode.COMPOSE -> listOf(title, backgroundHint, characterHint, previewHint, soundHint, backHint)
                .joinToString(" · ")
            StudioMode.PREVIEW_SOUND -> ui["preview"] + " · OK " + soundLabel + " · → " + editLabel
            StudioMode.PREVIEW_EDIT -> ui["preview"] + " · ← " + soundLabel + " · OK " + editLabel + " · → " + saveLabel
            StudioMode.PREVIEW_SAVE -> ui["preview"] + " · ← " + editLabel + " · OK " + saveLabel
            StudioMode.SAVING -> ui["save_progress"]
        }
        if (isAttachedToWindow) sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val scale = minOf(width.toFloat() / VW, height.toFloat() / VH)
        canvas.save()
        canvas.translate((width - VW * scale) / 2f, (height - VH * scale) / 2f)
        canvas.scale(scale, scale)
        canvas.clipRect(0, 0, VW, VH)
        canvas.save()
        canvas.translate(800f, 420f)
        val moving = art.draw(canvas, SystemClock.uptimeMillis())
        canvas.restore()
        if (studio.preview) preview(canvas) else controls(canvas)
        canvas.restore()
        if (moving) postInvalidateOnAnimation()
    }

    private fun label(c: Canvas, value: String, x: Float, y: Float, width: Float, size: Float,
                      color: Int = Color.WHITE, face: Typeface = bold) {
        paint.color = color
        paint.textSize = size
        paint.typeface = face
        paint.fitLabel(value, width)
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun panel(c: Canvas, x: Float, y: Float, width: Float, color: Int) {
        paint.color = 0x300f2c51
        c.drawRoundRect(x, y - 25f, x + width, y + 37f, 31f, 31f, paint)
        paint.color = color
        c.drawRoundRect(x, y - 31f, x + width, y + 31f, 31f, 31f, paint)
    }

    private fun controls(c: Canvas) {
        panel(c, 80f, 72f, 540f, Color.WHITE)
        label(c, title, 350f, 70f, 500f, 41f, navy, script)
        panel(c, 1010f, 72f, 285f, navy)
        label(c, soundHint, 1152f, 72f, 248f, 24f)
        panel(c, 80f, 827f, 1440f, navy)
        label(c, backgroundHint, 300f, 827f, 390f, 29f)
        label(c, characterHint, 687f, 827f, 330f, 29f)
        label(c, previewHint, 1026f, 827f, 290f, 29f, yellow)
        label(c, backHint, 1342f, 827f, 306f, 27f)
        paint.color = 0x66ffffff
        for (x in dividers) c.drawRect(x, 810f, x + 2f, 844f, paint)
    }

    private fun preview(c: Canvas) {
        c.drawColor(0xe415294c.toInt())
        art.preview(c)
        if (studio.mode == StudioMode.SAVING) {
            label(c, ui["save_progress"], 800f, 826f, 1120f, 32f)
            return
        }
        choice(c, 150f, soundLabel, studio.mode == StudioMode.PREVIEW_SOUND)
        choice(c, 600f, editLabel, studio.mode == StudioMode.PREVIEW_EDIT)
        choice(c, 1050f, saveLabel, studio.mode == StudioMode.PREVIEW_SAVE)
    }

    private fun choice(c: Canvas, x: Float, text: String, focused: Boolean) {
        panel(c, x, 826f, 400f, if (focused) yellow else Color.WHITE)
        label(c, if (focused) "OK   $text" else text, x + 200f, 826f, 355f, 29f, navy)
    }

    private val dividers = floatArrayOf(508f, 865f, 1184f)
}
