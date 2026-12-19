/* Google Santa Tracker Elf Express, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Choreographer
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@SuppressLint("ViewConstructor")
internal class ExpressView(
    context: VillageScreen, private val game: ExpressGame, private val audio: () -> Unit
) : View(context), Choreographer.FrameCallback {
    private val ui = context.ui
    private val art = ExpressArt(context,game)
    private val clock = Choreographer.getInstance()
    private var running = false
    private var visible = false
    private var last = 0L
    private val script = resources.getFont(R.font.lobster)
    private val bold = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val red = 0xffff3333.toInt()
    private val stripe = LinearGradient(270f,0f,780f,0f,
        intArrayOf(red,art.yellow,0xff32a658.toInt(),0xff3399ff.toInt()),null,Shader.TileMode.CLAMP)
    private val layouts = mutableMapOf<String,StaticLayout>()
    private val title = ui["scene_elfexpress"]
    private val elves = arrayOf(ui["elfexpress_elf_orange"],ui["elfexpress_elf_purple"],
        ui["elfexpress_elf_red"],ui["elfexpress_elf_green"],ui["elfexpress_elf_blue"],ui["elfexpress_elf_yellow"])
    private val controls = ui["express_nav"]
    private val menu = arrayOf("resume","restart_game","sound_on","elfexpress_skip_tut","workshop")
    private val counters = Array(8) { i ->
        ui["elfexpress_sleigh_counter"].replace("{current}",(i+1).toString()).replace("{total}","8")
    }
    private var description = ""
    private val center = 525f
    private val shiftLabel get() = ui[if (game.mode == ExpressMode.SELECT) "elfexpress_start" else "again"]
    private val focusedLabel get() = when (game.focus) {
        ExpressFocus.ELF -> elves[game.elf]
        ExpressFocus.SHIFT -> shiftLabel
        ExpressFocus.WORKSHOP -> ui["back_shop"]
    }

    fun refresh(active: Boolean) {
        visible = active
        val animate = active && when (game.mode) {
            ExpressMode.PRACTICE, ExpressMode.RECYCLE, ExpressMode.PLAY,
            ExpressMode.REST, ExpressMode.TAKEOFF -> true
            else -> false
        }
        if (animate != running) {
            running = animate
            last = 0
            if (running) clock.postFrameCallback(this) else clock.removeFrameCallback(this)
        }
        val text = when (game.mode) {
            ExpressMode.SELECT -> focusedLabel
            ExpressMode.WELCOME -> ui["elfexpress_tut_welcome"]+" "+ui["express_sort"]
            ExpressMode.RECYCLE -> ui["elfexpress_tut_miss"]
            ExpressMode.SNOW -> ui["elfexpress_tut_snowball"]
            ExpressMode.PAUSE -> ui[option(game.menu)]
            ExpressMode.TAKEOFF -> ui["elfexpress_sr_win"]
            ExpressMode.WON -> ui["elfexpress_sr_win"]+" · "+focusedLabel
            ExpressMode.LOST -> ui["end_game"]+" · "+focusedLabel
            else -> counters[game.index]+" · "+controls
        }
        if (text != description) {
            description = text
            contentDescription = title+" · "+text
        }
        invalidate()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        val prior = game.mode
        if (last != 0L) game.advance(min(.1f,(frameTimeNanos-last)*1e-9f))
        last = frameTimeNanos
        clock.postFrameCallback(this)
        if (prior != game.mode) {
            audio()
            refresh(visible)
        } else invalidate()
    }

    override fun onDetachedFromWindow() {
        running = false
        clock.removeFrameCallback(this)
        super.onDetachedFromWindow()
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int = art.navy,
                      width: Float = 460f, font: Typeface = bold) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        paint.fitLabel(text,width)
        c.drawText(text,x,y-(paint.ascent()+paint.descent())/2,paint)
    }

    private fun paragraph(c: Canvas, text: String, x: Float, y: Float, width: Int, height: Float, size: Float) {
        val key = text+"@"+width
        val layout = layouts.getOrPut(key) {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bold
                color = art.navy
                textSize = size
            }
            StaticLayout.Builder.obtain(text,0,text.length,p,width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build()
        }
        c.save()
        c.translate(x,y)
        val scale = min(1f,height/layout.height)
        c.scale(scale,scale)
        c.translate(-width/2f,-layout.height/2f)
        layout.draw(c)
        c.restore()
    }

    private fun panel(c: Canvas, y: Float, h: Float, w: Float = 510f) {
        c.drawColor(0xb81f4e9c.toInt())
        val x = center-w/2
        art.box(c,x-4,y+11,w+8,h,26f,0x420b2850)
        art.box(c,x,y,w,h,22f,Color.WHITE)
        art.box(c,x,y,w,h,22f,0xffc1e8ed.toInt(),2f)
        paint.shader = stripe
        c.drawRoundRect(x+17,y+2,x+w-17,y+9,4f,4f,paint)
        paint.shader = null
    }

    private fun button(c: Canvas, y: Float, text: String, selected: Boolean, w: Float = 340f) {
        if (selected) art.box(c,center-w/2-5,y-30,w+10,60f,15f,art.blue,4f)
        art.box(c,center-w/2,y-24,w,48f,11f,if (selected) red else 0xffe6f4ff.toInt())
        label(c,text,center,y,23f,if (selected) Color.WHITE else art.navy,w-26)
    }

    private fun shiftButtons(c: Canvas, y: Float) {
        button(c,y,shiftLabel,game.focus == ExpressFocus.SHIFT,390f)
        button(c,y+68f,ui["back_shop"],game.focus == ExpressFocus.WORKSHOP,390f)
        val arrows = if (game.mode == ExpressMode.SELECT) "↔ ↕" else "↕"
        label(c,arrows+"   "+ui["select"]+"         OK   "+ui["confirm"],center,y+123f,18f,art.navy,456f)
    }

    private fun select(c: Canvas) {
        panel(c,30f,640f)
        label(c,title,center,79f,45f,red,453f,script)
        label(c,ui["elfexpress_pick_elf"],center,128f,23f,art.blue)
        for (i in 0..5) {
            val x = center+(i%3-1)*122
            val y = 156f+i/3*147
            val chosen = game.elf == i
            art.box(c,x-53,y,106f,134f,13f,if (chosen) 0xffcef7ff.toInt() else 0xff556679.toInt())
            if (chosen) art.box(c,x-55,y-2,110f,138f,14f,if (game.focus == ExpressFocus.ELF) red else art.blue,5f)
            art.elf(c,i,x,y+121,.205f)
        }
        label(c,elves[game.elf],center,460f,19f,art.blue)
        shiftButtons(c,512f)
    }

    private fun option(i: Int) = when {
        i == 2 -> if (game.muted) "sound_off" else "sound_on"
        i == 3 && !game.tutorial -> "workshop"
        else -> menu[i]
    }

    private fun pause(c: Canvas) {
        val count = if (game.tutorial) 5 else 4
        panel(c,98f,504f)
        label(c,ui["pause_label"],center,155f,44f,red,440f,script)
        for (i in 0 until count) {
            button(c,235f+i*(if (count == 5) 66f else 84f),ui[option(i)],i == game.menu,390f)
        }
        label(c,ui["gum_back"],center,564f,18f,art.navy,440f)
    }

    private fun message(c: Canvas) {
        val snow = game.mode == ExpressMode.SNOW
        panel(c,116f,468f,666f)
        if (snow) art.picture(c,"snowball",center-45,156f,90f,90f)
        else art.elf(c,game.elf,center,253f,.19f)
        paragraph(c,ui[if (snow) "elfexpress_tut_snowball" else "elfexpress_tut_welcome"],
            center,299f,600,78f,25f)
        if (!snow) paragraph(c,ui["express_sort"],center,404f,594,114f,22f)
        else label(c,"× ½",center,403f,40f,art.blue)
        button(c,515f,"OK    "+ui["next"],true)
    }

    private fun hud(c: Canvas) {
        val x = 953f
        art.box(c,788f,57f,330f,405f,26f,0x290d3e72)
        art.box(c,788f,49f,330f,405f,26f,0xf5ffffff.toInt())
        label(c,title,x,99f,37f,red,296f,script)
        label(c,counters[game.index],x,155f,26f,art.blue,296f)
        for (i in 0..7) {
            val earned = (game.stars and (1 shl i)) != 0
            label(c,if (earned) "★" else "☆",x+(i-3.5f)*34,196f,27f,
                if (earned) 0xffdf9900.toInt() else if (i == game.index) art.blue else 0xff8ba9be.toInt())
        }
        art.box(c,x-133,226f,266f,14f,7f,0xffd3e8f6.toInt())
        art.box(c,x-133,226f,266f*game.loaded/game.target,14f,7f,0xff32a658.toInt())
        art.picture(c,"present-a",x-81,253f,46f,46f)
        label(c,""+game.loaded+" / "+game.target,x+26,276f,31f)
        label(c,ui["points"],x,335f,18f,art.blue,284f)
        label(c,game.score.toString(),x,375f,36f)
        label(c,"× "+min(5,1+game.combo/4),x,419f,23f,red)
        art.box(c,12f,643f,592f,46f,23f,art.navy)
        label(c,controls,308f,666f,18f,Color.WHITE,555f)
        if (game.flow.gust > 2.4f || game.slow > 0) {
            val key = if (game.slow > 0) "elfexpress_tut_snowball" else "elfexpress_sr_gust"
            art.box(c,778f,468f,350f,67f,16f,art.yellow)
            paragraph(c,ui[key],x,502f,330,58f,18f)
        }
        if (game.phase == ExpressMode.REST) {
            art.box(c,202f,298f,308f,84f,32f,art.navy)
            label(c,ui["elfexpress_phew"],356f,340f,42f,Color.WHITE,272f,script)
        }
        if (game.phase == ExpressMode.RECYCLE || game.phase == ExpressMode.PRACTICE) {
            val demo = game.phase == ExpressMode.RECYCLE
            art.box(c,62f,87f,548f,257f,24f,Color.WHITE)
            paragraph(c,ui[if (demo) "elfexpress_tut_miss" else "express_sort"],336f,179f,504,128f,22f)
            if (demo) {
                paragraph(c,ui["express_ten"],336f,263f,504,54f,19f)
                label(c,"OK   "+ui["elfexpress_start"],336f,314f,19f,art.blue,484f)
            } else label(c,ui["back"]+"   ›   "+ui["elfexpress_skip_tut"],336f,294f,19f,art.blue,484f)
        }
    }

    private fun result(c: Canvas) {
        val won = game.mode == ExpressMode.WON
        panel(c,128f,444f,590f)
        label(c,ui[if (won) "elfexpress_win_big" else "end_game"],center,193f,49f,red,526f,script)
        paragraph(c,ui[if (won) "elfexpress_win_small" else "express_ten"],center,264f,534,68f,24f)
        label(c,ui("rail_score",game.score)+"     ★ "+Integer.bitCount(game.stars)+" / 8",
            center,334f,27f,art.blue,510f)
        shiftButtons(c,408f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.scale(height/700f,height/700f)
        canvas.translate(118f,14f)
        canvas.scale(.96f,.96f)
        if (game.phase == ExpressMode.TAKEOFF || game.phase == ExpressMode.WON) art.takeoff(canvas)
        else {
            art.shop(canvas) { text,x,y,size,color,limit -> label(canvas,text,x,y,size,color,limit) }
            if (game.phase != ExpressMode.SELECT) hud(canvas)
        }
        when (game.mode) {
            ExpressMode.SELECT -> select(canvas)
            ExpressMode.PAUSE -> pause(canvas)
            ExpressMode.WELCOME, ExpressMode.SNOW -> message(canvas)
            ExpressMode.LOST, ExpressMode.WON -> result(canvas)
            else -> Unit
        }
        canvas.restore()
    }
}
