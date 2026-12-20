/* Google Santa Tracker Boatload, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.min

@SuppressLint("ViewConstructor")
internal class BoatloadView(
    context: VillageScreen,
    private val game: BoatloadGame,
    private val syncAudio: () -> Unit
) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans), 700, false)
    private val script = resources.getFont(R.font.lobster)
    private val stage = BoatloadStage(context.assets, game, sans)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textLocale = ui.locale
    }
    private val navy = 0xff143452.toInt()
    private val blue = 0xff227099.toInt()
    private val red = 0xffec1552.toInt()
    private val gold = 0xffffdc50.toInt()
    private val controls = ui["boatload_controls"]
    private val title = ui["scene_boatload"]
    private val start = "OK    " + ui["start"]
    private val pauseActions = arrayOf(ui["resume"], ui["restart_game"], ui["unmute_sound"], ui["back_playroom"])
    private val resultActions = arrayOf(ui["playagain"], ui["back_playroom"])
    private val paused get() = game.phase == BoatloadPhase.PAUSE
    private val actions get() = if (paused) pauseActions else resultActions
    private val heading get() = ui[if (paused) "pause_label" else if (game.won) "success" else "time_up"]
    private var running = false
    private var lastTime = 0L
    private var clock = ""
    private var points = ""
    private var level = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun describe() {
        clock = (game.seconds / 60).toString().padStart(2, '0') + ":" + (game.seconds % 60).toString().padStart(2, '0')
        points = ui("rail_score", game.score)
        level = ui["level"] + " " + game.level + " / " + BoatloadGame.LEVELS
        pauseActions[2] = ui[if (game.muted) "unmute_sound" else "mute_sound"]
        val detail = when (game.phase) {
            BoatloadPhase.INTRO -> "$controls · $start"
            BoatloadPhase.RUN -> "$level · $points · " + ui["time"] + " " + game.seconds
            BoatloadPhase.PAUSE, BoatloadPhase.RESULT -> "$heading · $level · $points · " + actions[game.focus]
            BoatloadPhase.EXIT -> ""
        }
        contentDescription = "$title · $detail"
    }

    fun refresh(visible: Boolean) {
        running = visible
        if (!visible || !game.active) lastTime = 0L
        describe()
        syncAudio()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (running && game.active) {
            val now = System.nanoTime()
            val oldSeconds = game.seconds
            val oldScore = game.score
            val oldLevel = game.level
            if (lastTime != 0L) game.advance(((now - lastTime) / 1e9).coerceIn(0.0, .25))
            lastTime = if (game.active) now else 0L
            if (oldSeconds != game.seconds || oldScore != game.score || oldLevel != game.level || !game.active) {
                describe()
            }
            syncAudio()
        }
        val scale = min(width / 1600f, height / 900f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width - scale * 1600) / 2, (height - scale * 900) / 2)
        canvas.scale(scale, scale)
        canvas.clipRect(0, 0, 1600, 900)
        stage.draw(canvas)
        when (game.phase) {
            BoatloadPhase.INTRO -> {
                panel(canvas, 205f, 910f, 226f)
                label(canvas, title, 800f, 155f, 70f, 835f, font = script)
                button(canvas, start, 254f, true, 354f)
            }
            BoatloadPhase.RUN -> hud(canvas)
            BoatloadPhase.PAUSE, BoatloadPhase.RESULT -> menu(canvas)
            BoatloadPhase.EXIT -> Unit
        }
        if (game.active || game.phase == BoatloadPhase.INTRO) {
            box(canvas, 800f, 817f, 1240f, 68f, navy)
            label(canvas, controls, 800f, 817f, 30f, 1170f)
        }
        canvas.restore()
        if (running && game.active) postInvalidateOnAnimation()
    }

    private fun box(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = h / 2) {
        paint.color = color
        c.drawRoundRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, r, r, paint)
    }

    private fun panel(c: Canvas, y: Float, width: Float, height: Float) {
        box(c, 800f, y + 9f, width, height, 0x40122644, 46f)
        box(c, 800f, y, width, height, navy, 46f)
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, max: Float,
                      color: Int = Color.WHITE, font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text, max)
        c.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun button(c: Canvas, text: String, y: Float, selected: Boolean, width: Float = 566f) {
        if (selected) box(c, 800f, y, width + 16, 86f, gold)
        box(c, 800f, y, width, 72f, if (selected) 0xffac1041.toInt() else 0xff124066.toInt())
        box(c, 800f, y - 4, width, 68f, if (selected) red else blue)
        label(c, text, 800f, y - 4, 33f, width - 58)
    }

    private fun hud(c: Canvas) {
        val hurry = game.seconds <= 10
        box(c, 800f, 76f, 760f, 72f, navy)
        if (hurry && game.tick % 60 < 30) box(c, 513f, 76f, 194f, 80f, gold)
        box(c, 513f, 76f, 186f, 72f, if (hurry) red else blue)
        label(c, clock, 513f, 76f, 41f, 151f)
        label(c, level, 731f, 76f, 33f, 222f)
        label(c, points, 1006f, 76f, 34f, 280f, gold)
    }

    private fun menu(c: Canvas) {
        c.drawColor(0x73132942)
        panel(c, 450f, 734f, if (paused) 640f else 448f)
        label(c, heading, 800f, if (paused) 202f else 298f, 66f, 648f, font = script)
        label(c, "$level   ·   $points   ·   $clock", 800f, if (paused) 288f else 384f, 35f, 636f, gold)
        for (i in actions.indices) {
            button(c, actions[i], (if (paused) 382f else 478f) + 99f * i, i == game.focus)
        }
    }
}
