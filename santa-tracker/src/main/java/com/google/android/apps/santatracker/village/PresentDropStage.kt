/* Google Santa Tracker Present Drop, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import kotlin.math.abs

/** Desktop 1800 x 1150 scenery, cropped around the original 889 x 660 playfield. */
internal class PresentDropStage(assets: AssetManager, private val game: PresentDropGame, sans: Typeface) {
    private fun sheet(assets: AssetManager, name: String) = assets.open("presentdrop/$name.png").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    private val environment = sheet(assets, "environment")
    private val mountains = sheet(assets, "mountains")
    private val player = sheet(assets, "player")
    private val rails = sheet(assets, "player-rails")
    private val trains = sheet(assets, "chimneys")
    private val background = sheet(assets, "level-bg")
    private val foreground = sheet(assets, "level-fg")
    private val src = Rect()
    private val dest = RectF()
    private val image = Paint(Paint.FILTER_BITMAP_FLAG)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = sans
        textAlign = Paint.Align.CENTER
        strokeWidth = 2f
    }
    private val sky = LinearGradient(0f,-1425f,0f,1015f,0xff8bbedb.toInt(),0xffa0d7ef.toInt(),Shader.TileMode.CLAMP)
    private val snow = LinearGradient(0f,1015f,0f,3015f,0xffededed.toInt(),Color.WHITE,Shader.TileMode.CLAMP)
    private val navy = 0xff002c65.toInt()
    private val steel = 0xff818181.toInt()
    private val door = 0xff6d6e70.toInt()
    private val floors = floatArrayOf(490f,610f,730f,855f)

    private fun Canvas.sprite(sheet: Bitmap, sx: Int, sy: Int, w: Int, h: Int, x: Float, y: Float, scale: Float = 1f) {
        src.set(sx,sy,sx+w,sy+h)
        dest.set(x,y,x+w*scale,y+h*scale)
        drawBitmap(sheet,src,dest,image)
    }

    private fun Canvas.rect(x: Float, y: Float, w: Float, h: Float, color: Int) {
        paint.color = color
        drawRect(x,y,x+w,y+h,paint)
    }

    fun draw(c: Canvas) = with(c) {
        save()
        translate(60f,-190f)
        landscape()
        translate(455.5f,400f)
        clipRect(0,0,889,660)
        rect(0f,0f,889f,660f,navy)
        rect(0f,0f,889f,10f,steel)
        for (i in 0..3) sprite(environment,0,300,104,34,90f+200*i,5f)
        sled()
        scenery()
        for (i in game.gifts.indices) {
            val gift = game.gifts[i]
            val x = gift.left.toFloat()
            val y = gift.y.toFloat()
            rect(x,y,20f,20f,0xffdb4536.toInt())
            rect(x+9,y,2f,20f,0xfffedf00.toInt())
            rect(x,y+9,20f,2f,0xfffedf00.toInt())
        }
        for (i in game.trains.indices) train(game.trains[i])
        rect(0f,650f,889f,10f,steel)
        rect(0f,0f,889f,41f,0x1a000000)
        rect(0f,41f,17f,619f,0x1a000000)
        rect(872f,41f,17f,619f,0x1a000000)
        restore()
    }

    private fun Canvas.landscape() {
        paint.shader = sky
        rect(-60f,190f,1920f,825f,Color.WHITE)
        paint.shader = snow
        rect(-60f,1015f,1920f,255f,Color.WHITE)
        paint.shader = null
        for (i in -1..2) sprite(mountains,0,0,886,196,886f*i-28,819f)
        sprite(environment,300,150,210,150,65f,900f)
        sprite(environment,300,0,210,150,1515f,900f)
        sprite(environment,150,0,114,114,1596f,310f)
        sprite(environment,0,0,146,88,1574f,500f)
        sprite(environment,0,0,146,88,1354f,150f)
        sprite(environment,0,0,146,88,136.5f,162f,.5f)
        sprite(environment,0,0,146,88,522f,213f,.7f)
        sprite(environment,0,0,146,88,122f,613f,.7f)
        sprite(environment,0,0,146,88,41f,406.6f,.85f)
        rect(250f,360f,1291f,700f,0xffcccccc.toInt())
        rect(244f,340f,1304f,20f,0xff808284.toInt())
        rect(250f,360f,1291f,12f,0xffb4b6b9.toInt())
        for (y in floors) {
            window(313f,y)
            window(1460f,y)
        }
        rect(296f,960f,55f,100f,door)
        rect(339f,1002f,5f,17f,0xffa7a9ab.toInt())
        rect(311f,975f,25f,25f,Color.WHITE)
        rect(1431f,958f,40f,102f,door)
        rect(1475f,958f,40f,102f,door)
        sprite(environment,300,300,9,17,1417f,1005f)
        sprite(environment,75,150,55,92,380f,978f)
        sprite(environment,0,150,55,92,1371f,978f)
    }

    private fun Canvas.window(x: Float, y: Float) {
        rect(x,y,18f,24f,0xff009ee1.toInt())
        rect(x-3,y+24,24f,6f,0xffa7a9ab.toInt())
    }

    private fun Canvas.sled() {
        paint.color = Color.WHITE
        drawLine(0f,154f,60f,112f,paint)
        drawLine(60f,112f,829f,112f,paint)
        drawLine(829f,112f,889f,154f,paint)
        val back = if (game.pullingRight) 1 else 0
        sprite(environment,150+66*back,300,66,105,22f+11*back,62f)
        sprite(environment,150+66*back,150,66,105,790f+11*back,62f)
        val left = game.x.toFloat() - 150
        rect(left+30,110f,220f,4f,navy)
        val frame = ((PresentDropGame.RELOAD - game.reload) * 4 / PresentDropGame.RELOAD).coerceAtMost(3)
        sprite(player,frame*62,0,62,103,left+107,35f)
        sprite(player,0,110,281,117,left,52f)
    }

    /** The right-aligned 4450 px background repeats panel 0. Both layers enter from the left. */
    private fun Canvas.scenery() {
        val elapsed = game.tick - (game.level - 1) * PresentDropGame.LEVEL_TICKS
        val current = (1 - game.level) and 3
        val previous = (current + 1) and 3
        val changing = game.level > 1
        val bg = if (changing) (elapsed / 120f).coerceAtMost(1f) else 1f
        val x = -1f - 890f * (1 - bg)
        if (bg < 1f) sprite(background,previous*890,0,890,490,x+890,165f)
        sprite(background,current*890,0,890,490,x,165f)
        for (i in 0..22) sprite(rails,0,30,40,25,i*40f,193f)
        val right = if (changing && elapsed < 420) previous else current
        val offset = -43f + elapsed % 420 * 932f / 420
        sprite(foreground,right*932,0,932,361,offset,189f)
        sprite(foreground,current*932,0,932,361,offset-932,189f)
        for (i in 0..22) sprite(rails,0,0,40,26,i*40f,164f)
    }

    private fun Canvas.train(train: PresentDropGame.Train) {
        if (train.x > 889 || train.x < -180) return
        val h = if (train.large) 150 else 123
        val sx = if (train.large) 200 else 0
        val y = if (train.large) 80f else 50f
        save()
        translate(train.x.toFloat(),635f-h)
        if (train.flag.isNotEmpty() && train.flagTicks > -12) {
            val lift = minOf(36-train.flagTicks,12+train.flagTicks,12) / 12f
            val top = 20f - 55f * lift
            rect(66f,top-5,6f,58f,0xffe29e26.toInt())
            rect(44f,top+5,50f,34f,0xffcf181f.toInt())
            paint.color = Color.WHITE
            paint.textSize = 20f
            paint.fitLabel(train.flag,47f)
            drawText(train.flag,69f,top+22-(paint.ascent()+paint.descent())*.5f,paint)
        }
        val pump = 1f - abs(game.tick % 60 - 30) / 30f
        save()
        rotate(27f*pump,86f,y+22)
        sprite(trains,100,150,75,30,84f,y+3)
        restore()
        save()
        rotate(-60f*pump,160f,y+15)
        sprite(trains,sx,150,27,16,135f,y)
        restore()
        sprite(trains,sx,0,180,h,0f,0f)
        wheel(20f,h-9f)
        wheel(130f,h-9f)
        restore()
    }

    private fun Canvas.wheel(x: Float, y: Float) {
        save()
        rotate(180f - game.tick % 18 * 10,x+15,y+15)
        sprite(trains,300,150,30,30,x,y)
        restore()
    }
}
