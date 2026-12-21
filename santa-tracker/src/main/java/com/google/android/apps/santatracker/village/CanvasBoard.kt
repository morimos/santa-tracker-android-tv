/* Santa's Canvas, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation, Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import android.util.LruCache
import java.io.DataInputStream
import kotlin.math.*
import kotlin.random.Random

/** Compressed atlas, decoded on demand. A background is separate from the icon cache. */
internal class CanvasArt(assets: AssetManager) {
    val catalog = CanvasCatalog(assets.open("canvas/catalog.tsv"))
    private val bytes = assets.open("canvas/art.bin").use { it.readBytes() }
    private val cache = object : LruCache<String,Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    class Particle(val id: String, val offset: Float, val density: Float, val scale: Float, val rotate: Boolean)
    val sprays = assets.open("canvas/sprays.tsv").bufferedReader().useLines { lines ->
        lines.map { it.split('\t') }.groupBy { it[0] }.mapValues { (_, rows) ->
            rows.flatMap { row -> List(row[6].toInt()) {
                Particle(row[1],row[2].toFloat(),row[3].toFloat(),row[4].toFloat(),row[5] == "1")
            } }
        }
    }
    fun decode(id: String): Bitmap {
        val frame = catalog.frames.getValue(id)
        return checkNotNull(BitmapFactory.decodeByteArray(bytes,frame.offset,frame.length))
    }
    operator fun get(id: String): Bitmap = cache[id] ?: decode(id).also { cache.put(id,it) }
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()
    private var lastTint: Int? = null
    fun draw(c: Canvas, id: String, x: Float, y: Float, width: Float, height: Float,
             rotate: Float = 0f, tint: Int? = null, opacity: Int = 255) {
        if (lastTint != tint) {
            lastTint = tint
            brush.colorFilter = tint?.let { PorterDuffColorFilter(it,PorterDuff.Mode.SRC_IN) }
        }
        brush.alpha = opacity
        rect.set(x-width/2,y-height/2,x+width/2,y+height/2)
        if (rotate != 0f) { c.save(); c.rotate(rotate,x,y) }
        c.drawBitmap(get(id),null,rect,brush)
        if (rotate != 0f) c.restore()
    }
    fun icon(c: Canvas, id: String, x: Float, y: Float, maxSize: Float, tint: Int? = null) {
        val f = catalog.frames.getValue(id)
        val scale = maxSize / max(f.width,f.height)
        draw(c,id,x,y,f.width*scale,f.height*scale,tint=tint)
    }
}

/** Before a gesture modifies a tile, capture that tile once. Undo and redo
 * swap pixels in place, preserving random sprays without replaying the drawing. */
private class CanvasHistory(private val ink: Bitmap) {
    class Change(var scene: String, var snow: Boolean) {
        val tiles = mutableMapOf<Int,IntArray>()
    }
    private val past = ArrayDeque<Change>()
    private val future = ArrayDeque<Change>()
    private var current: Change? = null
    private val temp = IntArray(10000)
    val undo get() = past.isNotEmpty()
    val redo get() = future.isNotEmpty()
    fun begin(scene: String, snow: Boolean) {
        future.clear()
        current = Change(scene,snow)
    }
    fun capture(x: Float, y: Float, w: Float, h: Float) {
        val tiles = current?.tiles ?: return
        val left = max(0, ((x-w-2) / 100).toInt())
        val top = max(0, ((y-h-2) / 100).toInt())
        for (row in top..min(8,((y+h+2)/100).toInt())) {
            for (col in left..min(15,((x+w+2)/100).toInt())) {
                tiles.getOrPut(row*16+col) {
                    IntArray(temp.size).also { ink.getPixels(it,0,100,col*100,row*100,100,100) }
                }
            }
        }
    }
    fun end() {
        val change = current ?: return
        current = null
        past.addLast(change)
        while (past.size > 32 || past.sumOf { it.tiles.size } > 264) past.removeFirst()
    }
    fun swap(back: Boolean, scene: String, snow: Boolean): Change? {
        val change = (if (back) past else future).removeLastOrNull() ?: return null
        val old = Change(change.scene,change.snow)
        change.scene = scene
        change.snow = snow
        for ((key,pixels) in change.tiles) {
            val x = key % 16 * 100
            val y = key / 16 * 100
            ink.getPixels(temp,0,100,x,y,100,100)
            ink.setPixels(pixels,0,100,x,y,100,100)
            temp.copyInto(pixels)
        }
        (if (back) future else past).addLast(change)
        return old
    }
}

/** Original logical coordinates. A transparent drawing always sits above the
 * selected scene. Preview handles are never merged into exported artwork. */
