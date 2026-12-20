/* Google Santa Tracker Snowball Storm, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village


import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

/** Canvas overlay at a logical 1280 × 720, with type fitted to the active pack. */
@SuppressLint("ViewConstructor")
internal class SnowHud(context: VillageScreen, private val game: SnowGame) : View(context) {
    private val ui = context.ui
    private val art = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val script = resources.getFont(R.font.lobster)
    private val bold = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val dest = RectF()
    private val red = 0xffea4335.toInt()
    private val ink = 0xff12385b.toInt()
    private val gold = 0xffffce38.toInt()
    private val green = 0xff56ad57.toInt()
    private fun load(file: String) = context.assets.open("snowball/$file").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    private fun shared(file: String) = context.assets.open("railroad/$file.png").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    private val pauseArt = shared("pause")
    private val trophy = shared("gameover")
    private val loss = load("lose.webp")
    private val sleigh = load("sleigh.png")
    private val chute = load("parachute-button.png")
    private val cloud = load("cloud.webp")
    private val elf = load("arrival.webp")
    private val quarter = Rect(0,0,elf.width/2,elf.height/2)
    private val frame = load("item-frame.png")
    private val ammo = load("powerup-1.png")
    private val labels = arrayOf(ui["snow_quick"],ui["snow_arena"])
    private val info = arrayOf(ui["snow_quick_info"],ui["snow_arena_info"])
    private val nav = ui["snow_nav"]
    private val choose = ui["snow_choose"]
    private val hint = ui["hint_snowball"]
    private val result = arrayOf(ui["again"],ui["snow_modes"],ui.destination("workshop"))
    private val menu = arrayOf(ui["resume"],ui["restart_game"],ui["sound_on"],ui.destination("workshop"))
    private var count = -1
    private var total = 0
    private var counter = ""

    private fun Canvas.image(b: Bitmap, x: Float, y: Float, w: Float, h: Float, src: Rect? = null) {
        dest.set(x-w/2,y-h/2,x+w/2,y+h/2)
        drawBitmap(b,src,dest,art)
    }

