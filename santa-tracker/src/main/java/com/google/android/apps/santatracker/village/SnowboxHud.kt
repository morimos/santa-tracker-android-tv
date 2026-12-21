/* Google Santa Tracker Snowbox, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.google.android.apps.santatracker.R

/** Logical 1280 × 720 overlay. Every action can be reached with four arrows, OK and Back. */
@SuppressLint("ViewConstructor")
internal class SnowboxHud(context: VillageScreen, private val game: SnowboxGame) : View(context) {
    private val ui = context.ui
    private val exitKey = context.studioReturn("back_nursery")
    private val script = resources.getFont(R.font.lobster)
    private val bold = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val dest = RectF()
    private val icons = SnowboxShape.entries.map { shape ->
        context.assets.open("snowbox/" + shape.name.lowercase() + ".png").use {
            checkNotNull(BitmapFactory.decodeStream(it))
        }
    }
    private val ink = 0xff143c67.toInt()
    private val panel = 0xe9184274.toInt()
    private val blue = 0xff027fb5.toInt()
    private val pink = 0xffed3366.toInt()
    private val gold = 0xffffce38.toInt()

    private fun Canvas.box(x: Float,y: Float,w: Float,h: Float,color: Int,r: Float = 22f) {
        paint.color = color
        drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,paint)
    }
    private fun Canvas.label(text: String,x: Float,y: Float,size: Float,w: Float,color: Int = Color.WHITE,
                             face: Typeface = bold) {
        paint.typeface = face
        paint.textSize = size
        paint.color = color
        paint.fitLabel(text,w)
        drawText(text,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }
    private fun Canvas.row(labels: List<String>, index: Int) {
        val width = minOf(1050f,labels.size * 310f)
        val step = width / labels.size
        box(640f,580f,width+24f,92f,panel,36f)
        labels.forEachIndexed { i,text ->
            val x = 640f - width/2 + step * (i+.5f)
            if (i == index) box(x,580f,step-4f,68f,gold,28f)
            label(text,x,580f,26f,step-22f,if (i == index) ink else Color.WHITE)
        }
    }
    private fun Canvas.hints(vararg labels: String) {
        val w = minOf(1120f,labels.size*320f)
        box(640f,661f,w+12f,46f,panel,23f)
        labels.forEachIndexed { i,text ->
            val x = 640f-w*.5f + w*(i+.5f)/labels.size
            label(text,x,661f,22f,w/labels.size-22f)
        }
    }
    private fun Canvas.palette() {
        box(640f,565f,950f,110f,0x44143c67,45f)
        box(640f,559f,950f,110f,Color.WHITE,45f)
        label("‹",197f,554f,46f,30f,blue)
        label("›",1083f,554f,46f,30f,blue)
        icons.forEachIndexed { i,icon ->
            val x = 640f + (i-3.5f)*104f
            val focus = i == game.shape
            if (focus) {
                box(x,552f,105f,118f,0xffdc8004.toInt(),35f)
                box(x,546f,105f,118f,gold,35f)
            }
            val scale = (if (focus) 82f else 66f) / maxOf(icon.width,icon.height)
            val w = icon.width*scale*.5f
            val h = icon.height*scale*.5f
            val y = if (focus) 545f else 559f
            dest.set(x-w,y-h,x+w,y+h)
            paint.color = Color.WHITE
            drawBitmap(icon,null,dest,paint)
        }
        val shape = ui[SnowboxShape.entries[game.shape].label]
        if (game.pieces.isEmpty()) hints("◀  $shape  ▶","OK  "+ui["select"],"↓  "+ui["tools"])
        else hints("↑  "+ui["edit"],"◀  $shape  ▶","OK  "+ui["select"],"↓  "+ui["tools"])
    }

    private fun Canvas.menu() {
        drawColor(0x88103555.toInt())
        val checking = game.mode != SnowboxMode.PAUSE
        val title = when (game.mode) {
            SnowboxMode.RESET -> "restart_game"
            SnowboxMode.LEAVE -> "canvas_leave"
            else -> "pause_label"
        }
        val w = 580f
        val h = if (checking) 302f else 464f
        val top = (720f-h)/2
        box(640f,368f,w,h,0x55000000,42f)
        box(640f,360f,w,h,Color.WHITE,42f)
        label(ui[title],640f,top+58f,46f,w-64f,ink,script)
        val selected = if (checking) (if (game.confirm) 1 else 0) else game.pauseItem
        val items = if (checking) listOf("cancel","confirm") else
            listOf("resume","restart_game",soundActionKey(game.muted),exitKey)
        items.forEachIndexed { i,key ->
            val y = top + 146f + 80f*i
            box(640f,y,w-88f,66f,if (i == selected) gold else 0xffe6f4ff.toInt(),32f)
            label(ui[key],640f,y,28f,w-126f,ink)
        }
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        scale(width / 1280f,height / 720f)
        if (game.paused) { menu(); return@with }
        box(210f,65f,310f,64f,pink,32f)
        label(ui["scene_snowbox"],210f,65f,36f,272f,Color.WHITE,script)
        val back = ui["back"]
        val info = if (game.mode == SnowboxMode.PALETTE) ui["pause_label"] else ui["cancel"]
        if (game.mode != SnowboxMode.GIF) {
            box(1055f,65f,340f,54f,panel,27f)
            label("↩  $back · $info",1055f,65f,22f,307f)
        }
        val ok = "OK  " + ui["select"]
        val apply = "OK  " + ui["apply"]
        when (game.mode) {
            SnowboxMode.PALETTE -> palette()
            SnowboxMode.OBJECTS -> {
                val p = game.pieces[game.selected]
                val count = ui("number_of",game.selected+1,game.pieces.size)
                hints("◀  "+ui[p.shape.label]+"  ▶",count,"OK  "+ui["edit"],"↓  "+ui["back"])
            }
            SnowboxMode.ACTIONS -> {
                row(game.actions.map { ui[it] },game.action)
                hints("◀  "+ui["actions"]+"  ▶",ok)
            }
            SnowboxMode.TOOLS -> {
                row(game.tools.map { if (it == "save") "GIF · "+ui[it] else ui[it] },game.tool)
                hints("◀  "+ui["tools"]+"  ▶",ok,"↑  "+ui["back"])
            }
            SnowboxMode.PLACE, SnowboxMode.MOVE -> hints("↔  ↕   "+ui["move"],"OK  "+ui["place"],"↩  "+ui["cancel"])
            SnowboxMode.TURN -> hints("↔  ↕   "+ui["turn"],apply)
            SnowboxMode.SIZE -> hints("−  ◀   "+ui["box_size"]+"   ▶  +",checkNotNull(game.draft).scale.toString()+" ×",apply)
            SnowboxMode.COLOR -> {
                box(640f,576f,730f,92f,panel,36f)
                game.palette.forEachIndexed { i,color ->
                    val x = 640f + (i-4.5f)*70f
                    if (color == game.draft?.tint) {
                        paint.color = gold
                        drawCircle(x,576f,35f,paint)
                    }
                    paint.color = ink
                    drawCircle(x,576f,28f,paint)
                    paint.color = color or Color.BLACK
                    drawCircle(x,576f,25f,paint)
                }
                hints("◀  "+ui["color"]+"  ▶",apply)
            }
            SnowboxMode.CAMERA -> hints("↔  ↕   "+ui["box_camera"],apply)
            SnowboxMode.ZOOM -> hints("−  ◀   "+ui["box_zoom"]+"   ▶  +",game.camera.zoom.toString()+" %",apply)
            SnowboxMode.GIF -> hints("GIF · "+ui["save"]+" …")
            else -> Unit
        }
        game.message?.let {
            box(640f,157f,840f,64f,panel,32f)
            label(ui[it],640f,157f,26f,794f)
        }
        Unit
    }
}
