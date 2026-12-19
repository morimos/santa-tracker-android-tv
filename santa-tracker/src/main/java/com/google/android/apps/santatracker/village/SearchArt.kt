/* Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Apache-2.0. Native TV adaptation of Santa Search. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.util.concurrent.Executors
import kotlin.math.*

private fun ByteArray.decode(frame: SearchFrame, sample: Int = 1): Bitmap = checkNotNull(
    BitmapFactory.decodeByteArray(this,frame.offset,frame.length,BitmapFactory.Options().apply {
        inSampleSize = sample
    })
)

internal class SearchArt(assets: AssetManager) {
    private val frames = SearchFrame.read(assets.open("search/ui.tsv")).associateBy { it.id }
    private val data = assets.open("search/ui.bin").use { it.readBytes() }
    private val images = mutableMapOf<String,Bitmap>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dest = RectF()
    fun draw(c: Canvas, id: String, x: Float, y: Float, width: Float, height: Float, alpha: Int = 255) {
        val frame = frames.getValue(id)
        val bitmap = images.getOrPut(id) { data.decode(frame) }
        val scale = min(width/frame.w,height/frame.h)/2
        val w = frame.w*scale
        val h = frame.h*scale
        dest.set(x-w,y-h,x+w,y+h)
        p.alpha = alpha
        c.drawBitmap(bitmap,null,dest,p)
    }
}

/** At 4x a complete decoded map would occupy 56 MiB. Keep an overview on
 * screen while the one worker decodes only the visible higher-resolution tiles. */
internal class SearchPicture(
    assets: AssetManager, private val game: SearchGame, private val redraw: () -> Unit
) : AutoCloseable {
    private val map = game.map
    private val data = assets.open("search/"+map.id+".bin").use { it.readBytes() }
    private val base = data.decode(map.base)
    private val people = List(6) { data.decode(game.spot(it)) }
    private val cache = object : LruCache<Int,Bitmap>(22 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap) = value.allocationByteCount
    }
    private val pending = mutableSetOf<Int>()
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var needed = emptySet<Int>()
    @Volatile private var closed = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target = RectF()

    private fun queue(id: Int, f: SearchFrame, sample: Int) {
        if (closed || !pending.add(id)) return
        worker.execute {
            val tile = if (!closed && id in needed) data.decode(f,sample) else null
            main.post {
                pending.remove(id)
                if (!closed && id in needed) {
                    if (tile != null) cache.put(id,tile)
                    redraw()
                }
            }
        }
    }
    fun draw(c: Canvas, cx: Float, cy: Float, zoom: Float, hit: Float) {
        val scale = zoom*SearchGame.SCALE
        c.save()
        c.clipRect(80f,0f,1520f,810f)
        c.translate(800f,405f)
        c.scale(scale,scale)
        c.translate(-cx,-cy)
        p.alpha = 255
        target.set(0f,0f,5120f,2880f)
        c.drawBitmap(base,null,target,p)
        if (zoom > 1.18f) {
            val sample = if (zoom <= 2.5f) 2 else 1
            val left = ((cx-720/scale)/512).toInt().coerceIn(0,9)
            val right = ((cx+720/scale)/512).toInt().coerceIn(0,9)
            val top = ((cy-405/scale)/480).toInt().coerceIn(0,5)
            val bottom = ((cy+405/scale)/480).toInt().coerceIn(0,5)
            val visible = mutableSetOf<Int>()
            for (row in top..bottom) for (col in left..right) visible.add(row*10+col+60*sample)
            needed = visible
            for (id in visible) {
                val frame = map.tiles[id%60]
                val tile = cache[id]
                if (tile == null) queue(id,frame,sample)
                else {
                    target.set(frame.x.toFloat(),frame.y.toFloat(),(frame.x+frame.w).toFloat(),(frame.y+frame.h).toFloat())
                    c.drawBitmap(tile,null,target,p)
                }
            }
        } else needed = emptySet()
        for (i in people.indices) {
            val gone = game.found(i)
            if (gone && (i != game.lastFound || hit >= 1f)) continue
            val frame = game.spot(i)
            val lift = if (gone && !(map.id == "secretlab" && frame.id == "SANTA-6"))
                abs(sin(hit*PI.toFloat()*2))*frame.h*.22f else 0f
            p.alpha = if (gone) (255*(1-hit*hit)).toInt().coerceIn(0,255) else 255
            target.set(frame.x.toFloat(),frame.y-lift,(frame.x+frame.w).toFloat(),frame.y+frame.h-lift)
            c.drawBitmap(people[i],null,target,p)
        }
        c.restore()
    }
    override fun close() {
        closed = true
        worker.shutdownNow()
        cache.evictAll()
    }
}
