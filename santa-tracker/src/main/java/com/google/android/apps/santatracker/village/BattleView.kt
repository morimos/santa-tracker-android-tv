/* Google Santa Tracker Wrap Battle, Copyright 2016 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.os.SystemClock
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@SuppressLint("ViewConstructor")
internal class BattleView(context: VillageScreen,private val game: BattleGame,
                          private val sound: BattleSound) : View(context) {
    private val ui = context.ui
    private val title = ui["scene_wrap"]
    private val instructions = ui["battle_controls"]
    private val level = ui["level"]
    private val points = ui["points"]
    private val sans = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pixels = Paint(Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()
    private val stage = BattleStage(this)
    private val loading = stage.image("loading.png")
    private val arrows = listOf("left","up","down","right").map { stage.image("arrow-$it.png") }
    private val rainbow = intArrayOf(Color.RED,0xffffa500.toInt(),Color.YELLOW,0xff00a040.toInt(),
        Color.BLUE,0xff4b0082.toInt(),0xffee82ee.toInt())
    private val gradient = LinearGradient(590f,0f,1010f,0f,
        0xff00ffb5.toInt(),0xff2ab4ff.toInt(),Shader.TileMode.CLAMP)
    private val gold = 0xffffce31.toInt()
    private val mint = 0xff36fdd7.toInt()
    private val navy = 0xff132454.toInt()
    private val line = 271f
    private val pauseMenu = arrayOf(ui["resume"],ui["restart_game"],"",ui["back_disco"])
    private val endMenu = arrayOf(ui["playagain"],ui["back_disco"])
    private val menu get() = if (game.phase == BattlePhase.RESULT) endMenu else pauseMenu
    private var running = false
    private var closed = false
    private var frameAt = 0L
    private var described = ""
    private var lastScore = -1
    private var lastBeat = -1

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun describe() {
        pauseMenu[2] = ui[if (game.muted) "unmute_sound" else "mute_sound"]
        val details = when (game.phase) {
            BattlePhase.INTRO -> instructions + " · OK " + ui["start"]
            BattlePhase.PLAY -> "$level ${game.round+1} · $points ${game.score} · ${game.song.bpm} BPM"
            BattlePhase.PAUSE -> ui["pause_label"] + " · " + menu[game.focus]
            BattlePhase.RESULT -> ui[if (game.won) "success" else "end_game"] + " · " +
                "$points ${game.score} · " + menu[game.focus]
            BattlePhase.EXIT -> ""
        }
        if (described != details) {
            described = details
            contentDescription = "$title · $details"
        }
    }

    fun activate(visible: Boolean) {
        running = visible
        if (!visible) game.pause()
        sound.sync(game,running)
        frameAt = SystemClock.uptimeMillis()
        describe()
        invalidate()
    }

    fun close() {
        running = false
        closed = true
        stage.close()
    }

    private fun tick(now: Long) {
        if (game.phase != BattlePhase.PLAY) return
        val round = game.round
        game.advanceTo(sound.clock(game.elapsed+max(0L,now-frameAt)))
        sound.sync(game,running)
        frameAt = if (game.round == round) now else SystemClock.uptimeMillis()
        if (game.phase != BattlePhase.PLAY || game.score != lastScore || lastBeat != game.beat.toInt()) {
            lastScore = game.score
            lastBeat = game.beat.toInt()
            describe()
        }
    }

    fun press(key: BattleKey,down: Boolean,eventTime: Long = SystemClock.uptimeMillis()) {
        if (!running || closed) return
        val previous = game.phase
        val now = SystemClock.uptimeMillis()
        tick(now)
        if (game.phase == previous) game.key(key,down,game.elapsed-(now-eventTime))
        sound.sync(game,true)
        if (previous != game.phase) frameAt = SystemClock.uptimeMillis()
        describe()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        if (closed) return
        val now = SystemClock.uptimeMillis()
        if (running) tick(now)
        val scale = min(this@BattleView.width/1600f,this@BattleView.height/900f)
        drawColor(Color.BLACK)
        save()
        translate((this@BattleView.width-1600*scale)/2,(this@BattleView.height-900*scale)/2)
        scale(scale,scale)
        clipRect(0,0,1600,900)
        val intro = game.phase == BattlePhase.INTRO
        val beat = if (intro) (now%24000)/600.0 else game.beat
        stage.draw(this,game,beat)
        drawRect(535f,0f,1065f,900f,fill(if (game.mega) Color.WHITE else Color.BLACK))
        if (intro) opening() else track()
        panel(800f,829f,1240f,66f,0xf0132454.toInt())
        label(instructions,800f,829f,30f,1170f)
        if (game.phase == BattlePhase.PAUSE || game.phase == BattlePhase.RESULT) overlay()
        restore()
        if (running && (game.phase == BattlePhase.PLAY || intro)) postInvalidateOnAnimation()
    }

    private fun fill(color: Int): Paint {
        paint.style = Paint.Style.FILL
        paint.color = color
        return paint
    }

    private fun Canvas.label(text: String,x: Float,y: Float,size: Float,maxWidth: Float,
                             color: Int = Color.WHITE,font: Typeface = sans) {
        fill(color)
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,maxWidth)
        drawText(text,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }

    private fun Canvas.panel(x: Float,y: Float,w: Float,h: Float,color: Int,r: Float=h/2) {
        drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,fill(color))
    }

    private fun Canvas.button(text: String,y: Float,selected: Boolean) {
        if (selected) panel(800f,y,410f,86f,gold)
        panel(800f,y,398f,74f,if (selected) 0xffc90c46.toInt() else 0xff355287.toInt())
        label(text,800f,y,32f,361f)
    }

    private fun Canvas.opening() {
        label(title,800f,143f,62f,472f,font=script)
        rect.set(574f,236f,1026f,580f)
        drawBitmap(loading,null,rect,pixels)
        button("OK   " + ui["start"],684f,true)
    }

    private fun Canvas.overlay() {
        drawColor(0x9a091429.toInt())
        val pause = game.phase == BattlePhase.PAUSE
        val header = ui[if (pause) "pause_label" else if (game.won) "success" else "end_game"]
        panel(800f,450f,612f,if (pause) 612f else 432f,navy,48f)
        val top = if (pause) 230f else 316f
        label(header,800f,top,70f,558f,font=script)
        label("$points ${game.score}   ·   $level ${game.round+1} / 4",800f,top+81,32f,540f,gold)
        menu.forEachIndexed { index,item -> button(item,top+161+index*92,index == game.focus) }
    }

    private fun Canvas.track() {
        val tone = if (game.mega) navy else Color.WHITE
        val inactive = if (game.mega) 0xffc9d6e5.toInt() else 0xff484848.toInt()
        val progress = (game.beat/game.song.beats).coerceIn(0.0,1.0).toFloat()
        panel(286f,104f,382f,95f,navy,29f)
        label("$level  ${game.round+1} / 4",286f,92f,33f,340f)
        panel(286f,125f,312f,9f,0xff40547c.toInt())
        if (progress > .001f) panel(130f+156f*progress,125f,312f*progress,9f,mint)
        panel(1314f,104f,346f,95f,navy,29f)
        label(if (game.mega) "×2    ${game.song.bpm} BPM" else "${game.song.bpm} BPM",
            1314f,91f,32f,320f,if (game.mega) gold else Color.WHITE)
        for (i in 0..5) drawCircle(1234f+32*i,126f,8f,fill(
            if (i < game.misses) 0xffff4274.toInt() else 0xff49638b.toInt()))
        panel(800f,67f,434f,23f,inactive)
        val charge = 424f*game.charge.toFloat()
        if (charge > 0) {
            paint.shader = gradient
            panel(588f+charge/2,67f,charge,15f,Color.WHITE)
            paint.shader = null
        }
        label(game.score.toString(),800f,141f,76f,384f,tone,script)
        if (game.elapsed-game.comboAt < 500) {
            label(ui["wrapbattle_combo"],800f,205f,25f,460f,if (game.mega) navy else mint)
        }
        save()
        clipRect(536f,218f,1064f,900f)
        drawRect(536f,line-3,1064f,line+3,fill(inactive))
        val notes = game.song.notes
        for (i in notes.indices.reversed()) {
            val n = notes[i]
            val y = line+((n.beat-game.beat)*150).toFloat()
            if (y > 944f) continue
            if (y+n.duration*150 < 176f) break
            drawNote(i,n,y)
        }
        for (lane in 0..3) {
            val active = game.keys and (1 shl lane) != 0
            fill(if (active) gold else if (game.mega) navy else mint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = if (active) 8f else 4f
            drawCircle(laneX(lane),line,42f,paint)
        }
        restore()
        val hit = game.feedback
        if (hit != null && game.elapsed-game.feedbackAt < 370) {
            panel(1314f,690f,352f,98f,0xed132454.toInt(),28f)
            label(ui[hit.label],1314f,686f,56f,313f,
                if (hit == BattleHit.MISS) 0xffff7897.toInt() else gold,script)
        }
        if (game.changing) {
            panel(800f,479f,454f,142f,navy,26f)
            label(if (game.round < 3) "$level  ${game.round+2}" else ui["success"],
                800f,479f,55f,421f,gold,script)
        }
    }

    private fun laneX(lane: Int) = 629f+114f*lane

    private fun Canvas.drawNote(index: Int,n: BattleNote,y: Float) {
        val caught = game.status(index) == 1
        val first = Integer.numberOfTrailingZeros(n.mask)
        val last = 31-Integer.numberOfLeadingZeros(n.mask)
        val x1 = laneX(first)
        val x2 = laneX(last)
        if (n.pair) drawRect(x1,y-6,x2,y+6,fill(gold))
        for (lane in first..last) {
            if (n.mask and (1 shl lane) == 0) continue
            val x = laneX(lane)
            var remaining = (n.duration*150).toFloat()
            var j = 0
            while (remaining > 0) {
                val color = if (caught && y+remaining <= line+44) rainbow[j%7] else 0xff484848.toInt()
                drawCircle(x,y+remaining,39f,fill(color))
                remaining -= 25
                j++
            }
            drawCircle(x,y,40f,fill(if (caught) 0xffeeeeee.toInt() else 0xff333333.toInt()))
            rect.set(x-23,y-23,x+23,y+23)
            drawBitmap(arrows[lane],null,rect,pixels)
        }
        if (n.pair) {
            val center = (x1+x2)/2
            panel(center,y,55f,40f,gold)
            label("OK",center,y,24f,49f,navy)
        }
    }
}
