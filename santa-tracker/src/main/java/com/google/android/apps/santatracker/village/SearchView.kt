/* Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Apache-2.0. Native TV adaptation of Santa Search. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.graphics.*
import android.os.SystemClock
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@android.annotation.SuppressLint("ViewConstructor") // Created by SearchActivity with its retained game.
internal class SearchView(context: SearchActivity, private val game: SearchGame) : View(context) {
    private val ui = context.ui
    private val art = SearchArt(resources.assets)
    private var picture: SearchPicture? = null
    private val sans = resources.getFont(R.font.sans)
    private val script = resources.getFont(R.font.lobster)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private val circle = Path()
    private val sky = 0xff44b3e6.toInt()
    private val lake = 0xff087eae.toInt()
    private val navy = 0xff113756.toInt()
    private val green = 0xff00904a.toInt()
    private val grass = 0xff2baf4c.toInt()
    private val lime = 0xff93d629.toInt()
    private val gold = 0xffffdc34.toInt()
    private val red = 0xfff03846.toInt()
    private val white = Color.WHITE
    private val mapNames = listOf("museum","lab","mountains","beach").map { ui["santasearch_level_$it"] }
    private val names = SearchMap.people.map { ui["santasearch_character_"+it.replace('-','_')] }
    private val held = mutableSetOf<SearchInput>()
    private var heldSince = 0L
    private var previous = 0L
    private var entered = 0L
    private var hitAt = -5000L
    private var missedAt = -5000L
    private var fromX = game.cx
    private var fromY = game.cy
    private var fromZoom = game.zoom.toFloat()
    private var camX = fromX
    private var camY = fromY
    private var camZoom = fromZoom
    private var tweenStart = 0L
    private var tweenLength = 0L
    private var animate = false
    var active = false
        set(value) {
            field = value
            if (!value) release()
            previous = 0
            invalidate()
        }
    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        update(if (game.mode == SearchMode.CHOOSE) SearchEffect.CLOSE else SearchEffect.OPEN)
    }
    fun hold(key: SearchInput) {
        if (held.isEmpty()) heldSince = SystemClock.uptimeMillis()
        held.add(key)
        invalidate()
    }
    fun release(key: SearchInput? = null) {
        if (key == null) held.clear() else held.remove(key)
    }
    fun close() {
        picture?.close()
        picture = null
    }
    fun update(effect: SearchEffect) {
        val now = SystemClock.uptimeMillis()
        when (effect) {
            SearchEffect.OPEN -> {
                close()
                picture = SearchPicture(resources.assets,game) { postInvalidateOnAnimation() }
                entered = now
                hitAt = -5000L
                missedAt = -5000L
                tweenLength = 0
            }
            SearchEffect.CLOSE -> { close(); entered = now }
            SearchEffect.FOUND -> { hitAt = now; missedAt = -5000L }
            SearchEffect.MISS -> missedAt = now
            SearchEffect.HINT, SearchEffect.ZOOM -> {
                fromX = camX
                fromY = camY
                fromZoom = camZoom
                tweenStart = now
                tweenLength = if (effect == SearchEffect.HINT) 600L else 300L
            }
            else -> if (game.mode == SearchMode.CHOOSE) entered = now
                else if (game.mode == SearchMode.FIND) tweenLength = 0
        }
        val state = when (game.mode) {
            SearchMode.CHOOSE -> ui["search_maps"]
            SearchMode.FIND -> names[game.focused] + " · " + game.zoom + "× · " + ui["search_controls"]
            SearchMode.TOOLS -> ui["tools"] + " · " + actionLabel(game.action)
            SearchMode.RESULT -> ui["success"] + " · " + resultLabel(game.result)
        }
        contentDescription = ui["scene_santasearch"] + " · " + mapNames[game.choice] + " · " + state +
            if (game.mode == SearchMode.CHOOSE) "" else " · " + game.score + "/6"
        invalidate()
    }
    private fun progress(now: Long, since: Long, length: Long): Float {
        val t = ((now-since).toFloat()/length).coerceIn(0f,1f)
        if (t < 1f) animate = true
        return t*t*(3-2*t)
    }
    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (previous == 0L) 0f else (now-previous).coerceIn(0L,50L)/1000f
        previous = now
        animate = false
        if (active && held.isNotEmpty()) {
            if (now-heldSince > 150) {
                val speed = min(650f,190f + (now-heldSince-150)*.68f)
                val step = dt*speed/(if (held.size == 2) 1.414f else 1f)
                game.move(held.sumOf { it.dx }*step,held.sumOf { it.dy }*step)
            }
            animate = true
        }
        val scale = min(width/1600f,height/900f)
        canvas.save()
        canvas.translate((width-1600*scale)/2,(height-900*scale)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1600,900)
        if (game.mode == SearchMode.CHOOSE) choose(canvas,now) else search(canvas,now)
        canvas.restore()
        if (active && animate) postInvalidateOnAnimation()
    }

    private fun panel(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = 24f) {
        p.color = color
        rect.set(x-w/2,y-h/2,x+w/2,y+h/2)
        c.drawRoundRect(rect,r,r,p)
    }
    private fun label(c: Canvas, text: String, x: Float, y: Float, maxWidth: Float,
                      size: Float, color: Int = white, fancy: Boolean = false) {
        p.typeface = if (fancy) script else sans
        p.color = color
        p.textSize = size
        p.fitLabel(text,maxWidth)
        val baseline = y-(p.descent()+p.ascent())/2
        if (fancy) {
            p.color = 0x38002756
            c.drawText(text,x+2,baseline+4,p)
            p.color = color
        }
        c.drawText(text,x,baseline,p)
    }
    private fun disc(c: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        p.color = color
        c.drawCircle(x,y,radius,p)
    }
    private fun choose(c: Canvas, now: Long) {
        c.drawColor(sky)
        val t = progress(now,entered,390)
        art.draw(c,"title-background",800f,271f,1100f,685f,187)
        c.save()
        c.translate(800f,157f)
        c.skew(0f,-.062f)
        label(c,ui["santasearch_search_for_santa"],0f,0f,1290f,104f,fancy=true)
        c.restore()
        for (i in SearchMap.maps.indices) {
            val x = 251f+i*366
            val y = 459f
            val focus = game.choice == i
            val r = if (focus) 155f+10*t else 145f
            disc(c,x,y+11,r+6,lake)
            disc(c,x,y,r+6,if (focus) gold else white)
            art.draw(c,SearchMap.maps[i],x,y,r*2,r*2)
            if (focus) {
                circle.reset()
                circle.addCircle(x,y,r,Path.Direction.CW)
                c.save()
                c.clipPath(circle)
                disc(c,x,y,r,0x33193359)
                art.draw(c,"cover-characters-left",x-r*(1.9f-t),y+53f,148f,175f)
                art.draw(c,"cover-characters-right",x+r*(1.9f-t),y+90f,232f,187f)
                art.draw(c,"cover-santa",x,y+260-145*t,176f,253f)
                label(c,ui["santasearch_level_select"],x,y-83f,210f,54f,fancy=true)
                c.restore()
                art.draw(c,"cover-magnifying-glass",x-93f,y+123f,147f,147f,(255*t).toInt())
            }
            if (focus) panel(c,x,699f,330f,74f,lake,37f)
            label(c,mapNames[i],x,699f,311f,36f,if (focus) gold else white)
        }
        label(c,"← →   "+ui["select"]+"       OK   "+ui["santasearch_level_select"]+
            "       "+ui["back"]+"   "+ui.destination("greenhouse"),800f,828f,1430f,31f)
    }
    private fun search(c: Canvas, now: Long) {
        val t = if (tweenLength == 0L) 1f else progress(now,tweenStart,tweenLength)
        camX = fromX+(game.cx-fromX)*t
        camY = fromY+(game.cy-fromY)*t
        camZoom = fromZoom+(game.zoom-fromZoom)*t
        // Prevent blank edges when both zoom and center move toward a corner.
        val hw = SearchGame.WIDTH/(2*camZoom)
        val hh = SearchGame.HEIGHT/(2*camZoom)
        camX = camX.coerceIn(hw,SearchGame.WIDTH-hw)
        camY = camY.coerceIn(hh,SearchGame.HEIGHT-hh)
        val hit = progress(now,hitAt,1000)
        c.drawColor(navy)
        // The clock is stopped in Tools and while the window has lost focus.
        if (active && game.mode != SearchMode.TOOLS) picture?.draw(c,camX,camY,camZoom,hit)
        if (game.mode == SearchMode.FIND) {
            val miss = progress(now,missedAt,420)
            val x = 800f+(game.x-camX)*camZoom*SearchGame.SCALE
            val y = 405f+(game.y-camY)*camZoom*SearchGame.SCALE
            val color = when { miss < 1 -> red; hit < 1 -> gold; else -> white }
            val r = 30f+if (miss < 1) (1-miss)*12 else (1-hit)*10
            p.strokeCap = Paint.Cap.ROUND
            for (i in 0..1) {
                p.color = if (i == 0) navy else color
                p.strokeWidth = if (i == 0) 17f else 9f
                c.drawLine(x-r*.7f,y+r*.7f,x-r*1.35f,y+r*1.35f,p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = if (i == 0) 9f else 4f
                c.drawCircle(x,y,r,p)
                p.style = Paint.Style.FILL
            }
            disc(c,x,y,5f,navy)
            disc(c,x,y,2.7f,color)
            if (now-entered < 4100) {
                val gy = if (y < 160) 744f else 69f
                panel(c,800f,gy,1330f,67f,0xdf123852.toInt(),35f)
                label(c,ui["search_controls"]+"      ·      "+ui["search_zoom"],800f,gy,1280f,29f)
                if (!animate) postInvalidateDelayed(4101-(now-entered))
            }
        }
        panel(c,800f,855f,1600f,90f,green,0f)
        label(c,game.score.toString()+"/6",112f,850f,105f,37f)
        label(c,game.zoom.toString()+"×",1486f,850f,102f,37f)
        for ((i,person) in SearchMap.people.withIndex()) {
            val x = 300f+i*200
            val found = game.found(i)
            val focused = i == game.focused && !found
            panel(c,x,855f,197f,90f,if (focused) lime else grass,0f)
            val size = if (focused) 138f else 99f
            art.draw(c,if (found) "$person-shadow" else person,x,886-size/2,size,size)
            if (found) art.draw(c,"check",x-51,854f,37f,38f)
        }
        if (game.mode == SearchMode.TOOLS) tools(c)
        else if (game.mode == SearchMode.RESULT) result(c)
    }
    private fun actionLabel(action: SearchAction): String = when (action) {
        SearchAction.RESUME -> ui["resume"]
        SearchAction.ZOOM -> "◀    "+ui["box_zoom"]+"   "+game.zoom+"×    ▶"
        SearchAction.HINT -> "◀    "+ui["santasearch_hint"]+" · "+names[game.focused]+"    ▶"
        SearchAction.RESTART -> ui["restart"]
        SearchAction.MAPS -> ui["search_maps"]
        SearchAction.SOUND -> ui[if (game.muted) "sound_on" else "sound_off"]
        SearchAction.EXIT -> ui["back_greenhouse"]
    }
    private fun button(c: Canvas, text: String, x: Float, y: Float, w: Float, focus: Boolean) {
        panel(c,x,y+5,w,63f,navy,32f)
        if (focus) panel(c,x,y,w+9,72f,gold,37f)
        panel(c,x,y,w,63f,if (focus) red else lake,32f)
        label(c,text,x,y,w-40,31f)
    }
    private fun tools(c: Canvas) {
        c.drawColor(0x75001f3c)
        val x = if (game.x < game.cx) 1158f else 442f
        panel(c,x,428f,757f,757f,navy,52f)
        panel(c,x,420f,757f,757f,sky,52f)
        label(c,ui["tools"],x,102f,657f,56f,fancy=true)
        art.draw(c,SearchMap.people[game.focused],x+292,98f,87f,89f)
        for (action in SearchAction.values()) {
            button(c,actionLabel(action),x,188f+action.ordinal*82,650f,game.action == action)
        }
        label(c,"↔ ↕   "+ui["select"]+"     OK   "+ui["confirm"]+"     "+ui["back"]+"   "+ui["resume"],
            x,751f,680f,24f)
    }
    private fun resultLabel(i: Int) = ui[listOf("playagain","search_maps","back_greenhouse")[i]]
    private fun result(c: Canvas) {
        c.drawColor(0xc607405b.toInt())
        panel(c,800f,454f,915f,785f,sky,55f)
        art.draw(c,"title-background",800f,283f,841f,425f)
        label(c,ui["success"],800f,136f,780f,77f,fancy=true)
        art.draw(c,"gameover",800f,332f,522f,294f)
        val time = if (game.elapsedMs > 0) "    ·    " + RecordBoard(Stop.SEARCH).format(game.elapsedMs) else ""
        label(c,mapNames[game.choice]+"    ·    6/6"+time,800f,510f,799f,35f)
        for (i in 0..2) button(c,resultLabel(i),800f,593f+i*86,685f,i == game.result)
    }
}