internal class CanvasBoard(val art: CanvasArt, val game: CanvasGame) {
    private val ink = Bitmap.createBitmap(1600,900,Bitmap.Config.ARGB_8888)
    private val layer = Canvas(ink)
    private val history = CanvasHistory(ink)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val clearInk = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    private var sceneId = "scene-none"
    private var scene: Bitmap? = null
    var snow = false
        private set
    val undo get() = history.undo
    val redo get() = history.redo
    private var oldX = 0f
    private var oldY = 0f
    private var next = 0f
    private var light = 0
    private var rolling = false
    private val color get() = art.catalog.colors[game.color]
    private val fraction get() = game.size / 20f
    val diameter: Float get() = when (game.tool) {
        "pencil" -> 5f + fraction*5
        "neon" -> 5f + fraction*10
        "eraser" -> 10f + fraction*90
        "tinsel" -> 328.17f*(.1f+.3f*fraction)
        "icing" -> 382f*(.05f+.15f*fraction)
        "garland" -> 21f*(.5f+2*fraction)
        "bell" -> 384f*(.1f+.2f*fraction)
        "hanging-lights" -> 699f*(.1f+.2f*fraction)
        "string-lights" -> 172f*(.25f+.75f*fraction)
        "spray-color" -> 100f+200*fraction
        else -> when (game.kind) {
            CanvasGroup.ROLLERS -> 25f+125*fraction
            CanvasGroup.SPRAYS -> 50f
            else -> 5f+120*fraction
        }
    }
    fun checkpoint(draft: DrawingDraft) {
        if (!game.dirty && !undo && scene == null && !snow && !restoredInk) return
        draft.save(drawingLayers(listOf(ink)) {
            game.saveControls(it)
            it.writeUTF(sceneId)
            it.writeBoolean(snow)
        })
    }

    // Undo tiles belong to the live session. A restored layer is a new editing baseline.
    private var restoredInk = false
    fun restore(input: DataInputStream) {
        game.restoreControls(input)
        val id = input.readUTF()
        require(id in art.catalog.groups.getValue(CanvasGroup.SCENES))
        background(id)
        snow = input.readBoolean()
        require(input.readBoolean())
        ink.readInk(input)
        restoredInk = true
    }

