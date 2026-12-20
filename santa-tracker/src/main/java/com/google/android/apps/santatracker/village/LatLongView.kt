/* Google Santa Tracker Present Delivery, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.min

@SuppressLint("ViewConstructor")
internal class LatLongView(context: VillageScreen, private val game: LatLongGame,
                           private val syncAudio: () -> Unit) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans), 700, false)
    private val script = resources.getFont(R.font.lobster)
    private val stage = LatLongStage(context.assets, game, sans)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val wipe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xffea4437.toInt()
        style = Paint.Style.STROKE
    }
    private val navy = 0xff143452.toInt()
    private val blue = 0xff206b94.toInt()
    private val red = 0xffda194a.toInt()
    private val gold = 0xffffdc50.toInt()
    private val title = ui["scene_latlong"]
    private val controls = ui["latlong_controls"]
    private val start = "OK    " + ui["start"]
    private val actions = arrayOf(ui["resume"], ui["restart_game"], ui["unmute_sound"], ui["back_playroom"])
    private val result = arrayOf(ui["playagain"], ui["back_playroom"])
    private val choices get() = if (game.phase == LatLongPhase.PAUSE) actions else result
    private val levels = Array(LatLongGame.LEVELS) { (it + 1).toString() }
    private var running = false
    private var lastTime = 0L
    private var clock = ""
    private var points = ""
    private var level = ""
    private var heading = ""
    private var summary = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun describe() {
        clock = (game.seconds / 60).toString().padStart(2, '0') + ":" + (game.seconds % 60).toString().padStart(2, '0')
        points = ui("rail_score", game.score)
        level = ui["level"] + " " + game.level + " / " + LatLongGame.LEVELS
        heading = when {
            game.phase == LatLongPhase.PAUSE -> ui["pause_label"]
            game.won -> ui["success"]
            else -> ui["time_up"]
        }
        summary = level + "   ·   " + points + "   ·   " + clock
        actions[2] = ui[if (game.muted) "unmute_sound" else "mute_sound"]
        val detail = when (game.phase) {
            LatLongPhase.INTRO -> start + " · " + controls
            LatLongPhase.PLAY -> summary + " · " + (game.cell / 5 + 1) + " × " + (game.cell % 5 + 1) + " · " + controls
            LatLongPhase.PAUSE, LatLongPhase.RESULT -> heading + " · " + summary + " · " + choices[game.focus]
            LatLongPhase.EXIT -> ""
        }
        contentDescription = title + " · " + detail
    }

    fun refresh(visible: Boolean) {
        running = visible
        if (!visible || !game.active) lastTime = 0L
        describe()
        syncAudio()
        invalidate()
    }

    private fun advance() {
        val now = System.nanoTime()
        val seconds = game.seconds
        val oldLevel = game.level
        if (lastTime != 0L) game.advance(((now - lastTime) / 1e9).coerceIn(0.0, .25))
        lastTime = if (game.active) now else 0L
        if (seconds != game.seconds || oldLevel != game.level || !game.active) {
            describe()
            syncAudio()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (running && game.active) advance()
        val scale = min(width / 1600f, height / 900f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width - scale * 1600) / 2, (height - scale * 900) / 2)
        canvas.scale(scale, scale)
        canvas.clipRect(0, 0, 1600, 900)
        if (game.phase == LatLongPhase.INTRO) {
            stage.intro(canvas)
            label(canvas, title, 800f, 144f, 72f, 808f, font = script)
            button(canvas, start, 678f, true, 400f)
        } else {
            stage.draw(canvas)
            scoreboard(canvas)
        }
        paint.color = navy
        canvas.drawRect(0f, 820f, 1600f, 900f, paint)
        label(canvas, controls, 800f, 855f, 30f, 1420f)
        if (game.phase == LatLongPhase.PAUSE || game.phase == LatLongPhase.RESULT) menu(canvas)
        else if (game.transition > 0) transition(canvas)
        canvas.restore()
        if (running && game.active) postInvalidateOnAnimation()
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, max: Float,
                      color: Int = Color.WHITE, font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text, max)
        c.drawText(text, x, y - (paint.ascent() + paint.descent()) * .5f, paint)
    }

    private fun box(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = h / 2) {
        paint.color = color
        c.drawRoundRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, r, r, paint)
    }

    private fun scoreboard(c: Canvas) {
        paint.color = navy
        c.drawRect(0f, 0f, 1600f, 80f, paint)
        label(c, title, 250f, 46f, 42f, 390f, font = script)
        label(c, level, 615f, 46f, 32f, 265f)
        val hurry = game.seconds <= 10
        if (hurry && game.tick % 60 < 30) box(c, 926f, 43f, 207f, 71f, gold)
        box(c, 926f, 43f, 196f, 60f, if (hurry || game.missTicks > 0) red else blue)
        label(c, clock, 926f, 43f, 38f, 164f)
        if (game.missTicks > 0) label(c, "−6", 1082f, 43f, 32f, 74f, gold)
        label(c, points, 1326f, 46f, 35f, 365f, gold)
    }

    private fun button(c: Canvas, text: String, y: Float, selected: Boolean, w: Float = 565f) {
        if (selected) box(c, 800f, y, w + 16, 90f, gold)
        box(c, 800f, y, w, 74f, if (selected) red else blue)
        label(c, text, 800f, y - 2, 34f, w - 52)
    }

    private fun menu(c: Canvas) {
        val paused = game.phase == LatLongPhase.PAUSE
        c.drawColor(0x73132942)
        box(c, 800f, 435f, 776f, if (paused) 624f else 432f, navy, 50f)
        val top = if (paused) 200f else 295f
        label(c, heading, 800f, top, 67f, 696f, font = script)
        label(c, summary, 800f, top + 81, 33f, 695f, gold)
        choices.forEachIndexed { index, text ->
            button(c, text, top + 170f + index * 100, index == game.focus)
        }
    }

    private fun transition(c: Canvas) {
        val elapsed = LatLongGame.TRANSITION - game.transition
        val cover = min(30, min(elapsed, game.transition)) / 30f
        // Grow the red border inwards and change the board under the closed circle.
        wipe.strokeWidth = 1000f * cover
        c.drawCircle(800f, 450f, 1000f - wipe.strokeWidth / 2, wipe)
        if (elapsed > 15 && game.transition > 15) {
            val index = if (elapsed < 30) game.level else game.level - 1
            val size = min(1f, (elapsed - 15) / 24f)
            label(c, levels[index], 800f, 450f, 158f * size, 950f, font = script)
        }
    }
}
