/* Google Santa Tracker Mercator, Copyright 2015 Google Inc. All rights reserved.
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
internal class MercatorView(context: VillageScreen, private val game: MercatorGame,
                           private val syncAudio: () -> Unit) : View(context), AutoCloseable {
    private val ui = context.ui
    private val bold = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val box = RectF()
    private val corners = Path()
    private val navy = 0xff213853.toInt()
    private val yellow = 0xffffce38.toInt()
    private val red = 0xffed1753.toInt()
    private val colors = intArrayOf(0x1875D1,0xAA46BB,0x28B5F5,0xBFC932,0xFB8B00,0xEB3F79)
    private fun image(name: String) = context.assets.open("mercator/$name.webp").use {
        checkNotNull(BitmapFactory.decodeStream(it))
    }
    private val frame = image("bg")
    private val loading = image("loading")
    private val paused = image("pausescreen")
    private val atlas = MercatorAtlas(context.assets)
    private var requested: MercatorLevel? = null
    private var map: Bitmap? = null
    private var running = false
    private var lastTime = 0L
    private var lastDescription = ""
    private val art = Array(10) { ShapeArt() }

    private class ShapeArt {
        val path = Path()
        val bounds = RectF()
        var owner: MercatorPiece? = null
        var revision = -1
        fun sync(piece: MercatorPiece) {
            if (owner === piece && revision == piece.revision) return
            owner = piece
            revision = piece.revision
            path.rings(piece.rings)
            path.computeBounds(bounds,true)
        }
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        requestMap()
    }

    private fun requestMap() {
        if (requested === game.current) return
        requested = game.current
        map = null
        atlas.request(game.current) {
            if (game.phase == MercatorPhase.EXIT) return@request
            map = it
            lastTime = 0L
            invalidate()
        }
    }

    private fun menu() = if (game.phase == MercatorPhase.PAUSE)
        listOf(ui["resume"],ui["restart_game"],ui[if (game.muted) "unmute_sound" else "mute_sound"],ui["back_gym"])
        else listOf(ui["playagain"],ui["back_gym"])

    private fun controls() = ui[if (game.carried) "mercator_move" else "mercator_controls"]

    private fun describe() {
        val detail = when (game.phase) {
            MercatorPhase.INTRO -> "OK " + ui["start"] + " · " + controls()
            MercatorPhase.PLAY -> ui["level"] + " " + game.level + " · " + ui["time"] + " " + game.seconds +
                " · " + ui("rail_score",game.score) + " · " + (game.selected+1) + " / " + game.pieces.size +
                " · " + controls()
            MercatorPhase.PAUSE -> ui["pause_label"] + " · " + menu()[game.focus]
            MercatorPhase.RESULT -> ui[if (game.won) "success" else "time_up"] + " · " + menu()[game.focus]
            MercatorPhase.EXIT -> ""
        }
        if (lastDescription != detail) {
            lastDescription = detail
            contentDescription = ui["scene_mercator"] + " · " + detail
        }
    }

    fun refresh(visible: Boolean) {
        running = visible
        if (!visible || !game.active) lastTime = 0L
        syncAudio()
        if (game.phase == MercatorPhase.EXIT) return
        requestMap()
        describe()
        invalidate()
    }

    private fun tick() {
        if (!running || !game.active || map == null) return
        val now = System.nanoTime()
        val seconds = game.seconds
        val level = game.level
        if (lastTime != 0L) game.advance(((now-lastTime)/1e9).coerceIn(0.0,.25))
        lastTime = if (game.active) now else 0L
        if (seconds != game.seconds || level != game.level || !game.active) {
            requestMap()
            describe()
            syncAudio()
        }
        if (game.active && map != null) postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        tick()
        val scale = min(width/1600f,height/900f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width-scale*1600)/2,(height-scale*900)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1600,900)
        canvas.drawColor(0xfffbbf2c.toInt())
        // Desktop SCSS uses a centered 1071x720 map, then the 1802x1094 desk
        // translated by -43.84% and -35.5% around the same anchor.
        canvas.save()
        canvas.translate(264.5f,90f)
        canvas.clipRect(0,0,MercatorMap.WIDTH,MercatorMap.HEIGHT)
        canvas.drawColor(0xfff6efe2.toInt())
        val board = map
        when {
            game.phase == MercatorPhase.PAUSE -> canvas.drawBitmap(paused,-239f,0f,bitmapPaint)
            board != null -> {
                canvas.drawBitmap(board,0f,0f,bitmapPaint)
                game.drawableSelection?.let { pieces(canvas,it) }
            }
        }
        canvas.restore()
        canvas.drawBitmap(frame,10f,62f,bitmapPaint)
        when (game.phase) {
            MercatorPhase.INTRO -> intro(canvas)
            MercatorPhase.PLAY -> {
                hud(canvas)
                if (game.transition >= 1.0) transition(canvas)
            }
            MercatorPhase.PAUSE, MercatorPhase.RESULT -> menu(canvas)
            MercatorPhase.EXIT -> Unit
        }
        canvas.restore()
    }

    private fun pieces(c: Canvas, focus: MercatorPiece) {
        for (p in game.pieces) if (p.matched) country(c,p,false)
        for (p in game.pieces) if (!p.matched && p !== focus) country(c,p,false)
        if (!focus.matched) country(c,focus,true)
        for (p in game.pieces) if (p.flash > 0) match(c,p)
    }

    private fun country(c: Canvas, p: MercatorPiece, focused: Boolean) {
        val shape = art[p.index]
        shape.sync(p)
        val color = colors[p.index % colors.size]
        if (focused) {
            line.color = navy
            line.strokeWidth = 6f
            c.drawPath(shape.path,line)
            line.color = if (game.carried) yellow else Color.WHITE
            line.strokeWidth = 3.5f
            c.drawPath(shape.path,line)
        }
        fill.color = color
        fill.alpha = if (p.matched) 191 else if (focused) 164 else 127
        c.drawPath(shape.path,fill)
        line.color = color or Color.BLACK
        line.strokeWidth = 1f
        c.drawPath(shape.path,line)
        if (focused) brackets(c,shape.bounds)
    }

    private fun brackets(c: Canvas, bounds: RectF) {
        val pad = (10 + 3*sin(game.elapsed*5)).toFloat()
        box.set(bounds)
        box.inset(-pad,-pad)
        box.left = box.left.coerceIn(9f,1015f)
        box.right = box.right.coerceIn(box.left+32f,1061f)
        box.top = box.top.coerceIn(9f,615f)
        box.bottom = box.bottom.coerceIn(box.top+32f,656f)
        val arm = min(23f,min(box.width(),box.height())*.32f)
        corners.rewind()
        for (i in 0..3) {
            val left = i < 2
            val top = i % 2 == 0
            val x = if (left) box.left else box.right
            val y = if (top) box.top else box.bottom
            corners.moveTo(x + if (left) arm else -arm,y)
            corners.lineTo(x,y)
            corners.lineTo(x,y + if (top) arm else -arm)
        }
        line.color = navy
        line.strokeWidth = 9f
        c.drawPath(corners,line)
        line.color = if (game.carried) yellow else Color.WHITE
        line.strokeWidth = 4f
        c.drawPath(corners,line)
    }

    private fun match(c: Canvas, p: MercatorPiece) {
        val t = (1-p.flash/1.5).toFloat()
        val x = if (game.current.map.world) 535.5f else p.x.toFloat().coerceIn(175f,896f)
        val y = if (game.current.map.world) 360f else p.y.toFloat().coerceIn(62f,611f)
        fill.color = colors[p.index % colors.size]
        fill.alpha = (153*(1-t)).toInt()
        c.drawCircle(x,y,12f + 138f*sqrt(t),fill)
        val alpha = (255*min(1f, min(t/.15f,(1-t)/.2f))).roundToInt().coerceIn(0,255)
        val name = ui[p.shape.label]
        val pos = y+4-20*t
        label(c,name,x+2,pos+3,39f,342f,Color.argb(alpha,28,47,63))
        label(c,name,x,pos,39f,342f,Color.argb(alpha,255,255,255))
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, max: Float,
                      color: Int = Color.WHITE, font: Typeface = bold) {
        fill.typeface = font
        fill.textSize = size
        fill.color = color
        fill.fitLabel(text,max)
        c.drawText(text,x,y-(fill.ascent()+fill.descent())*.5f,fill)
    }

    private fun panel(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = h/2) {
        fill.color = color
        c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,fill)
    }

    private fun button(c: Canvas, text: String, x: Float, y: Float, w: Float, selected: Boolean) {
        if (selected) panel(c,x,y,w+14,88f,yellow)
        panel(c,x,y,w,74f,if (selected) 0xffb90a3a.toInt() else 0xff15304d.toInt())
        panel(c,x,y-4,w,70f,if (selected) red else 0xff335b80.toInt())
        label(c,text,x,y-5,32f,w-45)
    }

    private fun intro(c: Canvas) {
        panel(c,800f,445f,756f,600f,navy,44f)
        label(c,ui["scene_mercator"],800f,222f,73f,690f,font=script)
        c.drawBitmap(loading,590f,193f,bitmapPaint)
        label(c,ui["mercator_controls"],800f,575f,31f,688f)
        button(c,"OK   " + ui["start"],800f,663f,358f,true)
    }

    private fun hud(c: Canvas) {
        val time = (game.seconds/60).toString().padStart(2,'0') + ":" + (game.seconds%60).toString().padStart(2,'0')
        panel(c,800f,70f,706f,70f,navy)
        val hurry = game.seconds <= 10
        if (hurry && game.elapsed%1 < .5) panel(c,800f,70f,193f,79f,yellow)
        panel(c,800f,70f,178f,70f,if (hurry) red else 0xff2277bd.toInt())
        label(c,time,800f,70f,41f,150f)
        label(c,ui["level"] + " " + game.level + " / 10",582f,70f,30f,213f)
        label(c,ui("rail_score",game.score),1018f,70f,30f,216f,yellow)
        panel(c,800f,826f,1050f,66f,navy)
        label(c,controls(),723f,826f,29f,832f,if (game.carried) yellow else Color.WHITE)
        panel(c,1243f,826f,134f,52f,0xff335b80.toInt())
        label(c,game.pieces.count { it.matched }.toString() + " / " + game.pieces.size,1243f,826f,30f,114f)
    }

    private fun transition(c: Canvas) {
        val t = game.transition.toFloat()
        val cover = min(1f,min((t-1)*2,(2.75f-t)*2)).coerceAtLeast(0f)
        // The original red iris closes from the edges, then opens on the new map.
        line.strokeWidth = 960f*cover
        line.color = 0xffea4437.toInt()
        if (cover > 0) c.drawCircle(800f,450f,960f-line.strokeWidth/2,line)
        if (t >= 1.5f) {
            val alpha = ((2.45f-t)/.2f).coerceIn(0f,1f)
            label(c,game.level.toString(),800f,450f,168f * min(1f,t-1.0f),500f,
                Color.argb((255*alpha).toInt(),255,255,255),script)
        }
    }

    private fun menu(c: Canvas) {
        val pause = game.phase == MercatorPhase.PAUSE
        val title = if (pause) "pause_label" else if (game.won) "success" else "time_up"
        val x = if (pause) 1036f else 800f
        if (!pause) c.drawColor(0x61132942)
        panel(c,x,450f,if (pause) 545f else 625f,if (pause) 608f else 464f,navy,41f)
        label(c,ui[title],x,if (pause) 211f else 284f,61f,488f,font=script)
        val score = ui("rail_score",game.score) + "   ·   " + ui["level"] + " " + game.level + " / 10"
        label(c,score,x,if (pause) 286f else 366f,31f,481f,yellow)
        menu().forEachIndexed { index,text ->
            button(c,text,x,(if (pause) 382f else 477f)+101f*index,451f,index == game.focus)
        }
    }

    override fun close() = atlas.close()
}
