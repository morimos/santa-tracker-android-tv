/* Google Santa Tracker Glider, Copyright 2015 Google Inc. All rights reserved.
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
internal class GliderView(
    context: VillageScreen, private val game: GliderGame, catalog: List<GliderBuilding>,
    private val syncAudio: () -> Unit
) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans), 700, false)
    private val script = resources.getFont(R.font.lobster)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pixels = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val src = Rect()
    private val dst = RectF()
    private fun image(name: String) = context.assets.open("glider/$name.webp").use {
        checkNotNull(BitmapFactory.decodeStream(it))
    }
    private val opening = image("loading")
    private val stars = image("stars-tile")
    private val mountains = image("bg-mountains")
    private val trees = image("bg-tile-trees")
    private val cloud = image("cloud")
    private val sprites = image("glider-sprite")
    private val beam = image("hit-beam")
    private val box = image("hit-box")
    private val candy = image("treat-candy")
    private val clock = image("orb-time-front")
    private val rim = image("orb-time-back")
    private val gifts = List(8) { image("present-0" + (it+1)) }
    private val points = List(3) { image("points-" + (it+1) * 100) }
    private val houses = catalog.map { image(it.image) }
    private val sky = Paint().apply {
        shader = LinearGradient(0f,0f,0f,675f,0xff2369ba.toInt(),0xff7d5ebc.toInt(),Shader.TileMode.CLAMP)
    }
    private val red = 0xffec184c.toInt()
    private val dark = 0xff272456.toInt()
    private val yellow = 0xffffdc37.toInt()
    private var running = false
    private var lastTime = 0L
    private var lastText = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun menu() = if (game.phase == GliderPhase.PAUSE)
        listOf(ui["resume"],ui["restart_game"],ui[if (game.muted) "unmute_sound" else "mute_sound"],ui["back_gym"])
        else listOf(ui["playagain"],ui["back_gym"])

    private fun describe() {
        val detail = when (game.phase) {
            GliderPhase.INTRO -> ui["glider_controls"] + " · OK " + ui["start"]
            GliderPhase.FLIGHT ->
                ui["level"] + " " + game.level + " · " + ui["points"] + " " + game.score + " · " + ui["time"] + " " + game.seconds
            GliderPhase.PAUSE -> ui["pause_label"] + " · " + menu()[game.focus]
            GliderPhase.RESULT -> ui["time_up"] + " · " + ui("rail_score",game.score) + " · " + menu()[game.focus]
            GliderPhase.EXIT -> ""
        }
        if (lastText != detail) {
            lastText = detail
            contentDescription = ui["scene_glider"] + " · " + detail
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
            val level = game.level
            if (lastTime != 0L) game.advance(((now-lastTime)/1e9).coerceIn(0.0,.25))
            lastTime = if (game.active) now else 0L
            if (seconds != game.seconds || score != game.score || phase != game.phase || level != game.level) describe()
            syncAudio()
        }
        val scale = min(width/1200f,height/675f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width-scale*1200)/2,(height-scale*675)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1200,675)
        background(canvas)
        if (game.phase == GliderPhase.INTRO) intro(canvas) else {
            for (obj in game.objects) if (obj.kind == GliderKind.CLOUD) moving(canvas,obj)
            impact(canvas)
            for (obj in game.objects) if (obj.kind.prize) moving(canvas,obj)
            for (obj in game.objects) if (!obj.kind.prize && obj.kind != GliderKind.CLOUD) moving(canvas,obj)
            for (gift in game.gifts) picture(canvas,gifts[gift.image],gift.x.px,gift.y.px,25f,25f)
            for (house in game.houses) house(canvas,house)
            player(canvas)
            hud(canvas)
            if (game.phase == GliderPhase.PAUSE || game.phase == GliderPhase.RESULT) menu(canvas)
        }
        canvas.restore()
        if (running && game.active) postInvalidateOnAnimation()
    }

    private val Double.px get() = (this * 10).toFloat()

    private fun picture(c: Canvas, image: Bitmap, x: Float, y: Float, w: Float, h: Float) {
        dst.set(x,y,x+w,y+h)
        c.drawBitmap(image,null,dst,pixels)
    }

    // Sprite coordinates are CSS pixels on the original 400 x 600 sheet.
    private fun sprite(c: Canvas, sx: Int, sy: Int, w: Int, h: Int, x: Float, y: Float) {
        src.set(2*sx,2*sy,2*(sx+w),2*(sy+h))
        dst.set(x,y,x+w,y+h)
        c.drawBitmap(sprites,src,dst,pixels)
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, max: Float,
                      color: Int = Color.WHITE, font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,max)
        c.drawText(text,x,y-(paint.ascent()+paint.descent())/2,paint)
    }

    private fun pill(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = h/2) {
        paint.color = color
        c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,paint)
    }

    private fun button(c: Canvas, text: String, x: Float, y: Float, w: Float, selected: Boolean) {
        if (selected) pill(c,x,y,w+12,72f,yellow)
        pill(c,x,y+3,w,60f,if (selected) 0xffb51248.toInt() else 0xff231847.toInt())
        pill(c,x,y-2,w,60f,if (selected) red else 0xff584695.toInt())
        label(c,text,x,y-3,26f,w-46)
    }

    private fun intro(c: Canvas) {
        picture(c,cloud,47f,80f,180f,108f)
        picture(c,cloud,955f,190f,232f,139f)
        val title = ui["scene_glider"]
        label(c,title,600f,88f,75f,975f,0x55222157,script)
        label(c,title,600f,83f,75f,975f,Color.WHITE,script)
        picture(c,opening,202f,158f,303f,447f)
        pill(c,803f,343f,483f,342f,0x44272157,38f)
        pill(c,803f,335f,483f,342f,Color.WHITE,38f)
        picture(c,candy,625f,250f,76f,46f)
        picture(c,rim,767f,237f,72f,72f)
        picture(c,clock,767f,237f,72f,72f)
        picture(c,points[2],907f,242f,75f,66f)
        label(c,"+ 200",663f,344f,25f,121f,dark)
        label(c,"+ 00:05",803f,344f,25f,131f,dark)
        label(c,"100–300",944f,344f,25f,132f,dark)
        button(c,"OK   " + ui["start"],803f,431f,328f,true)
        pill(c,600f,598f,892f,60f,dark)
        label(c,ui["glider_controls"],600f,598f,25f,839f)
    }

    private fun background(c: Canvas) {
        c.drawRect(0f,0f,1200f,675f,sky)
        // The original strips move half the CSS layer width over 1000, 500 and 50 s.
        val time = game.elapsed.toFloat()
        picture(c,stars,-time*1.2f%1200f,0f,2400f,231f)
        picture(c,mountains,-time*12f%6000f,175f,8865f,500f)
        val x = -time*24f%1050f
        for (i in 0..2) picture(c,trees,x+i*1050,465f,1050f,210f)
    }

    private fun house(c: Canvas, h: GliderHouse) {
        val shape = h.shape
        picture(c,houses[h.index],h.x.px,h.top.px,shape.width.px,shape.height.px)
        for ((i,chimney) in shape.chimneys.withIndex()) {
            val age = game.elapsed - h.hits[i]
            if (h.hits[i] < 0 || age > 2.0) continue
            pixels.alpha = ((1.0 - age*.5)*255).toInt()
            val center = (h.x + chimney.x + chimney.width*.5).px
            picture(c,points[chimney.points/100-1],center-40,(h.top+chimney.y).px-80,80f,70f)
            pixels.alpha = 255
        }
    }

    private val flap = intArrayOf(1,2,3,2,1,0)
    private fun moving(c: Canvas, obj: GliderObject) {
        val t = obj.age.toFloat()
        val x = obj.x.px
        val y = obj.y.px
        if (obj.caughtAt >= 0.0) {
            val since = obj.age - obj.caughtAt
            if (obj.kind.prize) {
                val alpha = ((2.0-since)/1.5).coerceIn(0.0,1.0)
                label(c,if (obj.kind == GliderKind.CLOCK) "+00:05" else "200",
                    x+30,y+30,39f,160f,0xffffff or ((alpha*255).toInt() shl 24))
            } else {
                pixels.alpha = ((1.0-since/.6)*255).toInt()
                sprite(c,310,400,90,100,x,y)
                pixels.alpha = 255
            }
            return
        }
        when (obj.kind) {
            GliderKind.CLOUD -> {
                val scale = obj.scale.toFloat()
                picture(c,cloud,x+90*(1-scale),y+54*(1-scale),180*scale,108*scale)
            }
            GliderKind.BEAM -> picture(c,beam,x,y,112f,630f)
            GliderKind.BOX -> picture(c,box,x,y,112f,755f)
            GliderKind.BALLOON, GliderKind.BIRD ->
                sprite(c,if (obj.kind == GliderKind.BALLOON) 310 else 210,flap[(t*10).toInt()%6]*100,90,100,x,y)
            GliderKind.FRISBEE -> sprite(c,210,if ((t/.15f).toInt()%2 == 0) 550 else 500,90,40,x,y)
            GliderKind.CANDY, GliderKind.CLOCK -> {
                val timer = obj.kind == GliderKind.CLOCK
                c.save()
                c.rotate(t * (if (timer) -180f else -90f),x+30,y+30)
                if (timer) picture(c,rim,x,y,60f,60f)
                else picture(c,candy,x,y+12,60f,36f)
                c.restore()
                if (timer) picture(c,clock,x,y,60f,60f)
            }
        }
    }

    private fun impact(c: Canvas) {
        val t = game.hitAge.toFloat() * 2f
        if (t >= 1f) return
        val scale = when {
            t < .33f -> 1f + 2f*t/.33f
            t < .66f -> 3f - 1.5f*(t-.33f)/.33f
            else -> 1.5f
        }
        c.save()
        c.translate(game.crashX.px+95,game.crashY.px+70)
        c.scale(scale,scale)
        pixels.alpha = (min(1f,(1-t)*1.5f)*255).toInt()
        sprite(c,210,400,90,100,-45f,-50f)
        pixels.alpha = 255
        c.restore()
    }

    private val glide = intArrayOf(1,2,1,0)
    private fun player(c: Canvas) {
        val t = game.hitAge
        val frame = when {
            t < .7 -> 5
            game.dropAge < .1 -> 3
            game.dropAge < .2 -> 4
            else -> glide[(game.elapsed*5).toInt()%4]
        }
        if (t < 3) pixels.alpha = (255 * (.2 + .8 * abs(t*4%2 - 1))).toInt()
        c.save()
        c.translate(game.x.px+100,game.y.px+50)
        c.rotate((game.vy*25).toFloat())
        sprite(c,0,frame*100,200,100,-100f,-50f)
        pixels.alpha = 255
        c.restore()
    }

    private fun hud(c: Canvas) {
        val urgent = game.seconds <= 10
        pill(c,175f,56f,226f,54f,dark)
        label(c,ui["points"],125f,56f,19f,94f)
        label(c,game.score.toString(),235f,56f,27f,89f,yellow)
        pill(c,1025f,56f,226f,54f,dark)
        label(c,ui["level"],971f,56f,19f,97f)
        label(c,if (game.level <= 10) "${game.level} / 10" else game.level.toString(),1074f,56f,25f,93f,yellow)
        if (urgent && game.elapsed%1 < .5) pill(c,600f,56f,181f,69f,yellow)
        pill(c,600f,56f,171f,59f,if (urgent) red else dark)
        val time = (game.seconds/60).toString().padStart(2,'0') + ":" + (game.seconds%60).toString().padStart(2,'0')
        label(c,time,600f,56f,32f,157f)
    }

    private fun menu(c: Canvas) {
        val paused = game.phase == GliderPhase.PAUSE
        c.drawColor(0x7813274c)
        pill(c,600f,343f,532f,if (paused) 508f else 406f,dark,38f)
        label(c,ui[if (paused) "pause_label" else "time_up"],600f,if (paused) 150f else 207f,52f,447f,font=script)
        label(c,ui("rail_score",game.score) + "   ·   " + ui["level"] + " " + game.level,
            600f,if (paused) 215f else 280f,25f,463f,yellow)
        menu().forEachIndexed { index, text ->
            button(c,text,600f,(if (paused) 292f else 373f)+83f*index,411f,index == game.focus)
        }
    }
}
