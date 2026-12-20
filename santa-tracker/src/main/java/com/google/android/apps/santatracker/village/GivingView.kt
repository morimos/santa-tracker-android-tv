/* Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Apache-2.0. Native TV adaptation of Season of Giving. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.graphics.*
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@android.annotation.SuppressLint("ViewConstructor") // Built by GivingActivity with its retained drawing board.
internal class GivingView(context: GivingActivity,private val board: GivingBoard) : View(context) {
    private val ui = context.ui
    private val backHint = ui[context.studioReturn("back_wrapping")]
    private val game = board.game
    private val catalog = board.catalog
    private val sans = resources.getFont(R.font.sans)
    private val script = resources.getFont(R.font.lobster)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private val names = catalog.keys.map { ui["nonprofit-"+it+"-type"] }
    private val articles = catalog.keys.map { id ->
        val text = ui["nonprofit-"+id+"-description"]
        val pen = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sans
            color = Color.WHITE
            textSize = 34f
        }
        StaticLayout.Builder.obtain(text,0,text.length,pen,1030)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(6f,1f).build()
    }
    private var scroll = 0
    private val held = mutableSetOf<GivingInput>()
    private var start = 0L
    private var last = 0L
    private var switched = SystemClock.uptimeMillis()
    private val white = Color.WHITE
    private val pine = 0xff115831.toInt()
    private val leaf = 0xff23723a.toInt()
    private val gold = 0xfff9d33c.toInt()
    private val red = 0xffdc2854.toInt()
    private val blue = 0xff28b5f5.toInt()
    private val midnight = 0xff16374a.toInt()

    var active = false
        set(value) {
            field = value
            last = 0
            if (!value) release()
            refresh()
        }
    var saving = false
        set(value) { field = value; refresh() }

    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        refresh()
    }
    fun hold(key: GivingInput) {
        if (held.isEmpty()) start = SystemClock.uptimeMillis()
        held.add(key)
        invalidate()
    }
    fun release(key: GivingInput? = null) {
        if (key == null) held.clear() else held.remove(key)
    }
    fun update(effect: GivingEffect, key: GivingInput) {
        if (effect == GivingEffect.SCROLL) {
            val maxScroll = max(0,articles[game.index].height-422)
            scroll = (scroll + key.dy*117 + key.dx*365).coerceIn(0,maxScroll)
        } else scroll = 0
        if (game.mode == GivingMode.GALLERY || effect == GivingEffect.SWITCH) switched = SystemClock.uptimeMillis()
        if (effect != GivingEffect.MOVE) refresh() else invalidate()
    }
    private fun penName(i: Int) = when (catalog.pens[i]) {
        "eraser" -> ui["canvas_eraser"]
        "rainbow" -> ui["giving_rainbow"]
        else -> ui["color"]+"  "+(i+1)
    }
    private fun actionLabel(action: GivingAction) = when (action) {
        GivingAction.ORNAMENT -> ui["ball"]+"   "+(game.index+1)+" / 5"
        GivingAction.INFO -> ui["giving_info"]
        GivingAction.SAVE -> ui["save"]
        GivingAction.CLEAR -> ui["reset"]
        GivingAction.SOUND -> ui[if (game.muted) "sound_on" else "sound_off"]
        GivingAction.GALLERY -> ui["giving_gallery"]
        GivingAction.EXIT -> backHint
    }
    private fun refresh() {
        val state = when (game.mode) {
            GivingMode.GALLERY -> ui["giving_gallery"]
            GivingMode.DRAW -> ui["giving_controls"]+" · "+penName(game.pen)+if (game.drawing) " ✓" else ""
            GivingMode.PENS -> ui["tools"]+" · "+penName(game.selected)
            GivingMode.SIZE -> ui["canvas_size"]+" · "+game.sizeChoice
            GivingMode.ACTION -> if (saving) ui["save_progress"] else actionLabel(game.action)
            GivingMode.INFO -> ui["giving_info"]
            GivingMode.CLEAR -> ui["giving_clear"]
            GivingMode.LEAVE -> ui["canvas_leave"]
        }
        contentDescription = ui["scene_seasonofgiving"]+" · "+catalog.organizations[game.index]+" · "+state
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0f else (now-last).coerceIn(0,50)/1000f
        last = now
        if (active && held.isNotEmpty() && now-start >= 150) {
            val speed = min(320f,108f+(now-start-150)*.33f)
            val delta = speed*dt/(if (held.size == 2) 1.414f else 1f)
            game.move(held.sumOf { it.dx }*delta,held.sumOf { it.dy }*delta)
            board.trace()
        }
        val scale = min(width/1600f,height/900f)
        canvas.save()
        canvas.translate((width-1600*scale)/2,(height-900*scale)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1600,900)
        board.art(canvas,"season-of-giving-bg",800f,450f,1600f,900f,exact=true)
        val gallery = game.mode == GivingMode.GALLERY || game.mode == GivingMode.LEAVE
        val t = ((now-switched)/400f).coerceIn(0f,1f)
        if (gallery) gallery(canvas,t*t*(3-2*t)) else editor(canvas)
        when {
            saving -> {
                canvas.drawColor(0xa0022716.toInt())
                panel(canvas,800f,450f,706f,180f,pine)
                text(canvas,ui["save_progress"],800f,450f,650f,43f)
            }
            game.mode == GivingMode.INFO -> info(canvas)
            game.mode == GivingMode.CLEAR || game.mode == GivingMode.LEAVE -> confirm(canvas)
        }
        canvas.restore()
        if (active && (held.isNotEmpty() || (gallery && t < 1))) postInvalidateOnAnimation()
    }
    private fun panel(c: Canvas,x: Float,y: Float,w: Float,h: Float,color: Int,r: Float = 28f) {
        p.color = color
        rect.set(x-w/2,y-h/2,x+w/2,y+h/2)
        c.drawRoundRect(rect,r,r,p)
    }
    private fun disc(c: Canvas,x: Float,y: Float,r: Float,color: Int) {
        p.color = color
        c.drawCircle(x,y,r,p)
    }
    private fun text(c: Canvas,value: String,x: Float,y: Float,maxWidth: Float,size: Float,
                     color: Int = white,fancy: Boolean = false) {
        p.typeface = if (fancy) script else sans
        p.color = color
        p.textSize = size
        p.fitLabel(value,maxWidth)
        val baseline = y-(p.descent()+p.ascent())/2
        if (fancy) {
            p.color = 0x46002424
            c.drawText(value,x+2,baseline+4,p)
            p.color = color
        }
        c.drawText(value,x,baseline,p)
    }
    private fun bauble(c: Canvas,i: Int,x: Float,y: Float,d: Float,focus: Boolean,
                       thumb: Boolean,preview: Float = 0f) {
        val r = d/2
        disc(c,x+r*.093f,y+r*.106f,r*1.05f,0x26002732)
        disc(c,x,y,r*1.056f,if (focus) gold else blue)
        board.ornament(c,i,x,y,d,thumb,preview)
        board.art(c,"ornament-hook",x,y-r-d*.146f,d*.23f,d*.392f)
    }
    private fun gallery(c: Canvas,t: Float) {
        board.art(c,"intro-ornament",790f,210f,900f,465f)
        board.art(c,"intro-elf-left",228f,150f,330f,210f)
        board.art(c,"intro-elf-right",1384f,149f,220f,226f)
        c.save()
        c.rotate(-3f,800f,113f)
        text(c,ui["scene_seasonofgiving"],800f,113f,820f,86f,fancy=true)
        c.restore()
        text(c,ui["nonprofit-instruction-coloring"],800f,213f,853f,32f)
        for (i in catalog.motifs.indices) {
            val focus = game.index == i
            val x = 226f+i*287
            val y = if (focus) 480f-12*t else 482f
            bauble(c,i,x,y,if (focus) 233f+17*t else 220f,focus,true,if (focus) t else 0f)
            if (focus) panel(c,x,683f,279f,125f,pine)
            text(c,names[i],x,661f,253f,31f,if (focus) gold else white)
            text(c,catalog.organizations[i],x,705f,257f,24f)
        }
        panel(c,800f,823f,1350f,72f,pine,36f)
        text(c,"← →   "+ui["select"]+"      OK   "+ui["open"]+"      "+backHint,800f,823f,1280f,30f)
    }

    private fun editor(c: Canvas) {
        val drawing = game.mode == GivingMode.DRAW
        val cx = 772f
        val cy = 480f
        val d = 592f
        bauble(c,game.index,cx,cy,d,false,false)
        if (drawing) {
            val x = cx+game.x*d/560
            val y = cy+game.y*d/560
            val r = game.strokeWidth*d/1120
            val mirror = game.x > 165
            c.save()
            if (mirror) c.scale(-1f,1f,x,y)
            board.art(c,catalog.pens[game.pen],x+40,y-40,94f,94f,if (game.drawing) 183 else 255)
            c.restore()
            p.style = Paint.Style.STROKE
            p.strokeWidth = 6f
            p.color = midnight
            c.drawCircle(x,y,r+3,p)
            p.strokeWidth = 3f
            p.color = if (game.drawing) gold else white
            c.drawCircle(x,y,r+3,p)
            p.style = Paint.Style.FILL
            if (!game.drawing) disc(c,x,y,2.5f,midnight)
        }
        palette(c)
        val x = 1330f
        text(c,names[game.index],x,91f,420f,49f,fancy=true)
        text(c,catalog.organizations[game.index],x,149f,425f,31f)
        if (drawing) {
            board.art(c,"footer-elf",x,425f,436f,434f)
            panel(c,x,687f,411f,140f,pine)
            disc(c,x-153f,687f,33f,if (game.drawing) gold else white)
            disc(c,x-153f,687f,22f,if (game.drawing) game.ink else leaf)
            if (game.drawing) {
                panel(c,x-153f,687f,19f,19f,if (game.ink == -1) midnight else white,1f)
            } else {
                p.color = white
                val play = Path().apply {
                    moveTo(x-161,675f); lineTo(x-161,699f); lineTo(x-142,687f); close()
                }
                c.drawPath(play,p)
            }
            text(c,"OK   "+ui[if (game.drawing) "off" else "on"],x+39f,661f,295f,30f,gold)
            text(c,ui["back"]+"   "+ui["tools"],x+39f,716f,295f,26f)
        } else {
            for (action in GivingAction.values()) {
                val y = 232f+action.ordinal*83
                val focus = game.mode == GivingMode.ACTION && game.action == action
                button(c,x,y,400f,focus)
                val icon = when (action) {
                    GivingAction.GALLERY -> "icons/show-all"
                    GivingAction.SAVE -> "icons/download"
                    GivingAction.CLEAR -> "icons/reset"
                    else -> null
                }
                if (action == GivingAction.ORNAMENT) {
                    board.art(c,"icons/prev",x-153,y,34f,34f)
                    board.art(c,"icons/next",x+153,y,34f,34f)
                }
                if (icon != null) board.art(c,icon,x-154,y,32f,32f)
                text(c,actionLabel(action),x+if (icon == null) 0f else 22f,y,
                    if (action == GivingAction.ORNAMENT) 231f else if (icon == null) 361f else 306f,28f)
            }
        }
        panel(c,800f,835f,1450f,71f,pine,36f)
        val help = when (game.mode) {
            GivingMode.DRAW -> ui["giving_controls"]
            GivingMode.SIZE -> "← →   "+ui["canvas_size"]+"      OK   "+ui["confirm"]+"      "+ui["back"]+"   "+ui["tools"]
            else -> "↔ ↕   "+ui["select"]+"      OK   "+ui["confirm"]+"      "+ui["back"]+"   "+ui["giving_gallery"]
        }
        text(c,help,800f,835f,1372f,30f)
    }

    private fun palette(c: Canvas) {
        val x = 248f
        panel(c,x,432f,360f,675f,pine,43f)
        board.art(c,"tools/header",x,111f,372f,99f,exact=true)
        val selected = if (game.mode == GivingMode.PENS) game.selected else game.pen
        val heading = if (selected >= 10) penName(selected) else ui["canvas_pens"]
        text(c,heading,x,111f,311f,40f,fancy=true)
        for ((i,id) in catalog.pens.withIndex()) {
            val px = x-110+110*(i%3)
            val py = 225f+107*(i/3)
            val focus = game.mode == GivingMode.PENS && selected == i
            if (focus || i == game.pen) disc(c,px,py,51f,if (focus) gold else blue)
            disc(c,px,py,43f,if (focus) white else 0xffdfefe4.toInt())
            val s = if (focus) 88f else 76f
            board.art(c,id,px,py,s,s)
        }
        val editing = game.mode == GivingMode.SIZE
        text(c,ui["canvas_size"],x,638f,296f,29f,if (editing) gold else white)
        board.art(c,"tools/slider-size-bg",x,709f,280f,40f)
        for (i in 1..4) {
            val px = x-135+(i-1)*90
            if (i == if (editing) game.sizeChoice else game.size) disc(c,px,709f,31f,if (editing) gold else blue)
            disc(c,px,709f,4f+i*5,white)
        }
    }
    private fun button(c: Canvas,x: Float,y: Float,w: Float,focus: Boolean) {
        panel(c,x,y+5,w,63f,0xff0f492b.toInt(),32f)
        if (focus) panel(c,x,y,w+10,73f,gold,37f)
        panel(c,x,y,w,63f,if (focus) red else pine,32f)
    }
    private fun info(c: Canvas) {
        c.drawColor(0xb2002815.toInt())
        panel(c,800f,450f,1220f,754f,pine,52f)
        text(c,names[game.index],800f,151f,1070f,57f,gold,true)
        text(c,catalog.organizations[game.index],800f,219f,1070f,35f)
        val article = articles[game.index]
        c.save()
        c.clipRect(285f,278f,1315f,700f)
        c.translate(285f,278f-scroll)
        article.draw(c)
        c.restore()
        val more = article.height > 422
        if (more) {
            panel(c,1350f,489f,8f,422f,leaf)
            val h = 422f*422/article.height
            panel(c,1350f,278f+h/2+scroll*422f/article.height,8f,h,gold)
        }
        text(c,(if (more) "↑ ↓     " else "")+"OK   "+ui["close"],800f,762f,1000f,32f,gold)
    }
    private fun confirm(c: Canvas) {
        c.drawColor(0xb2002815.toInt())
        panel(c,800f,450f,861f,362f,leaf,47f)
        val heading = ui[if (game.mode == GivingMode.CLEAR) "giving_clear" else "canvas_leave"]
        text(c,heading,800f,377f,760f,52f,fancy=true)
        for (i in 0..1) {
            val x = 602f+396*i
            button(c,x,527f,338f,(i == 1) == game.confirm)
            text(c,ui[if (i == 0) "cancel" else "confirm"],x,527f,300f,31f)
        }
    }
}
