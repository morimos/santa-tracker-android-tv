/* Apache-2.0. Native adaptation of Santa Tracker Web elfmaker, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import android.util.LruCache
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*
import kotlin.random.Random

/** Motion from elfmaker/index.js and elements/maker-elf.js. Time advances only on screen. */
internal class MakerMoves(catalog:JSONObject) {
    private class Arm {
        var target=130f
        var range=0f
        var rate=1f
        var previous=130f
        var start=0f
        fun angle(t:Float):Float {
            val blend=sin(((t-start)*1.5f).coerceIn(0f,1f)*PI.toFloat()*.5f)
            return previous+(target+sin(t*rate)*range-previous)*blend
        }
        fun set(data:Any?,t:Float) {
            if(data==null) return
            previous=angle(t)
            start=t
            val obj=data as? JSONObject
            target=obj?.getDouble("target")?.toFloat() ?: (data as Number).toFloat()
            range=obj?.optDouble("range",10.0)?.toFloat() ?: 10f
            rate=obj?.optDouble("rate",1.0)?.toFloat() ?: 1f
        }
    }
    private val a=Arm()
    private val b=Arm()
    private val idle=catalog.getJSONObject("defaultStep")
    private val all=catalog.getJSONObject("moves")
    private val keys=all.keys().asSequence().toList()
    private var sequence:JSONArray?=null
    private var index=0
    private var next=0f
    private var automatic=0f
    var time=0f
        private set
    val left get()=a.angle(time)
    val right get()=b.angle(time)
    val blink get()=min(1f,abs((time/5.234f)%2-1f)*50f)
    init {
        applyStep(idle)
        start(if(Random.nextBoolean()) "leftWave" else "rightWave")
    }
    private fun applyStep(item:JSONObject) {
        // Original applyStep maps the named left wave to the character's right arm.
        a.set(item.opt("right"),time)
        b.set(item.opt("left"),time)
        next=time+item.optDouble("duration",0.0).toFloat()
    }
    fun start(key:String=keys.random()) {
        val steps=all.getJSONArray(key)
        sequence=steps
        index=1
        applyStep(steps.getJSONObject(0))
        automatic=time+10f+Random.nextFloat()*10f
    }
    fun advance(delta:Float) {
        time+=delta
        val s=sequence
        if(s!=null && time>=next) {
            if(index<s.length()) applyStep(s.getJSONObject(index++))
            else { applyStep(idle); sequence=null }
        }
        if(time>=automatic) start()
    }
}

/** Raster layers retain the origins from the original SVG coordinates. The limbs
 * remain vector paths because the source defines them as moving Bézier curves. */
