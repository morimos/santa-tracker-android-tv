/* Google Santa Tracker Present Bounce, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import kotlin.math.*

/** Independent Web SVG layers, rasterized at import time, painted in 1600 × 900 board units. */
internal class BounceArt(context: Context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dest = RectF()
    private val images = context.assets.list("presentbounce")!!.filter { it.endsWith(".webp") }
        .associate { file ->
            file.removeSuffix(".webp") to context.assets.open("presentbounce/$file").use {
                requireNotNull(BitmapFactory.decodeStream(it))
            }
        }
    private val track = Array(12) { "track$it" }
    private val spheres = Array(4) { "presentBall$it" }
    private val boxes = Array(4) { "presentSquare$it" }

    fun image(c: Canvas, name: String, x: Float, y: Float, width: Float) {
        val bitmap = images.getValue(name)
        dest.set(x,y,x+width,y+width*bitmap.height/bitmap.width)
        paint.color = Color.WHITE
        c.drawBitmap(bitmap,null,dest,paint)
    }

    fun board(c: Canvas, g: BounceGame) {
        val level = g.level
        for (beam in level.beams) {
            c.save()
            c.translate(beam.x,beam.y)
            c.rotate(beam.angle)
            if (beam.art.startsWith("angled")) image(c,beam.art,-197.5f,-117.5f,395f)
            else image(c,beam.art,-160f,-33f,320f)
            c.restore()
        }
        val goalY = level.goalY-86.5f
        var y = goalY+190f
        while (y<1030) {
            image(c,"target-part",level.goalX-100,y,200f)
            y += 55f
        }
        if (g.world.falling) {
            val x = g.world.x
            val top = g.world.y
            c.save()
            c.translate(x,top)
            paint.color = 0x40424242
            if (level.square) {
                c.save()
                c.rotate(g.world.angle,10f,10f)
                c.drawRect(-15f,-15f,35f,35f,paint)
                c.restore()
            } else c.drawCircle(10f,10f,25f,paint)
            c.rotate(g.world.angle)
            image(c,if (level.square) boxes[g.color] else spheres[g.color],-25f,-25f,50f)
            c.restore()
        }
        image(c,"target",level.goalX-100,goalY,200f)
        val px = level.pipeX-180.5f
        val py = level.pipeY-60f
        y = py
        while (y > -100) {
            y -= 192f
            image(c,"pipe-part",px,y,196f)
        }
        image(c,"pipe",px,py,196f)
        val pressed = if (g.dropTime > 3) 5f else 0f
        image(c,"button",px+230+pressed,level.pipeY-35+pressed,131f)
    }

    fun tool(c: Canvas, type: Tool, frame: Int, compression: Int = 0) {
        if (type == Tool.SPRING) {
            val offset = 32f * sin(compression * PI.toFloat() / 12)
            c.save()
            c.translate(0f,offset-40)
            c.scale(1f,1-offset/86)
            image(c,"spring",-37.5f,0f,75f)
            c.restore()
            image(c,"springTop",-37.5f,offset-40,75f)
        } else {
            image(c,track[Math.floorMod(frame,24)/2],-195f,-40f,390f)
            c.save()
            c.rotate(frame*4f,-155f,0f)
            image(c,"wheelLeft",-187f,-32f,64f)
            c.restore()
            c.save()
            c.rotate(frame*4f,153f,0f)
            image(c,"wheelRight",121f,-32f,64f)
            c.restore()
        }
    }
}
