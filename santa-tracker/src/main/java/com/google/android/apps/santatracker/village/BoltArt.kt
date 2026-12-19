/* Google Santa Tracker Build & Bolt, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import kotlin.math.*

/** The scene is 28 × 16 units. Cache the static floor and terrain once per level. */
internal class BoltArt(private val context: Context, redraw: () -> Unit) {
    private val bitmaps = mutableMapOf<String,Bitmap>()
    private val animations = mutableMapOf<String,LottieDrawable>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dest = RectF()
    private var terrain: Bitmap? = null
    private var cached: BoltLevel? = null
    private val unit = 46.5f

    init {
        for (actor in listOf("players/a","players/b","penguin")) {
            for (side in listOf("front","back","side")) {
                val key = "$actor/$side"
                LottieCompositionFactory.fromAsset(context.applicationContext,"bolt/$key.json")
                    .addFailureListener { android.util.Log.e("BuildBolt",key,it) }
                    .addListener { composition ->
                        animations[key] = LottieDrawable().apply {
                            enableMergePathsForKitKatAndAbove(true)
                            setComposition(composition)
                        }
                        redraw()
                    }
            }
        }
    }

    private fun bitmap(name: String) = bitmaps.getOrPut(name) {
        context.assets.open("bolt/$name.png").use { requireNotNull(BitmapFactory.decodeStream(it)) }
    }

    fun image(c: Canvas, name: String, x: Float, y: Float, w: Float, h: Float = w,
              fit: Boolean = true, flip: Boolean = false) {
        val b = bitmap(name)
        val scale = min(w/b.width,h/b.height)
        val halfW = if (fit) b.width*scale*.5f else w*.5f
        val halfH = if (fit) b.height*scale*.5f else h*.5f
        dest.set(x-halfW,y-halfH,x+halfW,y+halfH)
        if (flip) { c.save(); c.scale(-1f,1f,x,y) }
        c.drawBitmap(b,null,dest,paint)
        if (flip) c.restore()
    }

    private fun actor(c: Canvas, name: String, frame: Int, x: Float, y: Float, size: Float, flip: Boolean) {
        val animation = animations[name] ?: return
        animation.frame = frame
        val scale = size / max(animation.intrinsicWidth,animation.intrinsicHeight)
        c.save()
        c.translate(x,y)
        c.scale(if (flip) -scale else scale,scale)
        c.translate(-animation.intrinsicWidth*.5f,-animation.intrinsicHeight*.5f)
        animation.setBounds(0,0,animation.intrinsicWidth,animation.intrinsicHeight)
        animation.draw(c)
        c.restore()
    }

    private fun tile(c: Canvas, kind: String, x: Float, y: Float, w: Float, h: Float) {
        val step = if (kind == "platform") .5f else 1f
        var dy = 0f
        while (dy < h) {
            val bottom = if (kind == "wall") 3f else step
            val row = when {
                dy == 0f -> "top"
                dy == h-bottom -> "bottom"
                kind == "pit" && dy == 2f -> "middle1"
                else -> "middle"
            }
            val height = when {
                row == "top" && kind == "pit" -> 2f
                row == "bottom" -> bottom
                else -> step
            }
            var dx = 0f
            while (dx < w) {
                val end = dx == w-step
                val side = end || dx == 0f
                val part = when {
                    kind == "pit" && side -> row + if (end) "_right" else "_left"
                    side -> row + "_side"
                    row == "middle1" -> "middle_middle"
                    kind == "wall" && row == "bottom" -> "bottom_middle_" + (1+dx.toInt()%2)
                    kind == "platform" && row != "bottom" -> "middle"
                    row == "middle" && kind == "wall" -> "middle"
                    else -> row + "_middle"
                }
                image(c,"$kind/${kind}_$part",x+dx+step/2,y+dy+height/2,
                    step+.012f,height+.012f,false,end && kind != "pit")
                dx += step
            }
            dy += height
        }
    }

    private fun surface(c: Canvas, level: BoltLevel) {
        c.drawColor(0xffd97951.toInt())
        paint.color = 0xfff9d231.toInt()
        c.drawRect(0f,0f,28f,16f,paint)
        for (i in 0..13) for (j in 0..7)
            image(c,"floor/floor_tile",2*i+1f,2*j+1f,2.01f)
        image(c,"world-edges-top",14f,5.824f,40.32f)
        for (p in level.pits) tile(c,"pit",p.x,p.y,p.w,p.h)
        for (r in level.ice) {
            paint.color = 0xff607e99.toInt()
            c.drawRect(r.x,r.y,r.x+r.w,r.y+r.h,paint)
            paint.color = 0xff55befd.toInt()
            c.drawRect(r.x,r.y,r.x+r.w-.06f,r.y+r.h-.06f,paint)
            image(c,"ice/shine",r.x+r.w/2,r.y+r.h/2,r.w,r.h,false)
        }
        for (r in level.walls) tile(c,"wall",r.x,r.y,r.w,r.h)
        for (t in level.tables) {
            val r = t.area
            val side = if (r.w == 2f) "side" else "front"
            for (name in listOf("tables/table0${t.style}_$side","tables/toys/$side/${level.toy}/${t.part}"))
                image(c,name,r.x+r.w/2,r.y+r.h/2,r.w*2,r.h*2)
        }
    }