internal class MakerArt(private val assets:AssetManager) {
    private val cfg=JSONObject(assets.open("maker/catalog.json").bufferedReader().use {it.readText()})
    private val data=assets.open("maker/layers.bin").use {it.readBytes()}
    private val layers=cfg.getJSONObject("layers")
    private val cache=object:LruCache<String,Bitmap>(16*1024*1024) {
        override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
    }
    private val backgrounds=LruCache<Int,Bitmap>(2)
    private val counts=IntArray(8) { cfg.getJSONArray("counts").getInt(it) }
    private val palettes=List(8) { i->
        val p=cfg.getJSONArray("palettes").getJSONArray(i)
        List(p.length()) {p.getString(it)}
    }
    val model=MakerModel(counts,palettes)
    val moves=MakerMoves(cfg)
    private val colors=palettes.map { options -> options.map { option ->
        val s=cfg.getJSONObject("colors").getJSONArray(option).getString(0)
        Color.parseColor(if(s.length==4) "#"+s.drop(1).map { "$it$it" }.joinToString("") else s)
    } }
    fun color(cat:Int,index:Int=model.colors[cat])=colors[cat][index]
    private val bodies=cfg.getJSONArray("bodies")
    private val path=Path()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target=RectF()
    private fun bitmap(key:String,meta:JSONArray):Bitmap {
        cache.get(key)?.let {return it}
        return requireNotNull(BitmapFactory.decodeByteArray(data,meta.getInt(0),meta.getInt(1)))
            .also { cache.put(key,it) }
    }
    private fun layer(c:Canvas,key:String) {
        val meta=layers.optJSONArray(key) ?: return
        val bmp=bitmap(key,meta)
        val x=meta.getDouble(2).toFloat()
        val y=meta.getDouble(3).toFloat()
        val scale=meta.getInt(4).toFloat()
        target.set(x,y,x+bmp.width/scale,y+bmp.height/scale)
        c.drawBitmap(bmp,null,target,paint)
    }
    fun image(c:Canvas,key:String,x:Float,y:Float,width:Float,height:Float) {
        val bmp=bitmap(key,layers.getJSONArray(key))
        target.set(x,y,x+width,y+height)
        c.drawBitmap(bmp,null,target,paint)
    }
    fun background(c:Canvas,w:Float,h:Float,photo:Boolean=false) {
        val i=model.choices[7]
        val bmp=backgrounds.get(i) ?: assets.open("maker/bg$i.png").use {
            requireNotNull(BitmapFactory.decodeStream(it)).also { b->backgrounds.put(i,b) }
        }
        val scale=if(photo) 1.2f else max(w/bmp.width,h/bmp.height)
        val x=(w-bmp.width*scale)*.5f
        val y=(h-bmp.height*scale)*.5f
        target.set(x,y,w-x,h-y)
        c.drawBitmap(bmp,null,target,paint)
    }
    private fun part(c:Canvas,k:Int,i:Int=model.choices[k])=layer(c,"${k}_${i}_${model.colors[k]}")
    private fun face(c:Canvas,blink:Float) {
        layer(c,"face"+model.colors[0])
        c.save()
        c.scale(1f,blink,113.62f,166.2f)
        layer(c,"eyes")
        c.restore()
    }
    private fun arm(c:Canvas,side:Float,angle:Float,length:Float,shrug:Float,width:Float) {
        val r=angle*PI.toFloat()/180f
        val len=length*(sin(r)+1f)*.5f
        val x=-sin(r)*len
        val y=cos(r)*len
        c.save()
        c.translate(-10f*side,216f)
        c.scale(side,-1f)
        path.rewind()
        path.moveTo(0f,0f)
        path.cubicTo(-shrug*len/3,-4f,-len*.75f,0f,x,y)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=width
        paint.color=color(1)
        c.drawPath(path,paint)
        paint.style=Paint.Style.FILL
        c.translate(x,y)
        c.rotate(atan2(y,x+len*.75f)*180f/PI.toFloat()-90f)
        paint.color=color(0)
        c.drawCircle(0f,0f,21.32f,paint)
        paint.color=Color.WHITE
        c.drawRoundRect(-28.07f,-31.33f,28.07f,-11.33f,10f,10f,paint)
        c.restore()
    }
    private fun drawElf(c:Canvas,body:Int,live:Boolean) {
        val shape=bodies.getJSONObject(body)
        val height=shape.getDouble("height").toFloat()
        val width=18f+shape.getDouble("weight").toFloat()*8f
        val leg=height*96f+32f
        val reach=height*64f+96f
        val scale=width/20f
        val sway=if(live) cos(moves.time) else 0f
        val shrug=if(live) (sway+1f)/2f else 0f
        c.save()
        c.translate(30f,30f)
        c.scale(scale,scale,130f,428.65f)
        paint.color=color(1)
        paint.strokeWidth=20f
        val top=389.94f-(leg+100f)/scale
        c.drawLine(112.51f,389.94f,112.51f,top,paint)
        c.drawLine(147.49f,389.94f,147.49f,top,paint)
        layer(c,"shoes")
        c.restore()
        c.save()
        c.translate(160f,80f-leg)
        c.rotate(sway*5f,0f,280f)
        c.save()
        c.translate(-105f,-18f)
        part(c,5)
        c.restore()
        c.save()
        c.scale(sqrt(scale),scale.pow(.25f),0f,202.7f)
        layer(c,"suit"+model.colors[1])
        c.restore()
        arm(c,1f,if(live)moves.left else 130f,reach,shrug,width)
        arm(c,-1f,if(live)moves.right else 60f,reach,shrug,width)
        c.translate(-105f,-18f)
        face(c,if(live)moves.blink else 1f)
        part(c,2);part(c,3);part(c,6);part(c,4)
        c.restore()
    }
    private fun fit(c:Canvas,box:RectF,x:Float,y:Float,w:Float,h:Float) {
        val scale=min(box.width()/w,box.height()/h)
        c.translate(box.centerX(),box.centerY())
        c.scale(scale,scale)
        c.translate(-x-w/2f,-y-h/2f)
    }
    fun live(c:Canvas,box:RectF) {
        c.save()
        fit(c,box,-40f,-100f,400f,560f)
        drawElf(c,model.choices[0],true)
        c.restore()
    }
    fun preview(c:Canvas,box:RectF,index:Int) {
        c.save()
        val k=model.category
        when(k) {
            0 -> {fit(c,box,-60f,-30f,440f,660f);drawElf(c,index,false)}
            7 -> image(c,"thumb$index",box.left,box.top,box.width(),box.height())
            else -> {
                val top=if(k==5) 0f else 80f
                fit(c,box,64f,top,192f,345f-top)
                c.translate(55f,0f)
                if(k==5) part(c,k,index)
                face(c,1f)
                if(k!=5) part(c,k,index)
            }
        }
        c.restore()
    }
    fun photo():Bitmap {
        val image=Bitmap.createBitmap(640,1000,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(image)
        background(canvas,640f,1000f,true)
        live(canvas,RectF(0f,0f,640f,1000f))
        return image
    }
}