    private fun Canvas.box(x: Float,y: Float,w: Float,h: Float,r: Float,fill: Int) {
        paint.color = fill
        drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,paint)
    }

    private fun Canvas.label(value: String,x: Float,y: Float,size: Float,width: Float,
                             color: Int = Color.WHITE,font: Typeface = bold,shadow: Boolean = false) {
        paint.typeface = font
        paint.textSize = size
        val length = paint.measureText(value)
        if (length > width) paint.textSize *= width/length
        paint.color = color
        if (shadow) paint.setShadowLayer(2f,0f,2.5f,0x52223752)
        drawText(value,x,y-(paint.ascent()+paint.descent())*.5f,paint)
        if (shadow) paint.clearShadowLayer()
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        save()
        scale(width/1280f,height/720f)
        if (game.mode == SnowMode.SELECT || game.mode == SnowMode.INTRO) chooseMode()
        else game.match?.let { m ->
            badge(m)
            if (game.mode != SnowMode.PLAY) overlay(m)
        }
        restore()
    }

    private fun Canvas.chooseMode() {
        drawColor(0xff7ca6d6.toInt())
        val t = game.ticks
        val floatY = cos(t*PI/90).toFloat()*6f
        image(sleigh,640f,95f+floatY,514f,90.5f)
        if (game.mode == SnowMode.INTRO) {
            val p = t/300f
            if (p >= .5f) image(elf,640f,216f+(p-.5f)*1728,160f,160f,quarter)
            image(cloud,640+(1f-p*2)*1190,120f,770f,462f)
            label(nav,640f,649f,26f,1110f,shadow=true)
            return
        }
        for (i in 0..1) {
            val selected = game.index == i
            val x = 466f+i*348
            save()
            translate(x,322f)
            if (selected) {
                val k = 1.035f + floatY*.0015f
                scale(k,k)
                paint.color = gold
                drawCircle(0f,0f,149f,paint)
            }
            paint.color = 0x3312385b
            drawCircle(0f,10f,141f,paint)
            paint.color = Color.WHITE
            drawCircle(0f,0f,140f,paint)
            paint.color = 0xff448b4d.toInt()
            drawCircle(0f,1f,123f,paint)
            paint.color = green
            drawCircle(0f,-11f,123f,paint)
            image(chute,0f,-40f,83f,114f)
            label(labels[i],0f,50f,40f,196f,font=script,shadow=true)
            restore()
            label(info[i],x,509f,22f,330f,shadow=true)
        }
        label(hint,640f,577f,25f,1120f,shadow=true)
        box(640f,649f,895f,56f,28f,0x87314f74.toInt())
        label(choose,640f,649f,23f,850f)
    }

    private fun Canvas.badge(m: SnowMatch) {
        if (count != m.remaining || total != m.rules.maximum) {
            count = m.remaining
            total = m.rules.maximum
            counter = ui["snowball_remaining"].replace("{{remaining}}",count.toString())
                .replace("{{total}}",total.toString())
        }
        box(1050f,76f,348f,62f,10f,0x40344a63)
        box(1050f,71f,348f,62f,10f,0xff68e4c1.toInt())
        label(counter,1050f,70f,30f,318f,font=script,shadow=true)
        val me = m.me
        if (me.shield > m.tick) {
            val w = 338f*(me.shield-m.tick)/180
            box(881+w/2,112f,w,9f,4f,0xff23bdd3.toInt())
        }
        for (slot in 0..1) {
            val n = if (slot == 0) me.ammo else if (me.reserve) 3 else 0
            if (n == 0) continue
            val y = 206f+slot*104
            image(frame,1170f,y,96f,100f)
            for (j in 0 until n) {
                val x = if (n == 1 || j == 2) 1170f else 1154f+j*32
                image(ammo,x,y+if (n != 3) 0f else if (j==2) 13f else -12f,34f,34f)
            }
        }
        if (m.tick < 420 && me.alive && game.mode == SnowMode.PLAY) {
            box(640f,650f,908f,55f,28f,0xbd12385b.toInt())
            label(nav,640f,650f,23f,858f)
        }
        if (!me.alive && game.mode == SnowMode.PLAY)
            label(ui["snowball_iced"],640f,225f,70f,780f,red,script,true)
    }

    private fun Canvas.overlay(m: SnowMatch) {
        drawColor(0xaa12385b.toInt())
        val paused = game.mode == SnowMode.PAUSE
        val title = when (game.mode) {
            SnowMode.PAUSE -> ui["pause_label"]
            SnowMode.WON -> ui["snow_win"]
            else -> ui["snow_lose"]
        }
        label(title,640f,70f,48f,835f,font=script,shadow=true)
        when {
            paused -> image(pauseArt,640f,192f,316f,240f)
            game.mode == SnowMode.WON -> image(trophy,640f,206f,368f,280f)
            else -> image(loss,640f,222f,225f,238f)
        }
        if (paused) box(640f,457f,568f,295f,28f,0x47ffffff)
        else {
            box(640f,491f,568f,304f,28f,0x47ffffff)
            label(ui["snowball_iced_count"]+"   "+m.score+" / "+(m.rules.maximum-1),
                640f,374f,32f,515f,font=script,shadow=true)
        }
        menu[2] = if (game.muted) ui["sound_on"] else ui["sound_off"]
        val choices = if (paused) menu else result
        for (i in choices.indices) {
            val y = (if (paused) 353f else 443f)+i*69f
            val focused = game.choice == i
            if (focused) box(640f,y+4,530f,56f,28f,0xffdba22b.toInt())
            box(640f,y,530f,56f,28f,if (focused) gold else Color.WHITE)
            label(choices[i],640f,y,26f,488f,ink)
        }
        if (paused) label(nav,640f,644f,24f,1120f,shadow=true)
    }
}
