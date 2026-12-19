/* Google Santa Tracker Gumball, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2019, 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import kotlin.math.*

/** Layout follows the scene's SCSS, including its 30 px offset above the centre. */
internal class GumballArt(context: Context) {
    private val assets = context.assets
    private fun load(path: String) = assets.open(path).use { requireNotNull(BitmapFactory.decodeStream(it)) }
    private fun sprite(name: String) = load("gumball/"+name+".png")
    private val factory = load("gumball/factory.webp")
    private val board = sprite("board")
    private val wheelBig = sprite("wheelbig")
    private val wheelSmall = sprite("wheelsmall")
    private val pipe = sprite("toppipe")
    private val hand = sprite("toppipe-hand")
    private val hook = sprite("cane")
    private val shadow = sprite("cane-shadow")
    private val sphere = sprite("sphere")
    private val panel = sprite("panel")
    private val paused = load("railroad/pause.png")
    private val end = load("railroad/gameover.png")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target = RectF()
    private val colours = intArrayOf(0xff33a758.toInt(),0xff9e3694.toInt(),0xff00adef.toInt(),
        0xffee2228.toInt(),0xfff47638.toInt(),0xffffe600.toInt())
    private val stripes = Paint().apply {
        val w = Color.WHITE
        val r = 0xffec1c24.toInt()
        shader = LinearGradient(0f,0f,46f,0f,intArrayOf(w,w,r,r,w,w,r,r,w,w,r,r),
            floatArrayOf(0f,7/46f,7/46f,18/46f,18/46f,23/46f,23/46f,30/46f,30/46f,41/46f,41/46f,1f),
            Shader.TileMode.REPEAT)
    }

    private fun image(c: Canvas,b: Bitmap,x: Float,y: Float,width: Float,height: Float) {
        target.set(x,y,x+width,y+height)
        paint.alpha = 255
        c.drawBitmap(b,null,target,paint)
    }

    private fun wheel(c: Canvas,b: Bitmap,x: Float,y: Float,degrees: Float) {
        c.save()
        val w = if (b === wheelBig) 242f else 158f
        val h = if (b === wheelBig) 239f else 158f
        c.rotate(degrees,x+w/2,y+h/2)
        image(c,b,x,y,w,h)
        c.restore()
    }

    private fun cane(c: Canvas,stick: Cane,shade: Boolean) {
        c.save()
        c.translate(stick.x,stick.y)
        if (shade) c.translate(2f,8f)
        if (stick.mirrored) c.scale(-1f,1f)
        c.rotate(stick.angle)
        c.translate(-stick.width/2,0f)
        paint.color = if (shade) 0x1a000000 else Color.WHITE
        c.drawRoundRect(41f,-8f,stick.width,8f,8f,8f,paint)
        if (!shade) c.drawRect(41f,-8f,stick.width-8,8f,stripes)
        image(c,if (shade) shadow else hook,0f,-63f,50f,71f)
        c.restore()
    }

    private fun dispenser(c: Canvas,g: GumballGame) {
        val t = g.hand
        val phase = if (t <= .3f) t/.3f else 1f-((t-.3f)/.7f).pow(2)
        c.save()
        c.translate(718f+g.pipe,166f)
        image(c,pipe,0f,-197f,127f,197f)
        c.save()
        c.rotate(22-48*phase,59f,-55.5f)
        paint.color = 0xff949090.toInt()
        c.drawRect(42f,-57f,59f,-54f,paint)
        c.restore()
        c.rotate(-18+40*phase,17f,-56.5f)
        image(c,hand,14f,-62f,34f,11f)
        c.restore()
    }

    fun draw(c: Canvas,g: GumballGame) {
        image(c,factory,0f,0f,1600f,900f)
        val angle = g.world.angle
        wheel(c,wheelBig,68f,192f,-angle*3-6)
        wheel(c,wheelBig,1290f,294f,-angle*3+5)
        wheel(c,wheelSmall,277f,323f,angle*5.1f+21)
        wheel(c,wheelSmall,1162f,247f,angle*5.1f+20)
        dispenser(c,g)
        paint.color = 0xffffe600.toInt()
        c.drawRect(640f,730f,640+32f*g.world.balls.size,762f,paint)
        paint.color = 0xff32a558.toInt()
        c.drawRect(640f,730f,640+32f*g.collected,762f,paint)
        image(c,panel,630f,721f,340f,49f)
        c.save()
        c.translate(800f,420f)
        c.save()
        c.rotate(angle)
        image(c,board,-455f,-255f,910f,510f)
        for (stick in g.current.canes) {
            cane(c,stick,true)
            cane(c,stick,false)
        }
        c.restore()
        for ((i,ball) in g.world.balls.withIndex()) {
            if (!ball.body.isActive) continue
            c.save()
            c.translate(ball.x,ball.y)
            c.rotate(ball.rotation)
            paint.color = colours[(g.level+i-1)%colours.size]
            c.drawCircle(0f,0f,19f,paint)
            image(c,sphere,-19f,-19f,38f,38f)
            c.restore()
        }
        c.restore()
    }

    fun overlay(c: Canvas,over: Boolean) {
        image(c,if (over) end else paused,405f,394f,312f,237f)
    }
}
