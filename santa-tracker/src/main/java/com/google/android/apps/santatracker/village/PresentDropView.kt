/* Google Santa Tracker Present Drop, Copyright 2015 Google Inc. All rights reserved.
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
internal class PresentDropView(context: VillageScreen, private val game: PresentDropGame,
                          private val syncAudio: () -> Unit) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans), 700, false)
    private val script = resources.getFont(R.font.lobster)
    private val stage = PresentDropStage(context.assets, game, sans)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val navy = 0xff143452.toInt()
    private val blue = 0xff227099.toInt()
    private val red = 0xffec1552.toInt()
    private val gold = 0xffffdc50.toInt()
    private var running = false
    private var lastTime = 0L
    private var clock = ""
    private var points = ""
    private var level = ""
    private val outcome get() = ui[if (game.won) "success" else "time_up"]
    private val actions = listOf(ui["resume"], ui["restart_game"], ui["unmute_sound"], ui["back_footer"])
    private val result = listOf(ui["playagain"], ui["back_footer"])

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun menu() = if (game.phase == PresentDropPhase.PAUSE) {
        if (game.muted) actions else listOf(actions[0],actions[1],ui["mute_sound"],actions[3])
    } else result

    private fun describe() {
        clock = (game.seconds/60).toString().padStart(2,'0') + ":" + (game.seconds%60).toString().padStart(2,'0')
        points = ui("rail_score",game.score)
        level = ui["level"] + " " + game.level + " / " + PresentDropGame.LEVELS
        val detail = when (game.phase) {
            PresentDropPhase.INTRO -> ui["presentdrop_controls"] + " · OK " + ui["start"]
            PresentDropPhase.RUN -> level + " · " + points + " · " + ui["time"] + " " + game.seconds
            PresentDropPhase.PAUSE -> ui["pause_label"] + " · " + menu()[game.focus]
            PresentDropPhase.RESULT -> outcome + " · " + points + " · " + menu()[game.focus]
            PresentDropPhase.EXIT -> ""
        }
        contentDescription = ui["scene_presentdrop"] + " · " + detail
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
            val seconds = game.seconds
            val score = game.score
            val oldLevel = game.level
            val moving = game.moving
            val phase = game.phase
            if (lastTime != 0L) game.advance(((now-lastTime)/1e9).coerceIn(0.0,.25))
            lastTime = if (game.active) now else 0L
            if (seconds != game.seconds || score != game.score || phase != game.phase || oldLevel != game.level) {
                describe()
            }
            if (moving || seconds != game.seconds || phase != game.phase) syncAudio()
        }
        val scale = min(width/1920f, height/1080f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width-scale*1920)/2, (height-scale*1080)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1920,1080)
        stage.draw(canvas)
        box(canvas,960f,966f,1500f,82f,navy)
        label(canvas,ui["presentdrop_controls"],960f,966f,36f,1425f)
        when (game.phase) {
            PresentDropPhase.INTRO -> {
                box(canvas,960f,393f,1000f,322f,0x40122644,60f)
                box(canvas,960f,383f,1000f,322f,navy,60f)
                label(canvas,ui["scene_presentdrop"],960f,320f,90f,908f,font=script)
                button(canvas,"OK    " + ui["start"],451f,true,420f)
            }
            PresentDropPhase.RUN -> hud(canvas)
            PresentDropPhase.PAUSE, PresentDropPhase.RESULT -> menu(canvas)
            PresentDropPhase.EXIT -> Unit
        }
        canvas.restore()
        if (running && game.active) postInvalidateOnAnimation()
    }

    private fun box(c: Canvas,x: Float,y: Float,w: Float,h: Float,color: Int,r: Float = h*.5f) {
        paint.color = color
        c.drawRoundRect(x-w*.5f,y-h*.5f,x+w*.5f,y+h*.5f,r,r,paint)
    }

    private fun label(c: Canvas,text: String,x: Float,y: Float,size: Float,max: Float,
                      color: Int = Color.WHITE,font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,max)
        c.drawText(text,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }

    private fun button(c: Canvas,text: String,y: Float,selected: Boolean,width: Float = 636f) {
        if (selected) box(c,960f,y,width+18,108f,gold)
        box(c,960f,y,width,90f,if (selected) 0xffac1041.toInt() else 0xff124066.toInt())
        box(c,960f,y-5,width,85f,if (selected) red else blue)
        label(c,text,960f,y-6,40f,width-66)
    }

    private fun hud(c: Canvas) {
        val hurry = game.seconds <= 10
        box(c,960f,93f,906f,85f,navy)
        if (hurry && game.tick%60 < 30) box(c,617f,93f,231f,96f,gold)
        box(c,617f,93f,220f,85f,if (hurry) red else blue)
        label(c,clock,617f,93f,49f,180f)
        label(c,level,879f,93f,39f,266f)
        label(c,points,1203f,93f,41f,335f,gold)
    }

    private fun menu(c: Canvas) {
        val paused = game.phase == PresentDropPhase.PAUSE
        c.drawColor(0x73132942)
        box(c,960f,506f,820f,if (paused) 764f else 576f,navy,55f)
        label(c,if (paused) ui["pause_label"] else outcome,960f,if (paused) 228f else 319f,81f,714f,font=script)
        label(c,level + "   ·   " + points + "   ·   " + clock,960f,if (paused) 334f else 419f,42f,713f,gold)
        menu().forEachIndexed { index,text ->
            button(c,text,(if (paused) 450f else 550f)+120f*index,index == game.focus)
        }
    }
}
