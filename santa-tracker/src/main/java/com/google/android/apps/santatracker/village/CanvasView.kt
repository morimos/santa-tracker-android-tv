/* Santa's Canvas, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation, Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.graphics.*
import android.os.SystemClock
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@android.annotation.SuppressLint("ViewConstructor") // Created only by CanvasActivity with its retained board.
internal class CanvasView(context: CanvasActivity, private val board: CanvasBoard) : View(context) {
    private val ui = context.ui
    private val backHint = ui[context.studioReturn(CanvasCommand.LEAVE.text)]
    private val destination = ui.destination(context.studioReturn("nursery", "cinema"))
    private val game = board.game
    private val art = board.art
    private val sans = resources.getFont(R.font.sans)
    private val title = resources.getFont(R.font.lobster)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val box = RectF()
    private val purple = 0xff5233a1.toInt()
    private val violet = 0xff7753ce.toInt()
    private val lavender = 0xffbda8fa.toInt()
    private val raspberry = 0xffef1164.toInt()
    private val shade = 0xff331f73.toInt()
    private val yellow = 0xffffdf47.toInt()
    private val gradient = LinearGradient(0f,0f,1600f,900f,0xff905de0.toInt(),purple,Shader.TileMode.CLAMP)
    private var last = 0L
    private val held = mutableSetOf<CanvasInput>()
    private var start = 0L
    private var showHint = 0L
    var playing = false
        set(value) {
            field = value
            last = 0
            if (!value) held.clear()
            invalidate()
        }
    var saving = false
        set(value) { field = value; refresh() }

    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        refresh()
    }
    fun hold(key: CanvasInput) {
        if (held.isEmpty()) start = SystemClock.uptimeMillis()
        held.add(key)
        invalidate()
    }
    fun release(key: CanvasInput? = null) {
        if (key == null) held.clear() else held.remove(key)
    }
    private fun command(item: CanvasCommand): String = when (item) {
        CanvasCommand.SOUND -> ui[if (game.muted) "sound_on" else "sound_off"]
        CanvasCommand.LEAVE -> backHint
        CanvasCommand.SIZE -> ui[item.text] + "  " + game.size*5 + "%"
        CanvasCommand.TURN -> ui[item.text] + "  " + game.angle + "°"
        else -> ui[item.text]
    }
    private fun drawGuide() = if (game.single)
        "↔ ↕   " + ui["move"] + "      OK   " + ui["place"] + "      " + ui["back"] + "   " + ui["tools"]
        else ui["canvas_draw"]
    fun refresh() {
        if (game.mode == CanvasMode.DRAW) showHint = SystemClock.uptimeMillis()+3400
        val status = when (game.mode) {
            CanvasMode.GROUP -> ui[game.group.text]
            CanvasMode.GRID -> ui[game.group.text] + " " + (game.index+1) + "/" + game.items.size
            CanvasMode.DRAW -> drawGuide() + "  " + game.tool + if (game.active) " ✓" else ""
            CanvasMode.ACTION -> command(game.action)
            CanvasMode.CLEAR -> ui["canvas_clear"]
            CanvasMode.LEAVE -> ui["canvas_leave"]
            else -> command(game.action) + " " + (game.choice+1)
        }
        contentDescription = ui["scene_canvas"] + " · " + if (saving) ui["saving"] else status
        invalidate()
    }
    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0f else (now-last).coerceIn(0,55)/1000f
        last = now
        if (playing && held.isNotEmpty() && now-start >= 155) {
            val speed = min(480f,190f + (now-start-155)*.45f)
            val delta = speed*dt / if (held.size == 2) 1.414f else 1f
            game.move(held.sumOf { it.dx }*delta,held.sumOf { it.dy }*delta)
            board.trace()
        }
        val scale = min(width/1600f,height/900f)
        canvas.save()
        canvas.translate((width-1600*scale)/2,(height-900*scale)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1600,900)
        if (game.mode == CanvasMode.DRAW) {
            board.render(canvas,dt)
            cursor(canvas,now)
        } else {
            menu(canvas,dt)
            if (game.mode !in listOf(CanvasMode.GROUP,CanvasMode.ACTION,CanvasMode.GRID) || saving) dialog(canvas)
        }
        canvas.restore()
        if (playing && (held.isNotEmpty() || board.snow)) postInvalidateOnAnimation()
        else if (game.mode == CanvasMode.DRAW && now < showHint) postInvalidateDelayed(showHint-now+1)
    }
    private fun panel(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = 22f) {
        p.color = color
        box.set(x-w/2,y-h/2,x+w/2,y+h/2)
        c.drawRoundRect(box,r,r,p)
    }
    private fun label(c: Canvas, text: String, x: Float, y: Float, width: Float,
                      size: Float = 29f, color: Int = Color.WHITE, script: Boolean = false) {
        p.typeface = if (script) title else sans
        p.color = color
        p.textSize = size
        p.fitLabel(text,width)
        c.drawText(text,x,y-(p.descent()+p.ascent())/2,p)
    }
    private fun button(c: Canvas, x: Float, y: Float, w: Float, h: Float, focus: Boolean, bg: Int) {
        panel(c,x,y+5,w,h,shade)
        if (focus) panel(c,x,y,w+10,h+10,yellow)
        panel(c,x,y,w,h,if (focus) raspberry else bg)
    }
    private fun menu(c: Canvas, dt: Float) {
        p.shader = gradient
        p.alpha = 255
        c.drawRect(0f,0f,1600f,900f,p)
        p.shader = null
        label(c,ui["scene_canvas"],800f,60f,1300f,58f,script=true)
        panel(c,800f,464f,690f,717f,purple)
        panel(c,800f,268f,524f,300f,lavender,12f)
        c.save()
        c.translate(544f,124f)
        c.scale(.32f,.32f)
        c.clipRect(0,0,1600,900)
        board.render(c,dt)
        c.restore()
        val first = game.index / 16 * 16
        label(c,ui[game.group.text],775f,444f,438f,30f)
        label(c,"↑  " + (game.index/16+1) + " / " + ((game.items.size+15)/16) + "  ↓",
            1050f,444f,143f,23f,yellow)
        for (i in first until min(first+16,game.items.size)) {
            val id = game.items[i]
            val x = 555f+163f*(i%4)
            val y = 505f+87f*((i-first)/4)
            val focus = i == game.index && game.mode == CanvasMode.GRID
            button(c,x,y,145f,72f,focus,if (i == game.index) 0xffd8cafa.toInt() else lavender)
            val icon = art.catalog.art(id,game.color)
            val dim = art.catalog.frames.getValue(icon)
            val factor = min(132f/dim.width,65f/dim.height)
            art.draw(c,icon,x,y,dim.width*factor,dim.height*factor,
                tint=if (game.group == CanvasGroup.SHAPES) art.catalog.colors[game.color] else null)
        }
        for (group in CanvasGroup.values()) {
            val y = 148f+90f*group.ordinal
            val focus = game.mode == CanvasMode.GROUP && game.group == group
            button(c,246f,y,374f,72f,focus,if (group == game.group) violet else purple)
            art.icon(c,"tab-"+group.icon,106f,y,64f)
            label(c,ui[group.text],277f,y,272f)
        }
        for (item in CanvasCommand.values()) {
            val y = 140f+72f*item.ordinal
            val focus = game.mode == CanvasMode.ACTION && game.action == item
            val available = when (item) {
                CanvasCommand.UNDO -> board.undo
                CanvasCommand.REDO -> board.redo
                else -> true
            }
            button(c,1354f,y,374f,57f,focus,purple)
            val icon = when (item) {
                CanvasCommand.UNDO -> "undo"
                CanvasCommand.REDO -> "redo"
                CanvasCommand.SNOW -> "snow"
                CanvasCommand.SAVE -> "save"
                CanvasCommand.CLEAR -> "trash"
                CanvasCommand.TURN -> "rotate_clock"
                else -> null
            }
            if (icon != null) art.icon(c,icon,1207f,y,36f,if (available) Color.WHITE else lavender)
            else if (item == CanvasCommand.COLOR || item == CanvasCommand.SIZE) {
                p.color = Color.WHITE
                val radius = if (item == CanvasCommand.COLOR) 18f else 5f+game.size*.7f
                c.drawCircle(1207f,y,radius+2,p)
                p.color = art.catalog.colors[game.color]
                c.drawCircle(1207f,y,radius,p)
            }
            if (item == CanvasCommand.SNOW && board.snow) art.icon(c,"check",1510f,y,26f,yellow)
            val centered = item == CanvasCommand.SOUND || item == CanvasCommand.LEAVE
            label(c,command(item),if (centered) 1354f else 1377f,y,if (centered) 343f else 267f,
                27f,if (available || focus) Color.WHITE else lavender)
        }
        label(c,"↔ ↕   " + ui["move"] + "       OK   " + ui["select"] + "       " +
            ui["menu"] + "   " + ui["tools"] + "       " + ui["back"] + "   " +
            if (game.mode == CanvasMode.GROUP) destination else ui["tools"],800f,861f,1420f,25f)
    }
    private fun dialog(c: Canvas) {
        c.drawColor(0xa0000034.toInt())
        panel(c,800f,460f,825f,590f,shade,50f)
        panel(c,800f,450f,825f,590f,violet,50f)
        if (saving) { label(c,ui["saving"],800f,450f,715f,42f); return }
        val heading = when (game.mode) {
            CanvasMode.LEAVE -> ui["canvas_leave"]
            CanvasMode.CLEAR -> ui["canvas_clear"]
            else -> ui[game.action.text]
        }
        label(c,heading,800f,232f,744f,50f,script=true)
        when (game.mode) {
            CanvasMode.COLOR -> for ((i,color) in art.catalog.colors.withIndex()) {
                val x = 540f+i%5*130
                val y = 311f+i/5*91
                p.color = if (i == game.choice) yellow else purple
                c.drawCircle(x,y,if (i == game.choice) 45f else 37f,p)
                p.color = color
                c.drawCircle(x,y,32f,p)
                if (i == game.color) art.icon(c,"check",x,y,34f,if (i == 14) purple else Color.WHITE)
            }
            CanvasMode.SIZE, CanvasMode.TURN -> {
                val resize = game.mode == CanvasMode.SIZE
                val d = if (resize) 44f+game.choice*8 else 170f
                val angle = if (resize) 0f else game.choice*45f
                c.save()
                c.rotate(angle,800f,422f)
                art.icon(c,art.catalog.art(game.selected,game.color),800f,422f,d,
                    if (game.group == CanvasGroup.SHAPES) art.catalog.colors[game.color] else null)
                c.restore()
                label(c,"◀     " + if (resize) (game.choice*5).toString()+"%     ▶"
                    else (game.choice*45).toString()+"°     ▶",800f,590f,650f,46f)
            }
            else -> for (i in 0..1) {
                val x = 620f+360*i
                button(c,x,460f,312f,105f,i == game.choice,purple)
                label(c,ui[if (i == 0) "cancel" else "confirm"],x,460f,278f,36f)
            }
        }
        label(c,"↔ ↕   " + ui["change"] + "      OK   " + ui["confirm"] + "      " + ui["back"] +
            "   " + ui["cancel"],800f,690f,716f,26f)
    }
    private fun cursor(c: Canvas, now: Long) {
        if (game.single) board.stamp(c,true)
        val x = game.x
        val y = game.y
        val r = if (game.single) 16f else max(12f,board.diameter/2)
        p.style = Paint.Style.STROKE
        for (i in 0..1) {
            p.strokeWidth = if (i == 0) 7f else 3f
            p.color = if (i == 0) shade else if (game.active) yellow else Color.WHITE
            c.drawCircle(x,y,r,p)
            c.drawLine(x-7,y,x+7,y,p)
            c.drawLine(x,y-7,x,y+7,p)
        }
        p.style = Paint.Style.FILL
        val yBar = if (y > 670f) 72f else 828f
        if (now < showHint) {
            panel(c,800f,yBar,1320f,78f,0xdf42308b.toInt(),38f)
            label(c,drawGuide(),864f,yBar,1110f,31f)
        } else panel(c,219f,yBar,155f,78f,0xdf42308b.toInt(),38f)
        art.icon(c,art.catalog.art(game.tool,game.color),194f,yBar,62f)
        p.color = if (game.active) yellow else Color.WHITE
        c.drawCircle(254f,yBar,22f,p)
        p.color = art.catalog.colors[game.color]
        c.drawCircle(254f,yBar,if (game.active) 13f else 18f,p)
    }
}
