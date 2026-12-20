/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.animation.PathInterpolator
import org.json.JSONArray
import org.json.JSONObject

/** All artwork is loaded from the APK. Coordinates use a 1600 × 900 viewport. */
internal class DorfArt(private val ctx: Context) {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
    private val filter = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val overlay = Paint(filter)
    private val target = RectF()
    private val sky = VillageSky()
    private val cloudFiles = Array(3) { "cloud_$it.webp" }
    private val elfBands = villageElfBands()
    private val ease = PathInterpolator(.42f,0f,.58f,1f)
    private val blue = Paint().apply {
        shader = LinearGradient(0f,0f,0f,1050f,intArrayOf(0xff00c1f2.toInt(),0xffb4e5e6.toInt(),0xfffff8bd.toInt()),
            floatArrayOf(0f,.1771f,.4167f), Shader.TileMode.CLAMP)
    }
    private fun text(path:String) = ctx.assets.open("dorf/"+path).bufferedReader().use { it.readText() }
    private fun load(file:String) = cache.getOrPut(file) {
        ctx.assets.open("dorf/"+file).use { requireNotNull(BitmapFactory.decodeStream(it)) { file } }
    }

    private class Actor(o:JSONObject) {
        val name = o.getString("name")
        val layer = o.getInt("layer")
        val x = o.getInt("x")
        val y = o.getInt("y")
        val w = o.getInt("w")
        val h = o.getInt("h")
        val duration = o.getInt("duration")
        val delay = o.getInt("delay")
        val eased = o.getBoolean("ease")
        val frames = o.getJSONArray("frames").let { seq ->
            Array(seq.length()) { i -> FloatArray(5) { seq.getJSONArray(i).getDouble(it).toFloat() } }
        }
        val file = name+".webp"
    }
    private val actors = JSONArray(text("motion.json")).let { a -> List(a.length()){Actor(a.getJSONObject(it))} }
    private val sections = listOf("movies_0.png","movies_divider.webp","transithub_0.png","hub_divider.webp",
        "sciencelab_0.webp","science_divider.webp")
    fun prepare() {
        listOf("sky.webp","layer3.webp","layer4.webp","elfchair-wheel.webp","ornament.webp",
            "divider.webp","family.png").forEach { load(it) }
        cloudFiles.forEach { load(it) }
        actors.forEach { load(it.file) }
    }
    fun prepareSections() {
        for (file in listOf("playroom_0.webp", "playroom_2.webp", "playroom_divider.webp")) load(file)
        sections.forEach { load(it) }
        (films + pictureCards).forEach { load(it.asset+".png") }
    }

    fun prepareWorkshop() {
        for (file in listOf("toymaking_0.webp", "toymaking_4.webp", "toy_divider.webp")) load(file)
    }

    fun prepareFinale() {
        load("footer_0.webp")
        load("bg_finalscore.webp")
        load("penguin_swim_banner.webp")
        collectionCards.forEach { load(it.asset + ".webp") }
    }

    fun collectionIcon(stop: Stop): Bitmap? = cache[stop.asset + ".webp"]
    fun prepareGym() {
        load("gym_0.webp")
        load("gym_divider.webp")
    }

    fun prepareDisco() {
        load("disco_0.webp")
        load("disco_divider.webp")
    }

    fun prepareWrapping() {
        for (layer in listOf("0", "3", "divider")) load("wrapping_$layer.webp")
    }

    fun prepareGreenhouse() {
        for (layer in listOf("0", "3")) load("greenhouse_$layer.png")
        load("greenhouse_divider.webp")
    }

    fun prepareNursery() {
        load("nursery_0.webp")
        load("nursery_divider.webp")
    }

    fun prepareKitchen() {
        for (layer in listOf("0", "2", "4", "divider")) load("kitchen_$layer.webp")
    }

    fun image(c:Canvas,key:String,x:Float,y:Float,w:Float,h:Float,cover:Boolean=false) {
        val bmp = load(key)
        target.set(x,y,x+w,y+h)
        if(cover) {
            val scale = maxOf(w/bmp.width,h/bmp.height)
            target.inset((w-bmp.width*scale)*.5f,(h-bmp.height*scale)*.5f)
        }
        c.drawBitmap(bmp,null,target,filter)
    }

