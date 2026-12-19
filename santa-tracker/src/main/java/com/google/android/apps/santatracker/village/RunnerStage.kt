/* Google Santa Tracker Runner, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import kotlin.math.*

/** Web desktop layout at 1920 × 1080. The moving props use the wider 2115 px paper roll. */
internal class RunnerStage(assets: AssetManager, private val game: RunnerGame, script: Typeface) {
    private val art = assets.list("runner").orEmpty().associate { file ->
        val image = assets.open("runner/$file").use { checkNotNull(BitmapFactory.decodeStream(it)) }
        image.density = Bitmap.DENSITY_NONE
        file.substringBeforeLast('.') to image
    }
    private val pixels = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = script
        textAlign = Paint.Align.CENTER
        strokeWidth = 5f
    }
    private val source = Rect()
    private val target = RectF()
    private val stripes = intArrayOf(0x22d0bd,0x03d32b,0x3cc800,0x99d400,0xe8c000,0xeb6201)
    private val windows = tile("bg-windows-repeating")
    private val ceiling = tile("ceiling-repeating")
    private val tread = tile("treadmill-belt")
    private val tracks = tile("bg-tile-track")
    private val seconds get() = game.tick / 60f
    private val turns get() = game.distance.toFloat() / 350f

    private fun tile(name: String) = BitmapShader(art.getValue(name), Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)

    private fun band(c: Canvas, shader: Shader, x: Float, y: Float, w: Float, h: Float, offset: Float) {
        c.save()
        c.translate(x - offset, y)
        pixels.shader = shader
        c.drawRect(offset, 0f, offset + w, h, pixels)
        pixels.shader = null
        c.restore()
    }

    private fun image(c: Canvas, id: String, x: Float, y: Float) {
        c.drawBitmap(art.getValue(id), x, y, pixels)
    }

    private fun sheet(c: Canvas, id: String, x: Float, y: Float, w: Int, frame: Int) {
        val b = art.getValue(id)
        source.set(frame*w, 0, (frame+1)*w, b.height)
        target.set(x, y, x + w, y + b.height)
        c.drawBitmap(b, source, target, pixels)
    }

    private fun spin(c: Canvas, id: String, x: Float, y: Float, rotation: Float) {
        val b = art.getValue(id)
        c.save()
        c.rotate(rotation % 360, x + b.width*.5f, y + b.height*.5f)
        c.drawBitmap(b, x, y, pixels)
        c.restore()
    }

    fun draw(c: Canvas) {
        c.drawColor(0xff878384.toInt())
        band(c, windows, 0f, 0f, 1920f, 810f, 328f)
        c.save()
        c.clipRect(0,0,1920,810)
        target.set(0f,-117f,1920f,927f)
        c.drawBitmap(art.getValue("bg-wall-shadow"), null, target, pixels)
        stage(c)
        c.translate(-97.5f,810f)
        // The tall roll sits behind short platforms at the 150 px overlap.
        for (layer in 0..2) {
            for (p in game.track.pieces) {
                val type = p.sprite
                val z = when {
                    type.platform -> if (type.height == 270) 1 else 0
                    type.boost || type.points > 0 -> 3
                    else -> 2
                }
                if (layer == z) scenery(c,p)
            }
        }
        val goal = (game.finish - game.distance).toFloat()
        if (goal in -300f..2115f) {
            val f = game.tick % 180
            sheet(c,"finish",goal,-380f,300,if (f in 144..152 || f >= 162) 0 else 1)
        }
        deer(c)
        for (p in game.track.pieces) if (p.sprite.points > 0 || p.sprite.boost) pickup(c,p)
        band(c,tracks,0f,-7f,2115f,10f,turns*25f/.072f % 25)
        c.restore()
        foreground(c)
    }

    private fun stage(c: Canvas) {
        c.save()
        c.translate(255f,140f)
        spin(c,"paper-stage-gear-big",-88f,348f,-turns*120)
        spin(c,"paper-stage-gear-big",1372f,-9f,turns*120)
        spin(c,"paper-stage-gear-big",1408f,337f,turns*120)
        spin(c,"paper-stage-gear-small",1375f,-57f,-turns*180)
        image(c,"paper-stage-left",-102f,-55f)
        image(c,"paper-stage-right",1377f,-55f)
        c.save()
        c.clipRect(0,0,1410,670)
        val mountain = (352.5f + game.tick*.25f) % 1490
        image(c,"bg-tile-layer1",-mountain,0f)
        image(c,"bg-tile-layer1",1490-mountain,0f)
        c.restore()
        val trees = -352.5f - game.tick*.5f % 2980
        image(c,"bg-tile-layer2",trees,428f)
        if (trees + 2980 < 1665) image(c,"bg-tile-layer2",trees + 2980,428f)
        image(c,"foreground-gear-base",1112.5f,647f)
        spin(c,"foreground-gear-big",1157.5f,604f,turns*90)
        spin(c,"foreground-gear-small",1129.5f,608f,-turns*120)
        c.restore()
    }

    private fun scenery(c: Canvas, p: RunnerPiece) {
        val sprite = p.sprite
        val x = (p.x - game.distance).toFloat()
        if (x > 2115) return
        val y = if (sprite.platform) 0f else p.y.toFloat()+2f
        val b = art.getValue(sprite.image)
        if (sprite.tree || sprite.platform) {
            val center = x + (b.width - 50) * .5f
            val radius = if (sprite.tree) 32f else 132f
            val bottom = if (sprite.tree) -140f else -40f
            ink.color = 0xb3406c82.toInt()
            c.drawLine(center-radius,-779f,center-radius,bottom,ink)
            c.drawLine(center+radius,-779f,center+radius,bottom,ink)
            if (sprite.tree) image(c,"ceiling-roller-short",center-75,-789f)
            else image(c,"ceiling-roller-long",center-175,-789f)
        }
        if (sprite == RunnerSprite.TRASH) {
            sheet(c,sprite.image,x,y-b.height,206,if (p.hit < 0) 0 else 1)
        } else c.drawBitmap(b,x,y-b.height,pixels)
    }

    private fun pickup(c: Canvas, p: RunnerPiece) {
        val sprite = p.sprite
        val x = (p.x - game.distance).toFloat()
        if (x > 2115) return
        val y = p.y.toFloat()
        val elapsed = if (p.hit < 0) 0 else game.tick - p.hit
        if (elapsed < 30) {
            c.save()
            val zoom = 1 + elapsed / 30f
            pixels.alpha = 255 - elapsed * 255 / 30
            c.scale(zoom,zoom,x+sprite.width*.5f,y+sprite.height*.5f)
            if (sprite.boost) {
                spin(c,if (sprite == RunnerSprite.CLOCK) "orb-time-back" else "orb-magnet-back",x,y,seconds*180)
            }
            if (sprite.points == 100) {
                val frame = ((game.tick % 300 - 276) / 6).coerceIn(0,3)
                sheet(c,sprite.image,x,y,sprite.width,frame)
            } else image(c,sprite.image,x,y)
            pixels.alpha = 255
            c.restore()
        }
        if (p.hit >= 0 && sprite == RunnerSprite.CLOCK && elapsed < 120) {
            ink.color = Color.WHITE
            ink.alpha = min(255, (120-elapsed)*255/90)
            ink.textSize = 42f
            ink.setShadowLayer(4f,1f,2f,Color.DKGRAY)
            c.drawText("+00:10",x+30,y+36,ink)
            ink.clearShadowLayer()
        }
    }

    private fun deer(c: Canvas) {
        val x = game.x.toFloat()
        val y = game.y.toFloat()
        c.save()
        c.rotate(game.angle.toFloat(),x+137.5f,y-85f)
        when (game.pose) {
            RunnerPose.RUN -> sheet(c,"hero",x,y-170,275,(turns*12).toInt()%9)
            RunnerPose.SLIDE -> sheet(c,"hero-slide",x,y-170,275,(seconds*8).toInt()%4)
            RunnerPose.CRASH -> {
                pixels.alpha = 128 + (120-game.crash)%12*11
                image(c,"hero-crash",x,y-170)
                pixels.alpha = 255
            }
            else -> image(c,"hero-jump-01",x,y-170)
        }
        c.restore()
        val centerX = x + game.pose.dx + game.pose.width*.5f
        val centerY = y - game.pose.dy - game.pose.height*.5f
        if (game.crash > 90) {
            val scale = 1 + (120 - game.crash)/30f
            c.save()
            c.scale(scale,scale,centerX,centerY)
            pixels.alpha = (game.crash - 90)*255/30
            image(c,"hit-cloud",centerX-60,centerY-60)
            pixels.alpha = 255
            c.restore()
        }
        if (game.magnet > 0) {
            pixels.alpha = min(30, min(game.magnet,1201-game.magnet))*255/30
            spin(c,"orb-magnet-back",x+game.pose.dx-75,centerY-30,seconds*180)
            image(c,"orb-magnet-front",x+game.pose.dx-75,centerY-30)
            pixels.alpha = 255
        }
    }

    private fun foreground(c: Canvas) {
        image(c,"spotlight",185f,0f)
        c.save()
        c.scale(.25f,.25f)
        band(c,ceiling,0f,0f,7680f,120f,80f)
        c.restore()
        image(c,"treadmill-base",155f,810f)
        val belt = turns * 15.7f * 22f % 22
        band(c,tread,194f,811f,431f,3f,belt)
        band(c,tread,194f,848f,431f,3f,-belt)
        repeat(6) { spin(c,"treadmill-gears",239f+62*it,814f,-turns*1200-it*43) }
        image(c,"treadmill-shadow",155f,810f)
        image(c,"treadmill-corners",155f,810f)

        image(c,"foreground-machines",25f,700f)
        spin(c,"foreground-machines-cog",45f,712f,seconds*180)
        spin(c,"foreground-machines-cog",92f,712f,seconds*180+36)
        ink.color = Color.WHITE
        ink.textSize = 40f
        if (game.changing) {
            c.save()
            c.clipRect(179,705,270,763)
            val t = (game.tick % 1800 - 1680) / 60f
            stripes.forEachIndexed { i, color ->
                val y = 786f - (t - i*.13f) * 250f / 1.9f
                ink.color = color or Color.BLACK
                c.drawRect(179f+i*15,y,195f+i*15,y+150f,ink)
            }
            ink.color = Color.WHITE
            c.drawText("!",224f,748f,ink)
            c.restore()
        } else {
            val dial = when (game.stage) { 0 -> 23; 1 -> 37; 2 -> 57; else -> 63 }
            c.drawText((if (game.phase == RunnerPhase.INTRO) 0 else dial + game.tick/45%2).toString(),
                224f,748f,ink)
        }
        image(c,"foreground-operator",181f,708f)
        image(c,"foreground-cooling-off",1459f,670f)
    }
}
