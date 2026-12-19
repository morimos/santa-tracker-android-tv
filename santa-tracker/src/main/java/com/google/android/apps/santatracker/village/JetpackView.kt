/* Google Santa Tracker Wichtel-Jetpack, Copyright 2015 Google Inc. All rights reserved.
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
internal class JetpackView(context: VillageScreen, private val game: JetpackGame,
                           private val syncAudio: () -> Unit) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pixels = Paint(Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val target = RectF()
    private fun image(name: String) = context.assets.open("jetpack/$name.png").use {
        checkNotNull(BitmapFactory.decodeStream(it))
    }
    private val opening = image("loading")
    private val sprites = image("items")
    private val clock = image("clock")
    private val birds = image("birds")
    private val danger = image("danger")
    private val clouds = image("clouds")
    private val levelClouds = image("levelclouds")
    private val player = image("player")
    private val impact = image("player-hit")
    private val overlay = image("player-overlay")
    private val fire = image("fire")
    private val goal = image("goal")
    private val sky = intArrayOf(0x90d4f5,0xad95f5,0xf59393,0xebca46,0xed5b37,
        0xc93c3c,0x9719d1,0x4d2dc2,0x51057a,0x04266e).map { it or Color.BLACK }
    private val gradients = sky.map {
        Paint().apply {
            shader = LinearGradient(0f,675f,0f,1350f,it,it and 0xffffff,Shader.TileMode.CLAMP)
        }
    }
    private val red = 0xffec184c.toInt()
    private val dark = 0xff15335a.toInt()
    private val yellow = 0xffffdc37.toInt()
    private var running = false
    private var lastTime = 0L
    private var lastText = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun menu() = if (game.phase == JetpackPhase.PAUSE)
        listOf(ui["resume"],ui["restart_game"],ui[if (game.muted) "unmute_sound" else "mute_sound"],ui["back_greenhouse"])
        else listOf(ui["playagain"],ui["back_greenhouse"])

    private fun describe() {
        val detail = when (game.phase) {
            JetpackPhase.INTRO -> ui["jetpack_controls"] + " · OK " + ui["start"]
            JetpackPhase.FLIGHT, JetpackPhase.FINISH ->
                ui["level"] + " " + game.level + " · " + ui["points"] + " " + game.score + " · " + ui["time"] + " " + game.seconds
            JetpackPhase.PAUSE -> ui["pause_label"] + " · " + menu()[game.focus]
            JetpackPhase.RESULT -> ui[if (game.won) "success" else "time_up"] + " · " + menu()[game.focus]
            JetpackPhase.EXIT -> ""
        }
        if (lastText != detail) {
            lastText = detail
            contentDescription = ui["scene_jetpack"] + " · " + detail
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
        val scale = min(width/1200f,height/675f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width-scale*1200)/2,(height-scale*675)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1200,675)
        if (game.phase == JetpackPhase.INTRO) intro(canvas) else {
            sky(canvas)
            for (item in game.items) if (item.kind == JetpackKind.CLOUD) cloud(canvas,item)
            if (game.won) {
                val y = -412f + 607.5f * min(1f,game.goal.toFloat()/3)
                picture(canvas,goal,824.46f,y,375.54f,412f)
            }
            for (item in game.items) if (item.kind != JetpackKind.CLOUD) item(canvas,item)
            elf(canvas)
            hud(canvas)
            if (game.phase == JetpackPhase.PAUSE || game.phase == JetpackPhase.RESULT) menu(canvas)
        }
        canvas.restore()
        if (running && game.active) postInvalidateOnAnimation()
    }

    private fun picture(c: Canvas,image: Bitmap,x: Float,y: Float,w: Float,h: Float) {
        target.set(x,y,x+w,y+h)
        c.drawBitmap(image,null,target,pixels)
    }

    private fun crop(c: Canvas,image: Bitmap,sx: Int,sy: Int,w: Int,h: Int,x: Float,y: Float) {
        source.set(sx,sy,sx+w,sy+h)
        target.set(x,y,x+w,y+h)
        c.drawBitmap(image,source,target,pixels)
    }

    private fun label(c: Canvas,text: String,x: Float,y: Float,size: Float,max: Float,
                      color: Int = Color.WHITE,font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,max)
        c.drawText(text,x,y-(paint.ascent()+paint.descent())/2,paint)
    }

    private fun box(c: Canvas,x: Float,y: Float,w: Float,h: Float,color: Int,r: Float = h/2) {
        paint.color = color
        c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,paint)
    }

    private fun button(c: Canvas,text: String,x: Float,y: Float,w: Float,selected: Boolean) {
        if (selected) box(c,x,y,w+12,72f,yellow)
        box(c,x,y+3,w,60f,if (selected) 0xffbb1542.toInt() else 0xff143254.toInt())
        box(c,x,y-2,w,60f,if (selected) red else 0xff265387.toInt())
        label(c,text,x,y-3,26f,w-46)
    }

    private fun intro(c: Canvas) {
        c.drawColor(sky.first())
        picture(c,levelClouds,-154f,483f,1530f,192f)
        crop(c,clouds,0,0,140,68,31f,82f)
        crop(c,clouds,300,0,135,81,976f,158f)
        val title = ui["scene_jetpack"]
        label(c,title,600f,97f,76f,894f,0xff4386c8.toInt(),script)
        label(c,title,600f,92f,76f,894f,Color.WHITE,script)
        picture(c,opening,106f,177f,434f,378f)
        box(c,843f,357f,494f,346f,0x270d4577,38f)
        box(c,843f,349f,494f,346f,Color.WHITE,38f)
        crop(c,sprites,0,200,49,110,676f,195f)
        crop(c,clock,0,0,70,116,808f,191f)
        crop(c,danger,0,0,90,118,942f,190f)
        label(c,"+ 50 / 75",700f,337f,24f,126f,dark)
        label(c,"+ 5 / 10 s",843f,337f,24f,128f,dark)
        label(c,"− 0–20 %",987f,337f,24f,128f,red)
        label(c,"10 × 21 s    ·    01:00",843f,391f,25f,433f,0xff356b9f.toInt())
        button(c,"OK   " + ui["start"],843f,462f,328f,true)
        box(c,600f,598f,808f,57f,dark)
        label(c,ui["jetpack_controls"],600f,598f,24f,758f)
    }

    private fun sky(c: Canvas) {
        val level = game.level-1
        val since = (game.elapsed-level*JetpackGame.LEVEL_SECONDS).toFloat()
        if (level == 0 || since >= 5f) {
            c.drawColor(sky[level])
            return
        }
        c.drawColor(sky[level-1])
        c.save()
        c.translate(0f,-1350f+270f*since)
        c.drawRect(0f,0f,1200f,1350f,gradients[level])
        pixels.alpha = 77
        picture(c,levelClouds,-900f,804f,3000f,377f)
        pixels.alpha = 255
        label(c,game.level.toString(),600f,1005f,385f,950f,0x4dffffff,script)
        c.restore()
    }

    private val cloudWidth = intArrayOf(140,130,135)
    private fun cloud(c: Canvas,item: JetpackItem) {
        val i = item.variant
        val size = 1f-.25f*i
        val h = if (i == 0) 68 else 81
        c.save()
        c.translate(item.x.toFloat(),item.y.toFloat()+h)
        c.scale(size,size)
        crop(c,clouds,150*i,0,cloudWidth[i],h,-cloudWidth[i]*.5f,-h*.5f)
        c.restore()
    }

    private val widths = intArrayOf(49,49,46,49)
    private val heights = intArrayOf(110,122,148,103)
    private val tops = intArrayOf(94,95,128,89)
    private fun item(c: Canvas,item: JetpackItem) {
        val i = item.variant
        c.save()
        c.translate(item.x.toFloat(),item.y.toFloat())
        if (item.hit) {
            val alpha = ((2.0-item.age+item.caughtAt)/1.5).coerceIn(0.0,1.0)
            val color = if (item.kind == JetpackKind.DANGER) 0xe80000 else 0xffffff
            label(c,item.message,0f,0f,37f,161f,color or ((255*alpha).toInt() shl 24))
        } else when (item.kind) {
            JetpackKind.PRESENT -> {
                c.rotate((-3*cos(item.age*PI)).toFloat(),0f,-tops[i]+heights[i]*.7f)
                crop(c,sprites,100*i,200,widths[i],heights[i],-widths[i]*.5f,-tops[i].toFloat())
            }
            JetpackKind.BALL -> {
                val round = i == 0 || i == 3
                val w = if (round) 43 else 37
                val h = if (round) 41 else 51
                crop(c,sprites,100*i,100,w,h,-w*.5f,-h*.5f)
            }
            JetpackKind.CANDY -> {
                c.rotate((-360*item.age).toFloat())
                crop(c,sprites,100*i,0,35,if (i == 3) 18 else 35,-18f,if (i == 3) -9f else -18f)
            }
            JetpackKind.CLOCK -> crop(c,clock,0,0,70,116,-36f,-90f)
            JetpackKind.DANGER -> when (i) {
                0 -> crop(c,danger,0,0,90,118,-56f,-90f)
                1 -> crop(c,danger,130,0,45,63,-23f,-32f)
                else -> {
                    if (i == 3) c.scale(-1f,1f)
                    crop(c,birds,0,((item.age/.15).toInt()%4)*100,86,100,-43f,-50f)
                }
            }
            JetpackKind.CLOUD -> Unit
        }
        c.restore()
    }

    private val sparkleX = intArrayOf(0,20,5,15,5,0,20)
    private val sparkleY = intArrayOf(10,10,20,15,0,10,15)
    private val delays = doubleArrayOf(.1,0.0,.2,.3,.4,.2,.4)
    private fun elf(c: Canvas) {
        val t = game.elapsed
        val hit = game.hit > 0
        c.save()
        c.translate(game.x.toFloat(),game.y.toFloat())
        c.rotate((game.vx*15).toFloat())
        if (hit) {
            picture(c,impact,-94f,-111f,180f,215f)
            pixels.alpha = (178 + 51*cos(t*PI/.3)).toInt()
            picture(c,overlay,-94f,-111f,180f,215f)
            pixels.alpha = 255
        } else {
            crop(c,player,if (game.thrust == 1.0) 100 else 0,0,86,216,-43f,-104f)
        }
        c.save()
        c.translate(0f,27f)
        val boost = 1.25.pow(game.thrust).toFloat()
        val exhaust = boost*(1f-.05f*cos(t*PI/.4).toFloat())
        c.scale(exhaust,exhaust)
        crop(c,fire,0,0,33,98,-16.5f,0f)
        c.translate(0f,5f)
        val core = .675f-.075f*cos(t*PI/.7).toFloat()
        c.scale(core,core)
        crop(c,fire,39,20,19,60,-9.5f,0f)
        c.restore()
        for (i in delays.indices) {
            if (delays[i] > t) continue
            val progress = ((t-delays[i])*2%1).toFloat()
            val small = i%3 == 0
            c.save()
            c.translate(sparkleX[i]-9f,sparkleY[i]+42f+progress*(if (small) 36 else 48))
            c.rotate(progress*720)
            if (small) c.scale(.7f,.7f)
            pixels.alpha = ((1-progress)*255).toInt()
            crop(c,fire,if (i%2 == 0) 60 else 40,0,12,12,-6f,-6f)
            c.restore()
        }
        pixels.alpha = 255
        c.restore()
    }

    private fun hud(c: Canvas) {
        val urgent = game.seconds <= 10 && !game.won
        box(c,175f,56f,226f,54f,dark)
        label(c,ui["points"],125f,56f,19f,94f)
        label(c,game.score.toString(),235f,56f,27f,89f,yellow)
        box(c,1025f,56f,226f,54f,dark)
        label(c,ui["level"],971f,56f,19f,97f)
        label(c,"${game.level} / 10",1074f,56f,25f,93f,yellow)
        if (urgent && game.elapsed%1 < .5) box(c,600f,56f,181f,69f,yellow)
        box(c,600f,56f,171f,59f,if (urgent) red else dark)
        val time = (game.seconds/60).toString().padStart(2,'0') + ":" + (game.seconds%60).toString().padStart(2,'0')
        label(c,time,600f,56f,32f,157f)
    }

    private fun menu(c: Canvas) {
        val paused = game.phase == JetpackPhase.PAUSE
        val title = if (paused) "pause_label" else if (game.won) "success" else "time_up"
        c.drawColor(0x7813274c)
        box(c,600f,343f,532f,if (paused) 508f else 406f,dark,38f)
        label(c,ui[title],600f,if (paused) 150f else 207f,52f,447f,font=script)
        label(c,ui("rail_score",game.score) + "   ·   " + ui["level"] + " " + game.level + " / 10",
            600f,if (paused) 215f else 280f,25f,463f,yellow)
        menu().forEachIndexed { index, text ->
            button(c,text,600f,(if (paused) 292f else 373f)+83f*index,411f,index == game.focus)
        }
    }
}
