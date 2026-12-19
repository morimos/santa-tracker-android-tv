/* Google Santa Tracker Elf Ski, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.google.android.apps.santatracker.R

/** TV overlays are kept separate from the GL slope so labels remain crisp at the TV's resolution. */
@SuppressLint("ViewConstructor")
internal class SkiHud(context: VillageScreen, private val game: SkiGame) : View(context) {
    private val ui = context.ui
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val art = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val bold = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val dest = RectF()
    private fun load(name: String) = context.assets.open("ski/$name.png").use {
        checkNotNull(BitmapFactory.decodeStream(it))
    }
    private val ready = load("loading")
    private val result = load("gameover")
    private val logo = load("logo")
    private val crimson = 0xffef364d.toInt()
    private val gold = 0xffffce27.toInt()
    private val blue = 0xff057bad.toInt()
    private val deep = 0xff153e63.toInt()
    private val snow = 0xfff5f2e2.toInt()
    private val sky = Paint().apply {
        shader = LinearGradient(0f,0f,0f,720f,0xff51c2e8.toInt(),0xffb5ecef.toInt(),Shader.TileMode.CLAMP)
    }
    private val instructions = ui["ski_controls"]
    private val points = ui["points"]
    private val clock = ui["time"]
    private val menu = arrayOf(ui["resume"],ui["restart_game"],ui["sound_on"],ui["back_wrapping"])
    private val end = arrayOf(ui["playagain"],ui["back_wrapping"])
    private val pause = "OK  ·  "+ui["pause_label"]
    private var lastTime = -1
    private var time = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private var describedPhase: SkiPhase? = null
    private var describedSecond = -1
    private var describedScore = -1

    fun refresh() {
        invalidate()
        val second = game.tick / 60
        // GL updates up to 60 times a second. Only announce meaningful state changes.
        if (game.phase == SkiPhase.RUN && describedPhase == game.phase &&
            describedSecond == second && describedScore == game.score) return
        describedPhase = game.phase
        describedSecond = second
        describedScore = game.score
        menu[2] = ui[if (game.muted) "sound_on" else "sound_off"]
        val detail = when (game.phase) {
            SkiPhase.READY -> instructions + " · OK " + ui["start"]
            SkiPhase.RUN, SkiPhase.CRASH -> "$points ${game.score} · $clock $second"
            SkiPhase.PAUSE -> ui["pause_label"] + " · " + menu[game.menu]
            SkiPhase.RESULT -> ui["end_game"] + " · $points ${game.score} · " + end[game.menu]
        }
        contentDescription = ui["scene_elfski"] + " · " + detail
    }

    private fun Canvas.image(source: Bitmap,x: Float,y: Float,width: Float) {
        val h = width*source.height/source.width
        dest.set(x-width/2,y-h/2,x+width/2,y+h/2)
        drawBitmap(source,null,dest,art)
    }

    private fun Canvas.box(x: Float,y: Float,w: Float,h: Float,color: Int,r: Float = 28f) {
        ink.color = color
        drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,ink)
    }

    private fun Canvas.label(value: String,x: Float,y: Float,size: Float,w: Float,
                             color: Int = Color.WHITE,font: Typeface = bold) {
        ink.color = color
        ink.textSize = size
        ink.typeface = font
        ink.fitLabel(value,w)
        drawText(value,x,y-(ink.ascent()+ink.descent())*.5f,ink)
    }

    private fun Canvas.gift(x: Float,y: Float) {
        box(x,y,36f,34f,0xff87488f.toInt(),5f)
        box(x,y,7f,34f,gold,1f)
        box(x,y-6,40f,6f,gold,1f)
    }

    private fun Canvas.button(x: Float,y: Float,width: Float,text: String,focused: Boolean) {
        if (focused) box(x,y+6,width,64f,0xffdf8d14.toInt(),32f)
        box(x,y,width,64f,if (focused) gold else 0xffe6f4fb.toInt(),32f)
        label(text,x,y,27f,width-40,deep)
    }

    private fun Canvas.board() {
        box(228f,72f,360f,76f,0x3313538b)
        box(228f,66f,360f,76f,Color.WHITE)
        box(122f,66f,150f,76f,crimson)
        image(logo,80f,63f,38f)
        label(points,142f,47f,17f,89f)
        label(game.score.toString(),142f,78f,29f,91f)
        label(clock,262f,47f,17f,105f,blue)
        label(time,262f,78f,27f,117f,deep)
        gift(342f,66f)
        label(game.collected.toString(),383f,65f,25f,38f,deep)
        box(1126f,63f,210f,54f,0xe0124668.toInt())
        label(pause,1126f,63f,21f,185f)
        if (game.phase == SkiPhase.RUN && (game.tick < 150 || game.speed == 0.0)) {
            box(640f,651f,742f,56f,0xe0124668.toInt())
            label(instructions,640f,651f,24f,696f)
        }
    }

    private fun Canvas.titleScene(finished: Boolean) {
        drawRect(0f,0f,1280f,720f,sky)
        ink.color = 0x99ffffff.toInt()
        repeat(58) { i -> drawCircle((i*347%1280).toFloat(),(i*219%720).toFloat(),2f+i%4,ink) }
        ink.color = snow
        drawOval(-350f,520f,1690f,1050f,ink)
        image(if (finished) result else ready,322f,351f,534f)
        box(886f,369f,606f,414f,0x3313538b,54f)
        box(886f,360f,606f,414f,Color.WHITE,54f)
        box(886f,174f,520f,90f,crimson,45f)
        label(ui[if (finished) "end_game" else "scene_elfski"],886f,169f,48f,463f,Color.WHITE,script)
        if (finished) {
            label(points,737f,267f,22f,217f,blue)
            label(game.score.toString(),737f,319f,47f,217f,deep)
            label(clock,1023f,267f,22f,217f,blue)
            label(time,1023f,319f,47f,217f,deep)
            box(886f,297f,3f,83f,0xffc7e6f7.toInt(),1f)
            end.forEachIndexed { index,text -> button(886f,404f+index*81f,503f,text,game.menu == index) }
        } else {
            gift(825f,289f)
            label("+25",916f,288f,37f,120f,deep)
            label(instructions,886f,365f,24f,543f,blue)
            button(886f,468f,426f,"OK  ·  "+ui["start"],true)
        }
        box(253f,61f,409f,52f,0xd0124668.toInt())
        label("↩   "+ui["back_wrapping"],253f,61f,22f,370f)
    }

    private fun Canvas.pauseMenu() {
        drawColor(0x88103355.toInt())
        box(640f,370f,580f,480f,0x55124570,48f)
        box(640f,360f,580f,480f,Color.WHITE,48f)
        label(ui["pause_label"],640f,182f,48f,475f,blue,script)
        menu.forEachIndexed { index,text -> button(640f,270f+index*83f,493f,text,game.menu == index) }
    }

    override fun onDraw(canvas: Canvas) {
        if (game.tick/60 != lastTime) {
            lastTime = game.tick/60
            time = (lastTime/60).toString().padStart(2,'0')+":"+(lastTime%60).toString().padStart(2,'0')
        }
        canvas.scale(width/1280f,height/720f)
        when (game.phase) {
            SkiPhase.READY -> canvas.titleScene(false)
            SkiPhase.RESULT -> canvas.titleScene(true)
            SkiPhase.PAUSE -> canvas.pauseMenu()
            else -> canvas.board()
        }
    }
}
