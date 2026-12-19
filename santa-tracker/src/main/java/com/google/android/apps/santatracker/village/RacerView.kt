/* Google Santa Tracker Racer, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@SuppressLint("ViewConstructor")
internal class RacerView(context: VillageScreen, private val game: RacerGame,
                         private val syncAudio: () -> Unit) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val lines = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val pixels = Paint(Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val target = RectF()
    private val path = Path()
    private fun image(name: String) = context.assets.open("racer/$name.png").use {
        checkNotNull(BitmapFactory.decodeStream(it))
    }
    private val surround = image("surround")
    private val opening = image("loading")
    private val present = image("present")
    private val tree = image("tree")
    private val sled = image("santa-sleigh")
    private val deer = image("reindeer")
    private val dark = 0xff233957.toInt()
    private val blue = 0xff2869a8.toInt()
    private val red = 0xffeb164f.toInt()
    private val yellow = 0xffffce38.toInt()
    private var running = false
    private var lastTime = 0L
    private var lastText = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun menu() = if (game.phase == RacerPhase.PAUSE)
        listOf(ui["resume"],ui["restart_game"],ui[if (game.muted) "unmute_sound" else "mute_sound"],ui["back_wrapping"])
        else listOf(ui["playagain"],ui["back_wrapping"])

    private fun describe() {
        val detail = when (game.phase) {
            RacerPhase.INTRO -> ui["racer_controls"] + " · OK " + ui["start"]
            RacerPhase.RACE -> ui["level"] + " " + max(1,game.level) + " · " + ui["points"] + " " +
                game.score + " · " + ui["time"] + " " + game.seconds + if (game.cruise) " · ↑" else " · ↓"
            RacerPhase.PAUSE -> ui["pause_label"] + " · " + menu()[game.focus]
            RacerPhase.RESULT -> ui[if (game.won) "success" else "time_up"] + " · " + menu()[game.focus]
            RacerPhase.EXIT -> ""
        }
        if (lastText != detail) {
            lastText = detail
            contentDescription = ui["scene_racer"] + " · " + detail
        }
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
            val phase = game.phase
            if (lastTime != 0L) game.advance(((now-lastTime)/1e9).coerceIn(0.0,.25))
            lastTime = if (game.active) now else 0L
            if (seconds != game.seconds || score != game.score || phase != game.phase) describe()
            syncAudio()
        }
        val scale = min(width/1600f,height/900f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width-scale*1600)/2,(height-scale*900)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1600,900)
        canvas.drawColor(0xffd3e4ed.toInt())
        // Original 1200 px machine, 576 px track, 10 px margins and 4 px offset.
        canvas.drawBitmap(surround,200f,-150f,pixels)
        canvas.save()
        canvas.translate(498f,130f)
        canvas.clipRect(0,0,596,640)
        if (game.phase == RacerPhase.INTRO) intro(canvas) else race(canvas)
        shadows(canvas)
        canvas.restore()
        controls(canvas)
        if (game.phase != RacerPhase.INTRO) hud(canvas)
        if (game.phase == RacerPhase.PAUSE || game.phase == RacerPhase.RESULT) menu(canvas)
        canvas.restore()
        if (running && game.active) postInvalidateOnAnimation()
    }

    private fun label(c: Canvas,text: String,x: Float,y: Float,size: Float,max: Float,
                      color: Int = Color.WHITE,font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,max)
        c.drawText(text,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }

    private fun box(c: Canvas,x: Float,y: Float,w: Float,h: Float,color: Int,r: Float = h*.5f) {
        paint.color = color
        c.drawRoundRect(x-w*.5f,y-h*.5f,x+w*.5f,y+h*.5f,r,r,paint)
    }

    private fun button(c: Canvas,text: String,x: Float,y: Float,w: Float,selected: Boolean) {
        if (selected) box(c,x,y,w+14,88f,yellow)
        box(c,x,y,w,74f,if (selected) 0xffb90a3a.toInt() else 0xff15304d.toInt())
        box(c,x,y-4,w,70f,if (selected) red else 0xff335b80.toInt())
        label(c,text,x,y-5,33f,w-46)
    }

    private fun intro(c: Canvas) {
        c.drawColor(blue)
        label(c,ui["scene_racer"],298f,106f,67f,525f,font=script)
        target.set(79f,160f,517f,492f)
        c.drawBitmap(opening,null,target,pixels)
        button(c,"OK   " + ui["start"],298f,552f,337f,true)
    }

    private fun controls(c: Canvas) {
        box(c,800f,829f,1030f,68f,dark)
        label(c,ui["racer_controls"],800f,829f,30f,977f)
    }

    private fun shadows(c: Canvas) {
        paint.color = 0xb3000000.toInt()
        c.drawRect(0f,0f,596f,13f,paint)
        c.drawRect(0f,628f,596f,640f,paint)
        paint.color = 0x33628789
        path.rewind()
        path.moveTo(0f,0f)
        path.lineTo(0f,23f)
        path.lineTo(52f,48f)
        path.lineTo(596f,48f)
        path.lineTo(596f,0f)
        path.close()
        c.drawPath(path,paint)
    }

    private fun race(c: Canvas) {
        c.drawColor(Color.WHITE)
        paint.color = 0xffe1e7e7.toInt()
        c.drawRect(0f,0f,12f,640f,paint)
        c.save()
        c.translate(10f,0f)
        val offset = game.cameraY
        val line = (game.line+offset).toFloat()
        if (line in -330f..645f) {
            paint.color = 0xfff9c6c8.toInt()
            c.drawRect(2f,line-1,574f,line+3,paint)
            paint.color = 0xffe91c24.toInt()
            c.drawRect(2f,line-2,574f,line+2,paint)
            val number = game.level + if (game.crossed) 0 else 1
            if (number <= RacerGame.LEVELS) {
                val center = if (game.lineCenter == 0) 288f else game.lineCenter.toFloat()
                label(c,number.toString(),center,line+180,268f,460f,0xffe5e5e5.toInt(),script)
            }
        }
        lines.strokeWidth = 6f
        lines.color = 0xffd3d3d3.toInt()
        for (row in game.track.rows) {
            val top = (row.y+offset).toFloat()
            c.drawLine(row.lowerLeft+5f,top+64,row.left+5f,top,lines)
            c.drawLine(row.lowerRight-5f,top+64,row.right-5f,top,lines)
        }
        team(c)
        for (row in game.track.rows) for (item in row.decorations) {
            val x = item.x.toFloat()
            val y = (item.y+offset).toFloat()
            if (y !in -100f..740f) continue
            if (item.gift) {
                source.set(item.variant*64,0,item.variant*64+64,64)
                target.set(x-22,y-17,x+42,y+47)
                c.drawBitmap(present,source,target,pixels)
            } else {
                source.set(item.variant*130,0,item.variant*130+130,100)
                target.set(x-50,y-50,x+80,y+50)
                c.drawBitmap(tree,source,target,pixels)
            }
        }
        for (p in game.points) {
            val color = ((255*p.ticks/30) shl 24) or 0x00aae8
            label(c,"+ " + p.amount,p.x.toFloat(),(p.y+offset-50).toFloat(),48f,245f,color)
        }
        if (game.level == 0 && !game.cruise) {
            val y = 206f + 6f*sin(game.tick*.09f)
            box(c,288f,y,114f,114f,red)
            label(c,"↑",288f,y-4,85f,90f)
        }
        c.restore()
    }

    private fun team(c: Canvas) {
        val x = game.deer.x.toFloat()
        val y = 400f
        val sx = game.sled.x.toFloat()
        val sy = (game.sled.y+game.cameraY).toFloat()
        c.save()
        c.translate(x,y)
        c.rotate(Math.toDegrees(game.deer.angle).toFloat())
        c.drawBitmap(deer,-15f,-20f,pixels)
        c.restore()
        c.save()
        c.translate(sx,sy)
        c.rotate(Math.toDegrees(game.sled.angle).toFloat())
        c.drawBitmap(sled,-23f,-35f,pixels)
        c.restore()
        val curve = (7f-(hypot(x-sx,y-sy)-100f)*.1f).coerceIn(0f,7f)
        val endX = x-6f*sin(game.deer.angle.toFloat())
        val endY = y+6f*cos(game.deer.angle.toFloat())
        lines.color = 0xff411405.toInt()
        lines.strokeWidth = 1f
        path.rewind()
        for (side in -1..1 step 2) {
            path.moveTo(sx+6*side,sy-4)
            path.quadTo((sx+endX)*.5f+(6f-curve)*side,(sy-4+endY)*.5f,endX+6*side,endY)
        }
        c.drawPath(path,lines)
    }

    private fun hud(c: Canvas) {
        val hurry = game.seconds <= 10 && !game.won
        box(c,800f,68f,526f,70f,dark)
        if (hurry && game.tick%60 < 30) box(c,800f,68f,183f,79f,yellow)
        box(c,800f,68f,168f,70f,if (hurry) red else blue)
        val time = (game.seconds/60).toString().padStart(2,'0') + ":" + (game.seconds%60).toString().padStart(2,'0')
        label(c,time,800f,68f,40f,145f)
        label(c,ui["level"],622f,68f,26f,126f)
        label(c,"${max(game.level,1)} / 10",978f,68f,31f,135f,yellow)
        box(c,153f,396f,193f,143f,dark,28f)
        label(c,ui["points"],153f,369f,26f,157f)
        label(c,game.score.toString(),153f,420f,43f,155f,yellow)
        box(c,1447f,396f,193f,143f,dark,28f)
        val engaged = game.cruise
        box(c,1447f,376f,71f,71f,if (engaged) 0xff009f58.toInt() else red)
        label(c,if (engaged) "↑" else "↓",1447f,371f,52f,64f)
        box(c,1447f,438f,143f,13f,0xff526783.toInt())
        val throttle = (143*game.speed/RacerGame.MAX_SPEED).toFloat()
        if (throttle > 0) box(c,1375.5f+throttle*.5f,438f,throttle,13f,yellow)
        box(c,153f,533f,193f,58f,dark)
        val progress = (game.progress*100).toInt()
        label(c,"$progress %",153f,533f,29f,158f)
    }

    private fun menu(c: Canvas) {
        val paused = game.phase == RacerPhase.PAUSE
        val title = if (paused) "pause_label" else if (game.won) "success" else "time_up"
        c.drawColor(0x73132942)
        box(c,800f,450f,628f,if (paused) 617f else 474f,dark,43f)
        label(c,ui[title],800f,if (paused) 214f else 287f,66f,545f,font=script)
        label(c,ui("rail_score",game.score) + "   ·   " + ui["level"] + " " + max(1,game.level) + " / 10",
            800f,if (paused) 296f else 370f,31f,542f,yellow)
        menu().forEachIndexed { index,text ->
            button(c,text,800f,(if (paused) 387f else 483f)+101f*index,497f,index == game.focus)
        }
    }
}
