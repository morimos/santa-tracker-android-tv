/* Google Santa Tracker Speed Sketch, Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@SuppressLint("ViewConstructor")
internal class SketchView(context: VillageScreen, private val game: SketchGame,
                          private val sound: (String) -> Unit) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xff19191d.toInt()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 9f
    }
    private val path = Path()
    private val rect = RectF()
    private val art = mutableMapOf<String,Bitmap>()
    private val green = 0xff009933.toInt()
    private val yellow = 0xffffd329.toInt()
    private val dark = 0xff382264.toInt()
    private val pink = 0xffed1457.toInt()
    private var running = false
    private var lastTime = 0L
    private var status = ""
    private var speech = ""
    private var lastGuesses: List<SketchMatcher.Guess> = emptyList()

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        listOf("speedsketch-background","elf","speech-bubble","robby","whiteboard","pen","pens",
            "eraser","splashscreen-image","tag-recognized","tag-not-recognized","clear-btn").forEach(::bitmap)
    }

    private fun bitmap(name: String) = art.getOrPut(name) {
        context.assets.open("sketch/$name.png").use { checkNotNull(BitmapFactory.decodeStream(it)) }
    }
    private fun picture(c: Canvas,name: String,x: Float,y: Float,width: Float) {
        val image = bitmap(name)
        rect.set(x,y,x+width,y+width*image.height/image.width)
        c.drawBitmap(image,null,rect,bitmapPaint)
    }

    private fun label(c: Canvas,text: String,x: Float,y: Float,size: Float,max: Float,
                      color: Int = Color.WHITE,font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,max)
        c.drawText(text,x,y-(paint.ascent()+paint.descent())/2,paint)
    }

    private fun box(c: Canvas,x: Float,y: Float,w: Float,h: Float,color: Int,r: Float = 28f) {
        paint.color = color
        c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,paint)
    }

    private fun button(c: Canvas,text: String,x: Float,y: Float,w: Float,selected: Boolean = true) {
        box(c,x,y+9,w,79f,0x39000000)
        if (selected) box(c,x,y,w+12,91f,yellow,42f)
        box(c,x,y,w,79f,if (selected) pink else 0xff006635.toInt(),39f)
        label(c,text,x,y,34f,w-48)
    }

    private fun word(id: String) = ui["speedsketch_item~" + if (id == "santa") "santa claus" else id]
    private fun message(id: String,round: SketchRound) =
        ui["quickdraw-$id"].replace("{{thing}}",word(round.word))

    private fun pauseItems() = listOf(ui["resume"],ui["delete"],ui["restart_game"],
        ui[if (game.muted) "unmute_sound" else "mute_sound"],ui["back_nursery"])

    private fun subtitle() = when (game.score) {
        0 -> ui["quickdraw-timesup-subline-noguess"]
        1 -> ui["quickdraw-timesup-subline-guess-one"]
        else -> ui["quickdraw-timesup-subline-guess"].replace("{{recognized}}",game.score.toString())
    }

    fun refresh(visible: Boolean) {
        running = visible
        if (!visible || !game.ticking) lastTime = 0L
        updateText()
        sound(speech)
        invalidate()
    }

    private fun updateText() {
        speech = when (game.phase) {
            SketchPhase.DRAW -> {
                lastGuesses = game.current.guesses
                val best = lastGuesses.firstOrNull()
                when {
                    best == null -> ""
                    best.distance > 3.2f -> ui["quickdraw-round-no-new-guess"]
                    else -> ui["quickdraw-machine-see"] + " " + word(best.word) + "?"
                }
            }
            SketchPhase.FEEDBACK -> if (game.current.correct) message("machine-know",game.current)
                else ui["quickdraw-round-timesup"]
            else -> ""
        }
        val text = when (game.phase) {
            SketchPhase.INTRO -> ui["quickdraw-splashview-title"] + " · " + ui["sketch_controls"]
            SketchPhase.TASK -> ui["quickdraw-slate"] + " " + word(game.current.word) + " · " + ui["start"]
            SketchPhase.DRAW -> word(game.current.word) + " · " +
                (if (game.drawing) ui["quickdraw-slate"] else ui["sketch_controls"]) + " · " + speech
            SketchPhase.PAUSE -> ui["pause_label"] + " · " + pauseItems()[game.focus]
            SketchPhase.FEEDBACK -> speech
            SketchPhase.RESULTS -> subtitle() + " · " + if (game.focus == SketchGame.ROUNDS)
                ui["playagain"] else word(game.rounds[game.focus].word)
            SketchPhase.DETAIL -> message("rounddetails-title",game.rounds[game.focus])
            SketchPhase.EXIT -> ""
        }
        if (status != text) {
            status = text
            contentDescription = ui["scene_quickdraw"] + " · " + text
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (running && game.ticking) {
            val before = game.phase
            val now = System.nanoTime()
            if (lastTime != 0L) game.advance((now-lastTime)/1e9f)
            if (game.phase != before || game.current.guesses !== lastGuesses) updateText()
            lastTime = if (game.ticking) now else 0L
            sound(speech)
        }
        val scale = min(width/1600f,height/900f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width-scale*1600)/2,(height-scale*900)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1600,900)
        canvas.drawColor(green)
        when (game.phase) {
            SketchPhase.INTRO -> intro(canvas)
            SketchPhase.TASK -> slate(canvas)
            SketchPhase.DRAW, SketchPhase.FEEDBACK, SketchPhase.PAUSE -> {
                board(canvas)
                if (game.phase == SketchPhase.PAUSE) pause(canvas)
            }
            SketchPhase.RESULTS -> results(canvas)
            SketchPhase.DETAIL -> detail(canvas)
            SketchPhase.EXIT -> Unit
        }
        canvas.restore()
        if (running && game.ticking) postInvalidateOnAnimation()
    }

    private fun intro(c: Canvas) {
        picture(c,"splashscreen-image",590f,65f,420f)
        label(c,ui["quickdraw-splashview-title"],800f,462f,68f,1350f,font=script)
        label(c,ui["sketch_local"] + "    ·    4 × 30 s",800f,554f,35f,1320f)
        label(c,ui["sketch_controls"],800f,638f,34f,1360f)
        button(c,"OK   " + ui["play"],800f,764f,398f)
    }

    private fun slate(c: Canvas) {
        c.drawColor(0xff5e35b1.toInt())
        picture(c,"speedsketch-background",0f,0f,1600f)
        box(c,800f,454f,1240f,698f,0x36000000,43f)
        box(c,800f,438f,1240f,698f,0xffe8c31c.toInt(),43f)
        box(c,800f,438f,1196f,654f,green,28f)
        label(c,"${game.index+1} / 4    ·    00:30",800f,193f,40f,900f,yellow)
        label(c,ui["quickdraw-slate"],800f,292f,52f,980f)
        label(c,word(game.current.word),800f,406f,104f,1070f,font=script)
        label(c,ui["sketch_controls"],800f,551f,33f,1100f)
        button(c,"OK   " + ui["quickdraw-newround-button"],800f,663f,440f)
    }

    private fun ink(c: Canvas,round: SketchRound) {
        path.rewind()
        for (line in round.ink) {
            val first = line.first()
            if (line.size == 1) c.drawPoint(first.x,first.y,pen)
            else {
                path.moveTo(first.x,first.y)
                for (i in 1 until line.size) path.lineTo(line[i].x,line[i].y)
            }
        }
        c.drawPath(path,pen)
    }

    private fun board(c: Canvas) {
        picture(c,"speedsketch-background",0f,0f,1600f)
        picture(c,"whiteboard",241f,123f,1015f)
        picture(c,"eraser",1030f,643f,108f)
        picture(c,"pens",48f,717f,73f)
        picture(c,"elf",44f,440f,226f)
        label(c,ui["quickdraw-slate"],147f,619f,24f,154f,yellow)
        label(c,word(game.current.word),147f,664f,31f,166f)
        picture(c,"robby",1260f,409f,290f)
        picture(c,"speech-bubble",1230f,144f,328f)
        bubble(c)
        c.save()
        c.translate(280f,139f)
        ink(c,game.current)
        if (game.phase == SketchPhase.DRAW) {
            val x = game.cursor.x
            val y = game.cursor.y
            paint.color = Color.WHITE
            c.drawCircle(x,y,16f,paint)
            paint.color = if (game.drawing) pink else dark
            c.drawCircle(x,y,13f,paint)
            if (!game.drawing) {
                paint.color = Color.WHITE
                c.drawCircle(x,y,8f,paint)
            }
            picture(c,"pen",x-3f,y-(if (game.drawing) 74 else 97),80f)
        }
        c.restore()
        box(c,217f,70f,280f,64f,dark)
        label(c,ui["level"] + "  ${game.index+1} / 4",217f,70f,32f,235f)
        label(c,word(game.current.word),732f,69f,46f,660f)
        val remaining = ceil(game.remaining).toInt()
        box(c,1402f,70f,230f,66f,if (remaining <= 10) pink else dark)
        label(c,"00:" + remaining.toString().padStart(2,'0'),1402f,70f,41f,186f)
        val hint = if (game.phase == SketchPhase.FEEDBACK) "OK   " + ui["next"] else ui["sketch_controls"]
        box(c,783f,788f,1230f,74f,dark)
        label(c,hint,783f,788f,32f,1160f)
    }

    private fun bubble(c: Canvas) {
        val guess = game.current.guesses.firstOrNull()
        when {
            game.phase == SketchPhase.FEEDBACK -> {
                picture(c,if (game.current.correct) "tag-recognized" else "tag-not-recognized",1357f,155f,54f)
                label(c,speech,1387f,253f,31f,283f,dark)
            }
            guess == null -> label(c,"…",1387f,204f,80f,260f,dark)
            guess.distance > 3.2f -> label(c,speech,1387f,217f,31f,280f,dark)
            else -> {
                label(c,ui["quickdraw-machine-see"],1387f,190f,27f,272f,dark)
                label(c,word(guess.word)+"?",1387f,241f,37f,272f,0xffce4c00.toInt())
            }
        }
    }

    private fun pause(c: Canvas) {
        c.drawColor(0xaa1b1044.toInt())
        box(c,800f,450f,694f,708f,dark,48f)
        label(c,ui["pause_label"],800f,177f,64f,620f,font=script)
        pauseItems().forEachIndexed { index,item ->
            val y = 282f + 106f*index
            button(c,item,800f,y,566f,game.focus == index)
            if (index == 1) picture(c,"clear-btn",562f,y-19,28f)
        }
    }

    private fun card(c: Canvas,round: SketchRound,x: Float,y: Float,w: Float,selected: Boolean) {
        if (selected) box(c,x,y,w+20,w+20,yellow)
        box(c,x,y,w,w,Color.WHITE,19f)
        c.save()
        c.translate(x,y-w*.06f)
        var x0 = SketchGame.WIDTH
        var y0 = SketchGame.HEIGHT
        var x1 = 0f
        var y1 = 0f
        for (line in round.ink) for (p in line) {
            x0 = min(p.x,x0)
            y0 = min(p.y,y0)
            x1 = max(p.x,x1)
            y1 = max(p.y,y1)
        }
        val scale = min(w*.72f/max(80f,x1-x0),w*.54f/max(80f,y1-y0))
        c.scale(scale,scale)
        c.translate(-(x0+x1)/2,-(y0+y1)/2)
        ink(c,round)
        c.restore()
        label(c,word(round.word),x,y+w*.364f,31f,w-34,dark)
        picture(c,if (round.correct) "tag-recognized" else "tag-not-recognized",
            x+w*.35f,y-w*.58f,w*.2f)
    }

    private fun results(c: Canvas) {
        label(c,ui[if (game.score > 0) "quickdraw-timesup-title-guess" else "quickdraw-timesup-title-noguess"],
            800f,131f,77f,1350f,font=script)
        label(c,subtitle(),800f,236f,39f,1340f)
        game.rounds.forEachIndexed { i,round ->
            card(c,round,263f+358*i,461f,308f,game.focus == i)
        }
        label(c,"↑  ← →    OK   " + ui["open"],800f,680f,31f,960f)
        button(c,"OK   " + ui["playagain"],800f,776f,482f,game.focus == SketchGame.ROUNDS)
    }

    private fun example(c: Canvas,id: String,x: Float,y: Float,w: Float) {
        box(c,x,y,w,w,Color.WHITE,19f)
        val name = "drawings/" + id.replace(' ','-')
        val image = bitmap(name)
        val size = w*.65f
        val width = size*image.width/max(image.width,image.height)
        picture(c,name,x-width/2,y-w*.07f-width*image.height/image.width/2,width)
        label(c,word(id),x,y+w*.363f,30f,w-30,dark)
    }

    private fun detail(c: Canvas) {
        val round = game.rounds[game.focus]
        label(c,message("rounddetails-title",round),800f,87f,50f,1360f,font=script)
        card(c,round,382f,386f,396f,false)
        label(c,message("rounddetails-santa-version",round),382f,652f,30f,678f)
        example(c,round.word,382f,766f,161f)
        val others = round.guesses.filter { it.word != round.word }.take(3)
        if (others.isEmpty()) {
            picture(c,"robby",970f,206f,298f)
            label(c,ui["quickdraw-round-no-new-guess"],1116f,690f,37f,696f)
        } else {
            label(c,message(if (round.correct) "rounddetails-also-look" else "rounddetails-look-more",round),
                1100f,219f,34f,795f)
            val spacing = if (others.size == 3) 279f else 342f
            others.forEachIndexed { i,guess ->
                example(c,guess.word,1100f+(i-(others.size-1)*.5f)*spacing,455f,spacing-28)
            }
        }
        box(c,1100f,774f,672f,81f,0xff006635.toInt())
        label(c,"←   ${game.focus+1} / 4   →       OK   " + ui["back"],1100f,774f,33f,610f)
    }
}
