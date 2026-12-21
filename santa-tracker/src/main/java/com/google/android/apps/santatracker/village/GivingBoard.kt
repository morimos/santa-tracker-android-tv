/* Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Apache-2.0. Native TV adaptation of Season of Giving. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import android.util.LruCache
import java.io.DataInputStream
import kotlin.math.min

/** Only edited ornaments allocate a 768² drawing. The original black guides
 * stay on top even when the white eraser crosses them. */
internal class GivingBoard(assets: AssetManager, muted: Boolean) {
    val catalog = GivingCatalog(assets.open("giving/catalog.tsv"))
    val game = GivingGame(catalog,muted)
    private val data = assets.open("giving/art.bin").use { it.readBytes() }
    private val sprites = object : LruCache<String,Bitmap>(16*1024*1024) {
        override fun sizeOf(key: String,value: Bitmap) = value.allocationByteCount
    }
    private val drawings = arrayOfNulls<Bitmap>(catalog.motifs.size)
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val circle = Path()
    private val curve = Path()
    private val rect = RectF()
    private var layer: Canvas? = null
    private var lastX = 0f
    private var lastY = 0f
    private var midpointX = 0f
    private var midpointY = 0f

    fun checkpoint(draft: DrawingDraft) {
        if (drawings.any { it != null }) draft.save(drawingLayers(drawings.asList(), game::saveControls))
    }

    fun restore(input: DataInputStream) {
        game.restoreControls(input)
        for (i in drawings.indices) {
            if (input.readBoolean()) {
                drawings[i] = Bitmap.createBitmap(768,768,Bitmap.Config.ARGB_8888).apply { readInk(input) }
            }
        }
    }

    private fun image(id: String, thumbnail: Boolean): Bitmap {
        val key = if (thumbnail) "small-$id" else id
        return sprites[key] ?: run {
            val f = catalog.frames.getValue(id)
            val opts = BitmapFactory.Options().apply { inSampleSize = if (thumbnail) 4 else 1 }
            checkNotNull(BitmapFactory.decodeByteArray(data,f.offset,f.length,opts)).also { sprites.put(key,it) }
        }
    }
    fun art(c: Canvas, id: String, x: Float, y: Float, w: Float, h: Float, alpha: Int = 255,
            exact: Boolean = false, thumbnail: Boolean = false) {
        val bitmap = image(id,thumbnail)
        val factor = min(w/bitmap.width,h/bitmap.height)
        val rw = (if (exact) w else bitmap.width*factor)/2
        val rh = (if (exact) h else bitmap.height*factor)/2
        rect.set(x-rw,y-rh,x+rw,y+rh)
        filter.alpha = alpha
        c.drawBitmap(bitmap,null,rect,filter)
    }

    private fun begin() {
        val picture = drawings[game.index] ?: Bitmap.createBitmap(768,768,Bitmap.Config.ARGB_8888)
            .also { drawings[game.index] = it }
        lastX = game.x
        lastY = game.y
        midpointX = lastX
        midpointY = lastY
        brush.color = game.ink
        brush.strokeWidth = game.strokeWidth
        layer = Canvas(picture).apply {
            translate(384f,384f)
            scale(768f/560,768f/560)
            brush.style = Paint.Style.FILL
            drawCircle(lastX,lastY,game.strokeWidth/2,brush)
            brush.style = Paint.Style.STROKE
        }
    }
    fun trace() {
        val canvas = layer ?: return
        if (game.x == lastX && game.y == lastY) return
        curve.rewind()
        curve.moveTo(midpointX,midpointY)
        midpointX = (game.x+lastX)/2
        midpointY = (game.y+lastY)/2
        curve.quadTo(lastX,lastY,midpointX,midpointY)
        canvas.drawPath(curve,brush)
        lastX = game.x
        lastY = game.y
    }
    fun stop() {
        layer?.drawLine(midpointX,midpointY,lastX,lastY,brush)
        layer = null
        game.stop()
    }
    fun key(input: GivingInput): GivingEffect {
        val effect = game.key(input)
        if (!game.drawing && layer != null) stop()
        when (effect) {
            GivingEffect.START -> begin()
            GivingEffect.MOVE -> trace()
            GivingEffect.CLEAR -> drawings[game.index] = null
            else -> Unit
        }
        return effect
    }

    fun ornament(c: Canvas, index: Int, x: Float, y: Float, diameter: Float,
                 thumbnail: Boolean = false, preview: Float = 0f) {
        val id = catalog.motifs[index]
        val r = diameter/2
        val picture = drawings[index]
        c.save()
        circle.rewind()
        circle.addCircle(x,y,r,Path.Direction.CW)
        c.clipPath(circle)
        c.drawColor(Color.WHITE)
        if (picture != null) {
            rect.set(x-r,y-r,x+r,y+r)
            filter.alpha = 255
            c.drawBitmap(picture,null,rect,filter)
        } else if (preview > 0) {
            // The original hover illustration slides under the line art until the first stroke.
            val h = diameter*280f/300
            val w = h*271/330
            art(c,"hover-$id",x-r+w/2-diameter*.67f*(1-preview),y-r+h/2-diameter*.57f*(1-preview),
                w,h,(preview*255).toInt())
        }
        art(c,id,x,y,diameter,diameter,thumbnail=thumbnail)
        c.restore()
    }

    /** Original desktop wallpaper arrangement, without promotional text, logos or links. */
    fun capture(): Bitmap {
        val bitmap = Bitmap.createBitmap(1920,1080,Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.drawColor(0xff388e3c.toInt())
        val d = 620f
        val w = d*1.0735f
        val h = d*1.5068f
        val x = 960f-w/2
        val y = 540f-h/2
        ornament(c,game.index,x+w*.0342f+d/2,y+h*.3119f+d/2,d)
        val shadowW = w*1.0631f
        val shadowH = h*1.0881f
        art(c,"download-ornament",x+shadowW/2,y+shadowH/2,shadowW,shadowH,exact=true)
        return bitmap
    }
}