    private fun fence(c: Canvas, level: BoltLevel, r: BoltRect) {
        val side = r.w == 0f
        val name = when {
            side && r.copy(y=r.y-1) !in level.fences -> "side_roundtop"
            side -> "side_bottom"
            r.copy(x=r.x-1) !in level.fences -> "front_left"
            r.copy(x=r.x+1) !in level.fences -> "front_right"
            else -> "front_middle"
        }
        image(c,"fences/fence_$name",r.x + if (side) -.5f else .5f,
            r.y + if (side) .5f else -.5f,1.015f)
    }

    private fun gift(c: Canvas, g: BoltGame, b: BoltBox, index: Int) {
        val x = b.area.x+1
        val y = b.area.y+1
        val middle = b.side && b.middle && g.two
        val style = if (middle) "side/middle" else if (b.side) "side/bottom" else "front"
        val owner = if (b.owner == 0) "a" else "b"
        val variant = index % (if (middle) 2 else 3) + 1
        image(c,"present-boxes/$style/$variant",x,y,2f,2f,true,b.flipped)
        val closed = g.isClosed(b)
        val dx = if (!b.side) 0f else if (b.flipped) .7f else -.7f
        val dy = if (b.side) -.34f else -.40f
        val art = if (closed) "presents" else "boxes"
        image(c,"present-boxes/$art/$owner",x+dx,y+dy,2f,if (closed) 1.1f else 2f,true,b.flipped)
    }

    private fun elf(c: Canvas, g: BoltGame, e: BoltElf) {
        val key = if (e.id == 0) "a" else "b"
        val side = when (e.face) {
            BoltKey.UP -> "back"
            BoltKey.DOWN -> "front"
            else -> "side"
        }
        val held = e.inventory.isNotEmpty()
        val frame = when {
            held && g.frame-e.heldSince < 8 -> 32 + g.frame-e.heldSince
            held && e.walking -> 48 + g.frame%16
            held -> 72
            e.walking -> 8 + g.frame%16
            else -> 1
        }
        val x = e.x+.5f
        val y = e.y+.5f
        c.save()
        if (e.falling > 0) {
            c.scale(e.falling/30f,e.falling/30f,x,y)
            c.rotate((30-e.falling)*8f,x,y)
        }
        if (e.wrong > 0) c.translate(sin(e.wrong*1.6f)*.1f,0f)
        actor(c,"players/$key/$side",frame,x,e.y,2f,e.face == BoltKey.LEFT)
        if (held) {
            val full = e.inventory.size == g.level.parts
            val lift = if (e.flash > 0) .28f*sin(e.flash*PI.toFloat()/15) else 0f
            if (full) image(c,"toys/${g.level.toy}/full",x,e.y-1.18f-lift,1.28f)
            else e.inventory.forEachIndexed { i, part ->
                val offset = (i-(e.inventory.size-1)*.5f)*.62f
                image(c,"toys/${g.level.toy}/$part",x+offset,e.y-1.06f-lift,.86f)
            }
        }
        c.restore()
    }

    private fun world(c: Canvas) {
        c.translate(800-14*unit,450-8*unit)
        c.scale(unit,unit)
    }

    fun board(c: Canvas, g: BoltGame) {
        if (cached !== g.level) {
            val base = terrain ?: Bitmap.createBitmap(VW,VH,Bitmap.Config.ARGB_8888)
            val layer = Canvas(base)
            world(layer)
            surface(layer,g.level)
            terrain = base
            cached = g.level
        }
        c.drawBitmap(requireNotNull(terrain),0f,0f,paint)
        c.save()
        world(c)
        for (s in g.sliders) if (!s.track.penguin)
            tile(c,"platform",s.x,s.y,s.track.area.w,s.track.area.h)
        for (e in g.elves) {
            val p = g.level.starts[e.id]
            image(c,"players/"+(if (e.id == 0) "a" else "b")+"/spawn",p.first+.5f,p.second+.5f,1.48f)
        }
        g.boxes.forEachIndexed { i,b -> gift(c,g,b,i) }
        for (s in g.sliders) if (s.track.penguin) {
            val dir = if (!s.track.vertical) "side" else if (s.reversing) "back" else "front"
            actor(c,"penguin/$dir",g.frame*24/60%13,s.x+.5f,s.y+.25f,1.5f,
                !s.track.vertical && s.reversing)
        }
        for (e in g.elves) elf(c,g,e)
        for (r in g.level.fences) fence(c,g.level,r)
        image(c,"world-edges-bottom",14f,5.824f,40.32f)
        c.restore()
    }
}
