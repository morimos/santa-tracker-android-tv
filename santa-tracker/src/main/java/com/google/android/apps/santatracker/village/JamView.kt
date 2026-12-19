/* Google Santa Tracker Jam Band, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@SuppressLint("ViewConstructor")
internal class JamView(context: VillageScreen, private val game: JamGame) : View(context) {
    private val ui = context.ui
    private val art = JamArt(resources.assets)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val sans = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val menu = arrayOf(ui["resume"],ui["reset"],ui["unmute_sound"],ui["back_disco"])
    private val yellow = 0xffffce38.toInt()
    private val navy = 0xff17214e.toInt()
    private val backdrop = 0xff0c0a60.toInt()
    private val title = ui["scene_jamband"]
    private val help = ui["jam_controls"]
    private val slots = floatArrayOf(466f,693f,917f,1137f,1364f,859f)
    private val feet = floatArrayOf(490f,420f,340f,420f,490f,635f)
    private val pads = arrayOf("stage-green","stage-blue","stage-green","stage-blue","stage-green","stage-red")
    private val lit = pads.map { it+"--on" }
    private val ceilingX = floatArrayOf(-238.5f,168.5f,611.5f,977.5f)
    private val floorX = floatArrayOf(115.5f,442.5f,1084.5f,1449.5f)
    private val count get() = game.band.notes.size
    private val circles = arrayOf(
        floatArrayOf(167f,139f,100f,229f,12f,6f),
        floatArrayOf(34f,113f,207f,100f,100f,4.14f),
        floatArrayOf(534f,24f,83f,100f,100f,1.6f),
        floatArrayOf(834f,124f,187f,100f,100f,3.74f),
        floatArrayOf(724f,254f,90f,100f,100f,1.8f),
        floatArrayOf(621f,126f,150f,100f,100f,3f))
    private var running = false
    private var elapsed = 0L
    var clockStart = 0L
        private set
    private var seconds = 0f
    private var tick = 0L
    private var sound = ""
    private var status = ""
    private var hint = ""
    private var drawerHint = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun nanos() = if (running) System.nanoTime()-clockStart else elapsed
    fun frame() = nanos()*JAM_RATE/1_000_000_000L

    fun refresh(visible: Boolean) {
        val active = visible && game.phase == JamPhase.STAGE
        if (active && !running) clockStart = System.nanoTime()-elapsed
        if (!active && running) elapsed = nanos()
        running = active
        sound = ui[if (game.muted) "sound_off" else "sound_on"]
        menu[2] = ui[if (game.muted) "unmute_sound" else "mute_sound"]
        status = "$count / 6"
        val toDrawer = ui[if (game.band.find(game.held) == null) "cancel" else "delete"]
        val where = when {
            game.carrying -> if (game.onTray) toDrawer else ui["place"]
            !game.onTray -> if (game.selected < 0) ui["select"] else ui["pick"]
            game.tray == JAM_SHUFFLE -> ui["tr_shuffle"]
            game.tray == JAM_SOUND -> menu[2]
            else -> ui["pick"]
        }
        hint = "OK   $where"
        drawerHint = "OK   $toDrawer"
        val selection = if (game.phase == JamPhase.PAUSE) ui["pause_label"] + " · " + menu[game.menu]
            else if (game.onTray) "$hint · " + (game.tray+1) else
                ui["position"] + " " + (game.focus+1) + " · " + hint
        contentDescription = "$title · $status · $selection · $sound"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val ns = nanos()
        seconds = (ns / 1e9).toFloat()
        tick = ns*30/1_000_000_000L
        val scale = min(width/1800f,height/1012.5f)
        canvas.drawColor(navy)
        canvas.save()
        canvas.translate((width-scale*1800)/2,(height-scale*1012.5f)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0f,0f,1800f,1012.5f)
        backdrop(canvas)
        lights(canvas)
        stage(canvas,ns*JAM_RATE/1_000_000_000L)
        tray(canvas)
        if (game.phase == JamPhase.PAUSE) pause(canvas)
        canvas.restore()
        if (running) postInvalidateOnAnimation()
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, limit: Float,
                      color: Int = Color.WHITE, font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,limit)
        c.drawText(text,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }

    private fun box(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = 28f) {
        paint.color = color
        c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,paint)
    }

    private fun backdrop(c: Canvas) {
        c.drawColor(0xff0a0048.toInt())
        for (i in -1..1) art.image(c,"background-mountains",100.5f+i*1599,107f,1599f,373f)
        paint.color = 0xffcff3f9.toInt()
        c.drawRect(0f,480f,1800f,540f,paint)
        art.image(c,"background-trees",52.2f,-1.6f,1695.6f,564.6f)
        paint.color = 0xff555555.toInt()
        c.drawRect(0f,540f,1800f,703f,paint)
        paint.color = 0xff424242.toInt()
        c.drawRect(0f,703f,1800f,873f,paint)
        c.save()
        c.translate(314f,37.2f)
        c.clipRect(0f,0f,1196f,540f)
        c.drawColor(backdrop)
        paint.color = 0x4dffffff
        for (circle in circles) {
            val t = (seconds/circle[5])%1f
            val progress = 1f-kotlin.math.abs(t*2f-1f)
            c.save()
            c.translate(circle[0]+progress*.16f*circle[2],circle[1]-progress*.24f*circle[2])
            c.rotate(360f*t,circle[3],circle[4])
            c.drawCircle(circle[2],circle[2],circle[2],paint)
            c.restore()
        }
        c.restore()
        art.image(c,"stage",95.75f,10.55f,1608.5f,938.9f)
    }

    private fun flash(reverse: Boolean): Int {
        val pulse = cos(seconds*2*PI)
        return (127.5 + (if (reverse) -pulse else pulse)*127.5).toInt()
    }

    private fun jump(period: Float): Float {
        val t = seconds%period / period
        return if (t >= .8f) 0f else -15f*sin(t*PI/.8).toFloat()
    }

    private fun lights(c: Canvas) {
        for (i in 0..3) {
            val x = floorX[i]
            val red = i%2 == 1
            art.image(c,"floorBracket",x+114.5f,684f,11f,31.8f)
            c.save()
            if (count > 3) c.rotate((30*cos(seconds*2*PI/3)).toFloat() * if (i<2) 1f else -1f,x+120,690.9f)
            art.image(c,"floor",x,59f,240f,642f)
            if (count > 2) {
                val beam = if (count < 5) "floor-light" else if (red) "floor-light--red" else "floor-light--green"
                art.image(c,beam,x,59f,240f,642f)
            }
            c.restore()
        }
        for (i in 0..3) {
            val x = ceilingX[i]
            val green = i%2 == 1
            art.image(c,"ceiling",x,15f,1053f,591f)
            if (count > 0) {
                val beam = if (count < 6) "ceiling-light" else if (green) "ceiling-light--green" else "ceiling-light--red"
                art.image(c,beam,x,15f,1053f,591f,if (count < 6) 255 else flash(!green))
            }
        }
        art.image(c,"crowd1",0f,620f+jump(.6f),1800f,461.3f)
        art.image(c,"crowd2",0f,620f+jump(.65f),1800f,461.3f)
    }

    private fun stage(c: Canvas, frame: Long) {
        for (i in slots.indices) {
            val special = i == JAM_FRONT
            val x = slots[i]
            val y = feet[i]
            val w = if (special) 347f else 171f
            val focus = game.focus == i
            val note = game.band.at(i)
            val moving = game.carrying && focus
            if (focus) {
                box(c,x,y-128f,w+48f,295f,0x55202754)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 6f
                box(c,x,y-128f,w+48f,295f,yellow)
                paint.style = Paint.Style.FILL
            }
            if (note != null) {
                val mode = if (frame < note.start) 0 else jamPattern[i]+1
                val held = game.held == note.player
                art.player(c,note.player,x,y,mode,tick,alpha=if (moving || held) 70 else 255)
            } else if (!moving && (game.carrying || count == 0 || focus)) {
                art.image(c,"stage-arrow",x-49f,y-210f-15f*(1+cos(seconds*2*PI)).toFloat(),98f,204f)
            }
            if (moving) art.player(c,game.held,x,y-10,0,tick,.92f)
            art.image(c,pads[i],x-w/2,y-28f,w,28f)
            art.image(c,lit[i],x-w/2,y-28f,w,28f,flash(jamPattern[i]==0))
        }
        box(c,220f,87f,358f,70f,0xe0121a47.toInt())
        label(c,title,220f,84f,38f,317f,font=script)
        box(c,1595f,87f,308f,70f,0xe0121a47.toInt())
        label(c,status,1500f,87f,29f,87f)
        label(c,sound,1648f,87f,27f,168f,if (game.muted) yellow else Color.WHITE)
    }

    private fun tray(c: Canvas) {
        paint.color = 0xff374289.toInt()
        c.drawRect(0f,755f,1800f,1013f,paint)
        for (index in 0..11) {
            val x = 119f+142f*index
            val active = game.onTray && !game.carrying && game.tray == index
            val id = jamOrder.getOrNull(index)
            val onStage = id != null && game.band.find(id) != null
            val color = when {
                active -> 0xff1668bd.toInt()
                onStage -> 0xff253172.toInt()
                else -> 0xff3e50a5.toInt()
            }
            if (active) box(c,x,850f,139f,176f,yellow,19f)
            box(c,x,850f,129f,166f,color,15f)
            if (id != null) {
                art.player(c,id,x,920f,-1,tick,if (active) .55f else .50f,if (onStage && !active) 90 else 255)
                if (onStage) {
                    paint.color = yellow
                    c.drawCircle(x+43f,788f,17f,paint)
                    label(c,(game.band.find(id)!!.slot+1).toString(),x+43f,788f,23f,28f,navy)
                }
            } else {
                if (index == JAM_SHUFFLE) art.image(c,"random",x-29f,796f,58f,58f)
                else label(c,if (game.muted) "♪ ×" else "♫",x,819f,52f,95f,yellow)
                label(c,if (index == JAM_SOUND) sound else ui["tr_shuffle"],x,882f,24f,119f)
            }
        }
        if (game.carrying && game.onTray) {
            box(c,900f,850f,555f,120f,yellow)
            label(c,drawerHint,900f,850f,37f,510f,navy)
        }
        box(c,900f,969f,1800f,66f,navy,0f)
        label(c,hint,251f,964f,29f,400f,yellow)
        label(c,help,1105f,964f,28f,1220f)
    }

    private fun pause(c: Canvas) {
        c.drawColor(0xa610183d.toInt())
        box(c,900f,506f,760f,582f,Color.WHITE,48f)
        label(c,ui["pause_label"],900f,291f,65f,650f,0xff245899.toInt(),script)
        for (i in menu.indices) {
            val y = 410f+96f*i
            box(c,900f,y,650f,81f,if (i == game.menu) yellow else 0xffe6f4ff.toInt(),40f)
            label(c,menu[i],900f,y,35f,580f,navy)
        }
    }
}
