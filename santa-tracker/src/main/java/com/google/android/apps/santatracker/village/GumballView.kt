/* Google Santa Tracker Gumball, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2019, 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.graphics.*
import android.view.Choreographer
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@android.annotation.SuppressLint("ViewConstructor")
internal class GumballView(
    context: VillageScreen, private val game: GumballGame, private val audio: () -> Unit
) : View(context), Choreographer.FrameCallback {
    private val ui = context.ui
    private val scene = GumballArt(context)
    private val clock = Choreographer.getInstance()
    private var running = false
    private var last = 0L
    private var fraction = 0L
    private val script = resources.getFont(R.font.lobster)
    private val regular = resources.getFont(R.font.sans)
    private val bold = Typeface.create(regular,700,false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textLocale = ui.locale
        typeface = script
        textSize = 39f
    }
    private val title = ui["scene_gumball"]
    // Preserve the original badge for short titles. Reserve the left circle for Pause.
    private val titleWidth = paint.measureText(title).coerceIn(220f, 520f)
    private val badgeWidth = 113f + titleWidth
    private val tutorial = ui["hint_gum"]
    private val leave = ui["back_lab"]
    private val menu = arrayOf(ui["resume"],ui["restart"],ui["unmute_sound"],leave)
    private val result = arrayOf(ui["again"],leave)
    private var seconds = -1
    private var timeText = ""
    private var score = -1
    private var points = ""
    private var level = -1
    private var levelText = ""
    private var balls = -1
    private var ballText = ""

    fun refresh(visible: Boolean) {
        val play = visible && game.mode == GumMode.PLAY
        if (play != running) {
            running = play
            if (running) {
                last = 0
                clock.postFrameCallback(this)
            } else clock.removeFrameCallback(this)
        }
        menu[2] = if (game.muted) ui["unmute_sound"] else ui["mute_sound"]
        contentDescription = when (game.mode) {
            GumMode.PLAY -> ui("gum_desc",game.level)
            GumMode.PAUSED -> ui["pause_label"]+" · "+menu[game.choice]
            GumMode.OVER -> ui["end_game"]+" · "+ui("rail_score",game.score)+" · "+result[game.choice]
        }
        invalidate()
    }

    override fun doFrame(time: Long) {
        if (!running) return
        if (last != 0L) fraction += (time-last).coerceIn(0L,1_000_000_000L)*GUM_HZ
        last = time
        while (fraction >= 1_000_000_000L && game.mode == GumMode.PLAY) {
            fraction -= 1_000_000_000L
            game.tick()
        }
        audio()
        if (game.mode != GumMode.PLAY) {
            fraction = 0
            refresh(true)
        } else {
            if (level != game.level) refresh(true)
            invalidate()
            clock.postFrameCallback(this)
        }
    }

    override fun onDetachedFromWindow() {
        refresh(false)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        val scale = width/1600f
        canvas.scale(scale,scale)
        scene.draw(canvas,game)
        if (game.transition > 0) transition(canvas)
        hud(canvas)
        if (game.mode != GumMode.PLAY) panel(canvas)
        canvas.restore()
    }

    private fun box(c: Canvas,x: Float,y: Float,w: Float,h: Float,r: Float,color: Long) {
        paint.color = color.toInt()
        c.drawRoundRect(x,y,x+w,y+h,r,r,paint)
    }

    private fun text(c: Canvas,value: String,x: Float,y: Float,size: Float,
                     font: Typeface = bold,color: Int = Color.WHITE,limit: Float = 450f) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(value,limit)
        c.drawText(value,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }

    private fun hud(c: Canvas) {
        if (seconds != game.seconds) {
            seconds = game.seconds
            timeText = (seconds/60).toString()+":"+if (seconds%60 < 10) "0"+seconds%60 else seconds%60
        }
        if (score != game.score) { score = game.score; points = score.toString() }
        if (level != game.level) {
            level = game.level
            levelText = level.toString()+" / "+game.levels.size
            balls = -1
        }
        val count = game.collected
        if (balls != count) {
            balls = count
            ballText = ui["candy"]+"   "+balls+" / "+game.world.balls.size
        }
        // Keep the Web badge colours, with all three values visible at TV distance.
        box(c,1141f,48f,384f,81f,15f,0x3a000000)
        box(c,1135f,40f,384f,81f,15f,0xff6f00ff)
        if (seconds <= 10 && game.remaining % GUM_HZ < GUM_HZ/2)
            box(c,1135f,40f,128f,81f,15f,0xffe62737)
        for (i in 1..2) box(c,1135f+i*128,50f,2f,60f,1f,0x44000000)
        text(c,timeText,1199f,67f,33f)
        text(c,points,1327f,67f,33f)
        text(c,levelText,1455f,67f,30f)
        text(c,ui["time"].uppercase(ui.locale),1199f,101f,17f,limit=113f)
        text(c,ui["points"].uppercase(ui.locale),1327f,101f,17f,limit=113f)
        text(c,ui["level"].uppercase(ui.locale),1455f,101f,17f,limit=113f)

        box(c,82f,48f,badgeWidth,76f,38f,0x44000000)
        box(c,78f,40f,badgeWidth,76f,38f,0xff532e5e)
        box(c,78f,40f,76f,76f,38f,0xfffb3341)
        for (x in 0..1) box(c,102f+x*18,61f,10f,34f,3f,0xffffffff)
        text(c,title,166f + titleWidth / 2,76f,39f,script,limit=titleWidth)

        if (game.mode == GumMode.PLAY) {
            if (game.showHelp) {
                box(c,247f,793f,1106f,68f,34f,0xf1382544)
                text(c,"←   →",335f,826f,31f,bold,0xffffdb50.toInt())
                text(c,tutorial,755f,826f,26f,limit=706f)
                text(c,ui["pause_hint"],1241f,826f,25f,limit=198f)
            } else {
                box(c,400f,791f,800f,66f,33f,0xed392741)
                text(c,ballText,544f,824f,25f,limit=254f)
                text(c,"←",732f,823f,36f,bold,if (game.direction < 0) 0xffffdc37.toInt() else Color.WHITE)
                text(c,ui["tilt"],823f,824f,24f,limit=147f)
                text(c,"→",913f,823f,36f,bold,if (game.direction > 0) 0xffffdc37.toInt() else Color.WHITE)
                text(c,ui["pause_hint"],1082f,824f,24f,limit=147f)
            }
        }
    }

    private fun transition(c: Canvas) {
        val frame = game.transition
        val t = (if (frame < 75) frame/30f else (105-frame)/30f).coerceAtMost(1f)
        val hole = 1600f*(1-t)*(1-t)
        paint.color = 0xffea4437.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1600f-hole
        c.drawCircle(800f,450f,(1600f+hole)*.5f,paint)
        paint.style = Paint.Style.FILL
        val scale = ((frame-15)/30f).coerceIn(0f,1f)
        if (frame in 16..86) {
            val opacity = ((87-frame)*255/12).coerceAtMost(255)
            text(c,game.transitionLevel.toString(),800f,443f,161f*scale*(2-scale),script,Color.argb(opacity,255,255,255))
        }
    }

    private fun panel(c: Canvas) {
        val over = game.mode == GumMode.OVER
        c.drawColor(0xa41f0c32.toInt())
        box(c,304f,187f,992f,559f,50f,0xff351653)
        box(c,304f,174f,992f,559f,50f,0xff6131b2)
        val heading = if (!over) ui["pause_label"] else if (game.complete) ui["success"] else ui["time_up"]
        text(c,heading,561f,275f,if (over) 53f else 73f,script)
        text(c,ui("level_score",level,points),561f,355f,27f)
        scene.overlay(c,over)
        val choices = if (over) result else menu
        val top = if (over) 349f else 245f
        for (i in choices.indices) {
            val y = top + i*101f
            val focus = i == game.choice
            box(c,816f,y+7,410f,78f,39f,0xff33115a)
            if (focus) box(c,810f,y-6,422f,90f,45f,0xffffde49)
            box(c,816f,y,410f,78f,39f,if (focus) 0xffd60050 else 0xff42217f)
            text(c,choices[i],1021f,y+39f,28f,limit=380f)
        }
        text(c,if (over) ui["gum_end"]
            else ui["gum_back"],800f,685f,23f,regular,limit=913f)
    }
}