    private fun background(id: String) {
        if (id == sceneId) return
        sceneId = id
        scene = if (id == "scene-none") null else art.decode(id)
    }
    fun handle(effect: CanvasEffect) {
        when (effect) {
            CanvasEffect.UNDO, CanvasEffect.REDO -> {
                val state = history.swap(effect == CanvasEffect.UNDO,sceneId,snow) ?: return
                background(state.scene)
                snow = state.snow
                game.dirty = true
            }
            CanvasEffect.STAMP, CanvasEffect.SCENE, CanvasEffect.CLEAR, CanvasEffect.SNOW, CanvasEffect.START -> {
                history.begin(sceneId,snow)
                game.dirty = true
                when (effect) {
                    CanvasEffect.START -> {
                        oldX = game.x
                        oldY = game.y
                        light = 0
                        next = 0f
                        rolling = game.kind == CanvasGroup.ROLLERS
                        trace(true)
                        return
                    }
                    CanvasEffect.SCENE -> background(game.selected)
                    CanvasEffect.SNOW -> snow = !snow
                    CanvasEffect.STAMP -> stamp(layer,false)
                    else -> {
                        history.capture(800f,450f,800f,450f)
                        ink.eraseColor(Color.TRANSPARENT)
                        background("scene-none")
                        snow = false
                    }
                }
                history.end()
            }
            else -> if (!game.active) {
                if (rolling) roller(layer,true)
                rolling = false
                history.end()
            } else trace()
        }
    }
    fun stamp(c: Canvas, preview: Boolean) {
        val id = art.catalog.art(game.tool,game.color)
        val frame = art.catalog.frames.getValue(id)
        val scale = when (game.kind) {
            CanvasGroup.STAMPS -> .5f + 4.5f*fraction
            CanvasGroup.SHAPES -> .5f + 8.5f*fraction
            else -> .25f + 1.25f*fraction
        }
        val w = frame.width*scale
        val h = frame.height*scale
        if (!preview) {
            val radius = hypot(w,h)/2
            history.capture(game.x,game.y,radius,radius)
        }
        art.draw(c,id,game.x,game.y,w,h,game.angle.toFloat(),
            if (game.kind == CanvasGroup.SHAPES) color else null,if (preview) 154 else 255)
    }
    private fun roller(c: Canvas, commit: Boolean) {
        val pattern = art[game.tool]
        val dx = game.x-oldX
        val dy = game.y-oldY
        val width = diameter
        val length = max(hypot(dx,dy),1f)
        if (commit) history.capture(oldX+dx/2,oldY+dy/2,abs(dx)/2+width,abs(dy)/2+width)
        val shader = BitmapShader(pattern,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
        shader.setLocalMatrix(Matrix().apply { setScale(width/pattern.height,width/pattern.height) })
        paint.shader = shader
        paint.alpha = 255
        c.save()
        c.translate(oldX,oldY)
        c.rotate(atan2(dy,dx)*180f/PI.toFloat())
        c.drawRect(0f,-width/2,length,width/2,paint)
        c.restore()
        paint.shader = null
    }
    private fun line(width: Float, tint: Int) {
        paint.color = tint
        paint.strokeWidth = width
        layer.drawLine(oldX,oldY,game.x,game.y,paint)
        if (oldX == game.x && oldY == game.y) layer.drawCircle(game.x,game.y,width/2,paint)
    }
    fun trace(start: Boolean = false) {
        if (!game.active || rolling) return
        val dx = game.x-oldX
        val dy = game.y-oldY
        val len = hypot(dx,dy)
        if (len == 0f && !start) return
        val d = diameter
        val cord = game.tool == "bell" || game.tool.endsWith("lights") || game.tool == "garland"
        val radius = if (game.tool == "neon") d*2 else d/2
        if (cord || game.tool == "marker" || game.tool == "neon" || game.tool == "eraser") {
            history.capture(oldX+dx/2,oldY+dy/2,abs(dx)/2+radius,abs(dy)/2+radius)
        }
        when (game.tool) {
            "marker" -> line(d,color)
            "neon" -> {
                line(d*3,color and 0xffffff or 0x1b000000)
                line(d*2,color and 0xffffff or 0x45000000)
                line(d,color)
                line(d*.48f,Color.WHITE)
            }
            "eraser" -> {
                paint.xfermode = clearInk
                line(d,Color.WHITE)
                paint.xfermode = null
            }
            else -> {
                if (cord) line(4f,0xff264451.toInt())
                val spacing = when (game.tool) {
                    "bell" -> d
                    "hanging-lights" -> d*.54f
                    "string-lights" -> d*.85f
                    "garland" -> d*.94f
                    "tinsel" -> d*.21f
                    "spray-color" -> d*.13f
                    "spray-snow" -> 6f
                    else -> if (game.kind == CanvasGroup.SPRAYS) 27f else max(1f,d*.1f)
                }
                while (next <= len) {
                    val f = if (len == 0f) 0f else next/len
                    dab(oldX+dx*f,oldY+dy*f,d)
                    next += spacing
                }
                next -= len
            }
        }
        oldX = game.x
        oldY = game.y
    }
    private fun jitter(amount: Float) = (Random.nextFloat()*2-1)*amount
    private fun dab(x: Float, y: Float, d: Float) {
        val tool = game.tool
        when {
            tool == "spray-snow" -> {
                history.capture(x,y,56f,56f)
                paint.color = Color.WHITE
                repeat(5) {
                    paint.alpha = Random.nextInt(204,256)
                    layer.drawCircle(x+jitter(50f),y+jitter(50f),Random.nextFloat()*5,paint)
                }
            }
            tool == "spray-color" -> {
                history.capture(x,y,d,d)
                art.draw(layer,"texture-spray",x,y,d,d,jitter(180f),color,110)
            }
            game.kind == CanvasGroup.SPRAYS -> {
                val item = art.sprays.getValue(tool).random()
                if (next != 0f && Random.nextFloat() > item.density) return
                val frame = art.catalog.frames.getValue(item.id)
                val px = x+jitter(item.offset)
                val py = y+jitter(item.offset)
                val w = frame.width*item.scale
                val h = frame.height*item.scale
                val radius = hypot(w,h)/2
                history.capture(px,py,radius,radius)
                art.draw(layer,item.id,px,py,w,h,if (item.rotate) jitter(180f) else 0f)
            }
            tool == "bell" || tool.endsWith("lights") -> {
                val suffix = when (tool) {
                    "string-lights" -> (1+light++ % 4).toString()
                    "hanging-lights" -> Random.nextInt(1,4).toString()
                    else -> ""
                }
                val id = "texture-$tool$suffix"
                val frame = art.catalog.frames.getValue(id)
                val h = if (tool == "hanging-lights") frame.height*d/699 else d
                val w = frame.width*h/frame.height
                history.capture(x,y+h/2,w/2,h/2)
                art.draw(layer,id,x,y+h/2,w,h)
            }
            else -> {
                val plain = tool == "pencil" || tool == "crayon" || tool == "paintbrush"
                val w = if (tool == "tinsel") d*.833f else d
                history.capture(x,y,d,d)
                art.draw(layer,"texture-$tool",x,y,w,d,if (tool == "garland") 0f else jitter(180f),
                    if (plain) color else null,if (tool == "crayon") 135 else 255)
            }
        }
    }

    private val flakes = List(60) { floatArrayOf(Random.nextFloat()*1600,Random.nextFloat()*900,
        2f+Random.nextFloat()*8, 24f+Random.nextFloat()*60) }
    private var seconds = 0f
    fun render(c: Canvas, dt: Float) {
        c.drawColor(Color.WHITE)
        scene?.let { c.drawBitmap(it,0f,0f,null) }
        c.drawBitmap(ink,0f,0f,null)
        if (rolling) roller(c,false)
        if (snow) {
            seconds = (seconds+dt)%1800
            paint.color = 0xdcffffff.toInt()
            for ((x,y,r,speed) in flakes) {
                c.drawCircle(x+sin(seconds+r)*16,(y+seconds*speed)%920-10,r,paint)
            }
        }
    }
}
