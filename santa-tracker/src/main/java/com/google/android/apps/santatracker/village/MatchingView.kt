/* Google Santa Tracker Matching, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.min

@SuppressLint("ViewConstructor")
internal class MatchingView(
    context: VillageScreen,
    private val game: MatchingGame,
    private val syncAudio: () -> Unit
) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans), 700, false)
    private val script = resources.getFont(R.font.lobster)
    private val stage = MatchingStage(context.assets)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textLocale = ui.locale
    }
    private val navy = 0xff143452.toInt()
    private val blue = 0xff227099.toInt()
    private val red = 0xffec1552.toInt()
    private val gold = 0xffffdc50.toInt()
    private val title = ui["scene_matching"]
    private val controls = ui["matching_controls"]
    private val start = "OK    " + ui["start"]
    private val actions = listOf(ui["resume"], ui["restart_game"], ui["unmute_sound"], ui["back_playroom"])
    private val result = listOf(ui["playagain"], ui["back_playroom"])
    private val outcome get() = ui[if (game.won) "success" else "time_up"]
    private var running = false
    private var lastTime = 0L
    private var clock = ""
    private var points = ""
    private var level = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun menu() = if (game.phase == MatchingPhase.PAUSE) {
        if (game.muted) actions else listOf(actions[0],actions[1],ui["mute_sound"],actions[3])
    } else result

    private fun describe() {
        clock = (game.seconds / 60).toString().padStart(2,'0') + ":" + (game.seconds % 60).toString().padStart(2,'0')
        points = ui("rail_score",game.score)
        level = ui["level"] + " " + game.level + " / " + MatchingGame.LEVELS
        val detail = when (game.phase) {
            MatchingPhase.INTRO -> controls + " · " + start
            MatchingPhase.RUN -> level + " · " + points + " · " + ui["time"] + " " + game.seconds +
                " · " + (game.cursor + 1) + " / 12"
            MatchingPhase.PAUSE -> ui["pause_label"] + " · " + menu()[game.focus]
            MatchingPhase.RESULT -> outcome + " · " + points + " · " + menu()[game.focus]
            MatchingPhase.EXIT -> ""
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

    override fun onDraw(canvas: Canvas) {
        if (running && game.active) {
            val now = SystemClock.uptimeMillis()
            val seconds = game.seconds
            val oldLevel = game.level
            if (lastTime != 0L) game.advance((now - lastTime).coerceIn(0L, 250L).toInt())
            lastTime = if (game.active) now else 0L
            if (seconds != game.seconds || oldLevel != game.level || !game.active) {
                describe()
                syncAudio()
            }
        }
        val scale = min(width/1920f, height/1080f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width-scale*1920)/2, (height-scale*1080)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1920,1080)
        stage.draw(canvas,game)
        box(canvas,960f,983f,1470f,79f,navy)
        label(canvas,controls,960f,983f,36f,1390f)
        when (game.phase) {
            MatchingPhase.INTRO -> {
                box(canvas,960f,99f,1020f,110f,navy)
                label(canvas,title,753f,98f,70f,523f,font=script)
                button(canvas,start,99f,true,388f,1260f)
            }
            MatchingPhase.RUN -> {
                hud(canvas)
                if (game.transition >= 0) levelChange(canvas)
            }
            MatchingPhase.PAUSE, MatchingPhase.RESULT -> menu(canvas)
            MatchingPhase.EXIT -> Unit
        }
        canvas.restore()
        if (running && game.active) postInvalidateOnAnimation()
    }

    private fun box(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = h*.5f) {
        paint.color = color
        c.drawRoundRect(x-w*.5f,y-h*.5f,x+w*.5f,y+h*.5f,r,r,paint)
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, max: Float,
                      color: Int = Color.WHITE, font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,max)
        c.drawText(text,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }

    private fun button(c: Canvas, text: String, y: Float, selected: Boolean, w: Float = 680f, x: Float = 960f) {
        if (selected) box(c,x,y,w+18,108f,gold)
        box(c,x,y,w,90f,if (selected) 0xffac1041.toInt() else 0xff124066.toInt())
        box(c,x,y-5,w,85f,if (selected) red else blue)
        label(c,text,x,y-6,40f,w-66)
    }

    private fun hud(c: Canvas) {
        val hurry = game.seconds <= 10
        box(c,960f,93f,906f,85f,navy)
        if (hurry && game.elapsed%1000 < 500) box(c,617f,93f,231f,96f,gold)
        box(c,617f,93f,220f,85f,if (hurry) red else blue)
        label(c,clock,617f,93f,49f,180f)
        label(c,level,879f,93f,39f,266f)
        label(c,points,1203f,93f,41f,335f,gold)
    }

    /** The shared Web level-up iris closes in 500 ms over the completed board. */
    private fun levelChange(c: Canvas) {
        val t = game.transition
        val coverage = minOf(t, MatchingGame.TRANSITION - t, MatchingGame.COVER) / MatchingGame.COVER.toFloat()
        val radius = 1110f * (1f - coverage)
        paint.color = 0xffea4437.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1120f
        c.drawCircle(960f,540f,radius+560f,paint)
        paint.style = Paint.Style.FILL
        if (t in MatchingGame.COVER..MatchingGame.REVEAL) {
            label(c,level,960f,540f,128f,1180f,font=script)
        }
    }

    private fun menu(c: Canvas) {
        val paused = game.phase == MatchingPhase.PAUSE
        c.drawColor(0x73132942)
        box(c,960f,506f,820f,if (paused) 764f else 576f,navy,55f)
        label(c,if (paused) ui["pause_label"] else outcome,960f,if (paused) 228f else 319f,81f,714f,font=script)
        label(c,level + "   ·   " + points + "   ·   " + clock,960f,if (paused) 334f else 419f,42f,713f,gold)
        menu().forEachIndexed { index,text ->
            button(c,text,(if (paused) 450f else 550f)+120f*index,index == game.focus)
        }
    }
}
