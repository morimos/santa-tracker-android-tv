/* Google Santa Tracker Wrap Battle, Copyright 2016 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.graphics.*
import android.view.View
import kotlin.concurrent.thread
import kotlin.math.*

/** Compose Google's DJ poses behind and in front of the decks. Keep the
 * four lanes clear by moving the two speaker walls to the outer TV edges. */
internal class BattleStage(private val view: View) {
    private val source = Rect()
    private val dest = RectF()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val background = LinearGradient(0f,0f,0f,630f,0xff2957bf.toInt(),Color.BLACK,Shader.TileMode.CLAMP)
    private val beams = intArrayOf(0x9900ffc6.toInt(),0x99ffff00.toInt(),0x99ff9c00.toInt(),0x99ff00ff.toInt())
    fun image(name: String) = view.resources.assets.open("battle/$name").use {
        checkNotNull(BitmapFactory.decodeStream(it))
    }
    private val table = image("table.png")
    private val deck = image("turn-tables.png")
    private val crowd = image("crowd-background.png")
    private val boom = image("speaker-boom.png")
    private val colors = listOf("blue","green","red")
    private val sides = listOf("left","right")
    private val paper = listOf("left","center","right").map { image("wrap-$it.png") }
    private val speaker = sides.map { image("speaker-$it-corner.png") }
    private val foam = sides.map { image("speaker-$it-corner-foam.png") }
    private val presents = colors.map { color -> listOf(true,false).map { image("gift_${color}_$it.png") } }
    private val toys = List(8) { image("toys-0${it+1}.png") }

    private class Pose(val atlas: Bitmap,val left: Int,val top: Int,val width: Int,val height: Int)
    private val poses = Array(2) { arrayOfNulls<Pose>(9) }
    private val names = listOf("idle_1","idle_2","fail") +
        colors.map { "wrap_back_$it" } + colors.map { "wrap_front_$it" }

    // Decode the idle pair before the first frame and load the remaining
    // motion atlases off the UI thread, preloading both sides in pose order.
    private val loader: Thread
    init {
        val catalog = view.resources.assets.open("battle/poses.txt").bufferedReader().use { file ->
            file.readLines().associate { line ->
                val data = line.split(' ')
                data.first() to data.drop(1).map { it.toInt() }
            }
        }
        fun load(side: Int,index: Int): Pose {
            val name = (if (side == 0) "boy_" else "girl_") + names[index]
            val sizes = catalog.getValue(name)
            return Pose(image("$name.webp"),sizes[0],sizes[1],sizes[2],sizes[3])
        }
        for (side in 0..1) poses[side][0] = load(side,0)
        loader = thread(name = "battle-poses") {
            for (index in intArrayOf(1,2,3,6,4,7,5,8)) for (side in 0..1) {
                if (Thread.currentThread().isInterrupted) return@thread
                val pose = load(side,index)
                view.post { poses[side][index] = pose }
            }
        }
    }

    fun close() { loader.interrupt() }

    private fun Canvas.blit(image: Bitmap,x: Float,y: Float,w: Float,h: Float) {
        dest.set(x,y,x+w,y+h)
        drawBitmap(image,null,dest,paint)
    }

    private fun Canvas.frame(side: Int,pose: Int,frame: Int) {
        val p = poses[side][pose] ?: if (pose < 6) poses[side][0]!! else return
        val w = p.atlas.width/6
        val h = p.atlas.height/4
        val x = frame%6*w
        val y = frame/6*h
        source.set(x,y,x+w,y+h)
        dest.set((p.left-200).toFloat(),(p.top-250).toFloat(),
            (p.left-200+p.width).toFloat(),(p.top-250+p.height).toFloat())
        drawBitmap(p.atlas,source,dest,paint)
    }

    private fun Canvas.dj(side: Int,g: BattleGame,beat: Double) {
        val center = if (side == 0) 286f else 1314f
        val time = beat-g.wrapping[side]
        val gift = g.gifts[side]
        val color = gift%3
        val failed = g.failed[side]
        val first = if (failed) 2 else 0
        val action = time >= first && time < first+2
        val pose = when {
            action -> 3+color
            failed && time >= 0 && time < 2 -> 2
            else -> (beat/2).toInt()%2
        }
        val index = if (time in 0.0..4.0 && pose >= 2) (time*12).toInt()%24 else (beat*12).toInt()%24
        save()
        translate(center,505f)
        if (g.mega) scale(1.38f,1.38f) else scale(1.22f,1.22f)
        frame(side,pose,index)
        blit(deck,-187.5f,-15f,375f,20f)
        if (time >= -.5 && time < first+.2) blit(toys[gift%8],-55f,-86f,110f,110f)
        if (action) frame(side,6+color,index)
        if (time >= first+2 && time < first+2+.5*1000/g.song.beatMs) {
            blit(presents[color][if (failed) 1 else 0],-75f,-86f,150f,110f)
        }
        restore()
    }

    private fun Canvas.wall(side: Int,beat: Double) {
        val scale = .7f+.3f*max(0f,1f-(beat%1).toFloat()*3f)
        for (col in 0..1) for (row in 0..1) {
            val x = if (side == 0) col*126f-20 else 1477f-col*126f
            val y = row*236f+38f
            if (row == 1 && col == 1) {
                blit(speaker[side],x,y,143f,238f)
                val d = scale*91f
                val left = x+(if (side == 0) 61f else 82f)-d/2
                blit(boom,left,y+56-d/2,d,d)
                blit(boom,left,y+178-d/2,d,d)
            } else blit(foam[side],x,y,143f,238f)
        }
    }

    fun draw(c: Canvas,g: BattleGame,beat: Double) = with(c) {
        paint.shader = background
        drawRect(0f,0f,1600f,900f,paint)
        paint.shader = null
        wall(0,beat)
        wall(1,beat)
        for (side in 0..1) {
            val x = if (side == 0) 336f else 1264f
            for (i in beams.indices) {
                val angle = sin(beat*(if (g.mega) 1.1 else .55)*(1+i*.12)+i*1.6)
                val end = x+(angle*640).toFloat()
                paint.color = beams[i]
                paint.strokeWidth = 4f
                drawLine(x,505f,end,0f,paint)
                paint.alpha = 29
                paint.strokeWidth = 19f
                drawLine(x,505f,end,0f,paint)
            }
        }
        paint.alpha = 255
        blit(table,-210f,505f,1010f,394f)
        blit(table,800f,505f,1010f,394f)
        dj(0,g,beat)
        dj(1,g,beat)
        blit(paper[0],-133f,538f,324f,61f)
        blit(paper[1],211f,538f,324f,61f)
        blit(paper[1],1065f,538f,324f,61f)
        blit(paper[2],1409f,538f,324f,61f)
        val bounce = (16*cos(beat*Math.PI*2)).toFloat()
        blit(crowd,-12f,617f+bounce,1625f,603f)
    }
}
