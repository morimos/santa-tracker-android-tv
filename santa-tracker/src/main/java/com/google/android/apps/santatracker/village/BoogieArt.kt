/* Google Santa Tracker Code Boogie. Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.LruCache
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.min
import kotlin.random.Random

/** Source sheets exceed some TVs' maximum texture size. The importer tiles them in six columns.
 * Keep just the current and upcoming poses decoded instead of unpacking the full two casts. */
internal class BoogieArt(context: Context) : AutoCloseable {
    private data class Sheet(val start: Int, val size: Int, val x: Int, val y: Int)
    private val catalog = context.assets.open("boogie/index.tsv").bufferedReader().use { reader ->
        reader.readLines().associate { line ->
            val p = line.split('\t')
            p[0] to Sheet(p[1].toInt(),p[2].toInt(),p[5].toInt(),p[6].toInt())
        }
    }
    private val data = context.assets.open("boogie/art.bin").use { it.readBytes() }
    private val art = mutableMapOf<String,Bitmap>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val dest = RectF()
    private val cache = object : LruCache<String,Bitmap>(40 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val loading = ConcurrentHashMap.newKeySet<String>()
    private val decoder = Executors.newSingleThreadExecutor()
    private val tiles = IntArray(9) { it+1 }
    private var lastBeat = -1
    @Volatile private var closed = false

    private fun decode(key: String): Bitmap {
        val s = catalog.getValue(key)
        return checkNotNull(BitmapFactory.decodeByteArray(data,s.start,s.size))
    }

    private fun request(key: String): Bitmap? {
        cache.get(key)?.let { return it }
        if (!closed && loading.add(key)) decoder.execute {
            try {
                if (!closed) {
                    val frame = decode(key)
                    frame.prepareToDraw()
                    if (!closed) cache.put(key,frame)
                }
            } finally { loading.remove(key) }
        }
        return null
    }

    init {
        request("red/idle_0")
        request("green/idle_0")
    }

    override fun close() {
        closed = true
        decoder.shutdownNow()
        cache.evictAll()
        art.clear()
    }

    /** Fit the illustration around its center. */
    fun draw(c: Canvas, key: String, x: Float, y: Float, w: Float, h: Float, alpha: Int = 255) {
        val picture = art.getOrPut(key) { decode(key) }
        val scale = min(w/picture.width,h/picture.height)
        val a = picture.width*scale*.5f
        val b = picture.height*scale*.5f
        dest.set(x-a,y-b,x+a,y+b)
        paint.alpha = alpha
        c.drawBitmap(picture,null,dest,paint)
    }

    // One beat consists of twelve source frames, including on the faster stages.
    private fun figure(c: Canvas, color: String, move: String, frame: Int, x: Float, y: Float, scale: Float) {
        val name = "$color/${move}_${frame/24}"
        val actor = request(name) ?: return
        val size = catalog.getValue(name)
        val width = actor.width/6
        val height = actor.height/if (move == "idle" || frame >= 96) 2 else 4
        val left = frame%6 * width
        val top = frame%24/6 * height
        source.set(left,top,left+width,top+height)
        val X = x+scale*size.x
        val Y = y+scale*size.y
        dest.set(X,Y,X+width*scale,Y+height*scale)
        paint.alpha = 255
        c.drawBitmap(actor,source,dest,paint)
    }

    private fun preload(game: BoogieGame, ahead: Int) {
        val item = if (game.running) game.routine.getOrNull(game.bar + ahead/48) else null
        val n = ahead%48/24 + if (item?.continuation == true) 2 else 0
        fun next(color: String, step: String?) {
            request(if (step == null || step == "idle") "$color/idle_0" else "$color/${step}_$n")
        }
        if (!game.freestyle) next("red",item?.dancer)
        next("green",item?.teacher)
    }

    /** 910 × 819 crop of the original 1600 × 900 stage. */
    fun stage(c: Canvas, game: BoogieGame) {
        val stage = game.lesson.stage
        val tick = game.beat.toInt()
        draw(c,"stage$stage",1145f,409.5f,910f,819f)
        if (stage == 3) {
            if (tick != lastBeat) {
                lastBeat = tick
                tiles.shuffle(Random(tick))
            }
            repeat(4) { draw(c,"light${tiles[it]}",1145f,409.5f,910f,819f) }
        }
        if (stage >= 2) {
            for (i in 0..1) {
                val x = if (i == 0) 937f else 1353f
                draw(c,"ceiling",x,227f,810f,455f)
                val beam = if (!game.performing) "ceiling-light"
                    else if ((tick/2+i)%2 == 0) "ceiling-light--red" else "ceiling-light--green"
                if (!game.performing || i == tick%2) draw(c,beam,x,227f,810f,455f)
            }
        }
        val item = game.current
        val step = (game.beat%4*12).toInt()
        val f = if (item == null || item.teacher == "idle") step%12 else if (item.continuation) step+48 else step
        if (!game.freestyle) {
            val watch = game.running && game.demo
            figure(c,"red",item?.dancer ?: "idle",f,if (watch) 935f else 982f,if (watch) 554f else 631f,
                if (watch) .76f else .94f)
        }
        val x = when {
            game.freestyle -> 1145f
            game.running && game.demo -> 1198f
            else -> 1308f
        }
        figure(c,"green",item?.teacher ?: "idle",f,x,631f,if (game.freestyle) 1.08f else .94f)
        preload(game,step+24)
    }
}