    private fun moving(c:Canvas, a:Actor, time:Long, animate:Boolean) {
        c.save()
        if(a.name.startsWith("waterspout")) c.clipRect(745,607,862,739)
        c.translate(a.x+a.w/2f, a.y+a.h/2f)
        if (a.duration>0 && time>=a.delay) {
            val pos = ((time-a.delay)%a.duration).toFloat()/a.duration
            var k=1
            while(k<a.frames.lastIndex && a.frames[k][0]<pos) k++
            val lo=a.frames[k-1]
            val hi=a.frames[k]
            val t=(pos-lo[0])/(hi[0]-lo[0])
            val m=if(a.eased) ease.getInterpolation(t) else t
            fun sample(i:Int)=lo[i]+(hi[i]-lo[i])*m
            c.translate(sample(1),sample(2))
            c.rotate(sample(3))
            val scale = sample(4)
            c.scale(scale,scale)
        }
        c.translate(-a.w/2f,-a.h/2f)
        image(c,a.file,0f,0f,a.w.toFloat(),a.h.toFloat())
        if (a.name == "elf-glitch") drawElfBands(c, a, villageElfPhase(time, animate))
        if(a.name=="elfchair") {
            c.rotate((time%500)*.72f,35f,55f)
            image(c,"elfchair-wheel.webp",20f,40f,30f,30f)
        }
        c.restore()
    }

    private fun drawElfBands(c: Canvas, actor: Actor, phase: Float) {
        val w = actor.w.toFloat()
        val h = actor.h.toFloat()
        if (phase < 0f || c.quickReject(0f, 0f, w, h)) return
        val elf = load(actor.file)
        target.set(0f, 0f, w, h)
        for (band in elfBands) {
            band.sample(phase)
            if (band.top == band.bottom) continue
            c.save()
            c.translate(band.dx, band.dy)
            val mirrored = band.dy != 0f
            if (mirrored) c.scale(-1f, -1f, w / 2f, h / 2f)
            c.clipRect(0f, band.top * h, w, band.bottom * h)
            overlay.alpha = if (mirrored) 68 else 132
            c.drawBitmap(elf, null, target, overlay)
            c.restore()
        }
    }

    private val star = Paint(Paint.ANTI_ALIAS_FLAG).apply {color=Color.WHITE}
    private val sparkle=Path().apply {
        moveTo(0f,-1f)
        lineTo(.11f,-.11f); lineTo(1f,0f); lineTo(.11f,.11f)
        lineTo(0f,1f); lineTo(-.11f,.11f); lineTo(-1f,0f); lineTo(-.11f,-.11f)
        close()
    }
    private fun drawSky(c: Canvas, time: Long, animate: Boolean) {
        if (c.quickReject(0f, 0f, VillageSky.WIDTH, VillageSky.HORIZON)) return
        sky.advance(time, animate)
        c.save()
        c.clipRect(0f, 0f, VillageSky.WIDTH, VillageSky.HORIZON)
        c.drawRect(0f, 0f, VillageSky.WIDTH, VillageSky.HORIZON, blue)
        for(i in 0 until 36 step 4) {
            val x=(i*149+33)%1600
            val y=(i*i*73+21)%212
            star.alpha = if (animate) (135 + 90 * kotlin.math.sin(time * .001 + i)).toInt() else 160
            c.save()
            c.translate(x.toFloat(),y.toFloat())
            val r=8f+i%9
            c.scale(r,r)
            c.drawPath(sparkle,star)
            c.restore()
        }
        for (flake in sky.flakes) {
            if (flake.y - flake.radius >= VillageSky.HORIZON) continue
            star.alpha = flake.alpha
            c.drawCircle(flake.x, flake.y, flake.radius, star)
        }
        for (cloud in sky.clouds) {
            val rx = cloud.width * .5f
            val ry = cloud.width * .3f
            target.set(cloud.x - rx, cloud.y - ry, cloud.x + rx, cloud.y + ry)
            if (c.quickReject(target)) continue
            overlay.alpha = cloud.alpha
            c.drawBitmap(load(cloudFiles[cloud.image]), null, target, overlay)
        }
        c.restore()
    }

    fun hero(c:Canvas, time:Long) {
        val animate = ValueAnimator.areAnimatorsEnabled()
        drawSky(c, time, animate)
        image(c,"sky.webp",0f,0f,1600f,1050f)
        for(layer in 2..4) {
            if(layer==3) image(c,"layer3.webp",0f,0f,1600f,1050f)
            if(layer==4) image(c,"layer4.webp",0f,0f,1600f,1050f)
            for(actor in actors) if(actor.layer==layer) moving(c,actor,time,animate)
        }
        image(c,"ornament.webp",575f,0f,450f,250f)
    }
}
