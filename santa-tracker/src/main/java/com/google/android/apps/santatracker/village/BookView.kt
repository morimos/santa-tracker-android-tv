/* Apache-2.0. Native adaptation of Santa Tracker Web storybook, © 2020 Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.Log
import android.view.View
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import java.util.concurrent.Executors
import kotlin.math.*

/** Native picture book. Only the visible 16:9 regions of the padded 2048px sources are decoded. */
internal class BookView(context:Context):View(context) {
    var model=BookModel()
        private set
    private val lettering=BookText(context)
    private val water=BookWater()
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val label=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface=Typeface.create(resources.getFont(R.font.sans),700,false)
        textAlign=Paint.Align.CENTER
        color=Color.WHITE
    }
    private val pagePaint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val bounds=RectF(0f,0f,1920f,1080f)
    private val dest=RectF()
    private fun icon(s:String)=context.assets.open("storybook/$s.png").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    private val prev=icon("prev")
    private val next=icon("next")
    private val thumb=icon("thumb")
    private val transition=LottieDrawable().apply {
        enableMergePathsForKitKatAndAbove(true)
        LottieCompositionFactory.fromAssetSync(context.applicationContext,"storybook/transition.json")
            .value?.let { setComposition(it) }
        setBounds(0,0,1920,1080)
    }
    private val decoder=Executors.newSingleThreadExecutor()
    @Volatile private var generation=0
    private var current:Bitmap?=null
    private var waiting:Bitmap?=null
    private var failed=false
    private var shown=1
    private var pageTime=0L
    private var turning=false
    private var turnTime=0L
    private var clock=0L
    private var lastFrame=0L
    private var direction:BookKey?=null
    private var heldAt=0L
    private var message=""
    private var until=0L
    private var help=false
    var playing=false
        set(value) {
            field=value
            lastFrame=0L
            if(!value) {release(); water.reset(model.x,model.y)}
            invalidate()
        }

    fun open(page:Int,muted:Boolean,lullaby:Boolean) {
        model=BookModel(page,muted,lullaby)
        shown=model.page
        load(shown)
        if(page==1) message("← →  Blättern      OK  Wasser      ↓  Seitenwahl      ↑  Ton",5200)
    }
    @Suppress("DEPRECATION")
    private fun load(page:Int) {
        failed=false
        waiting=null
        val id=++generation
        decoder.execute {
            if(id!=generation) return@execute
            val bitmap=try {
                context.assets.open("storybook/chapter-$page.jpg").use { stream ->
                    val region=checkNotNull(BitmapRegionDecoder.newInstance(stream,false))
                    try {
                        val top=BookModel.cropTop(page)
                        checkNotNull(region.decodeRegion(Rect(0,top,2048,top+1152),null)).also {it.prepareToDraw()}
                    } finally {region.recycle()}
                }
            } catch(error:Exception) {
                Log.e("Ollie","Seite $page",error)
                null
            }
            if(id!=generation) return@execute
            post {
                if(id!=generation) return@post
                if(bitmap==null) {
                    failed=true; turning=false
                } else if(current==null || !turning) {
                    current=bitmap; shown=page; pageTime=clock
                    contentDescription=lettering.description(page)
                } else waiting=bitmap
                invalidate()
            }
        }
    }
    fun close() {generation++;decoder.shutdownNow();current=null;waiting=null}
    private fun message(text:String,ms:Long) { message=text; until=clock+ms }
    fun release(key:BookKey?=null) { if(key==null || key==direction) direction=null }
    fun hold(key:BookKey) {direction=key; heldAt=clock}
    fun press(key:BookKey):BookEvent {
        release()
        if(help) {help=false;invalidate();return BookEvent.STAY}
        if(failed && key==BookKey.OK) {load(model.page);return BookEvent.STAY}
        val before=model.mode
        val result=model.press(key)
        until=0L
        when(result) {
            BookEvent.TURN -> {
                turning=current!=null; turnTime=clock
                water.reset()
                if(model.page==shown && current!=null) {
                    generation++; waiting=null; turning=false
                } else load(model.page)
            }
            BookEvent.MOVE -> water.touch(model.x,model.y)
            BookEvent.SOUND -> message(if(model.muted) "Ton aus" else "Ton an",1600)
            BookEvent.HELP -> help=true
            else -> if(before!=model.mode && model.mode==BookMode.WATER) {
                water.reset(model.x,model.y)
            }
        }
        invalidate()
        return result
    }
    private fun update() {
        val now=SystemClock.uptimeMillis()
        val dt=if(lastFrame==0L || !playing) 0L else (now-lastFrame).coerceIn(0,100)
        lastFrame=now
        clock+=dt
        if(turning) {
            if(clock-turnTime>=BookModel.CHANGE_MS && shown!=model.page) {
                val image=waiting
                if(image==null) {
                    turnTime=clock-BookModel.CHANGE_MS
                } else {
                    current=image; waiting=null; shown=model.page; pageTime=turnTime
                    contentDescription=lettering.description(shown)
                }
            }
            if(clock-turnTime>=BookModel.TURN_MS) {
                turning=false
                if(shown==7) message("OK  Wasser bewegen",2250)
            }
        }
        water.advance(dt)
        if(model.mode==BookMode.WATER && !help) {
            val k=direction
            if(k!=null && clock-heldAt>=200) {
                // Sample at the original 60 Hz even on TVs presenting every other frame.
                val n=max(1,ceil(dt/16f).toInt())
                repeat(n) {
                    model.drift(k.dx*dt*.00043f/n,k.dy*dt*.00076444f/n)
                    water.touch(model.x,model.y)
                }
            }
        }
    }

    private fun picture(c:Canvas) {
        val b=current ?: return
        if(water.moving && BookModel.underwater(shown)) {
            water.buildMesh()
            c.drawBitmapMesh(b,64,64,water.mesh,0,null,0,pagePaint)
        } else c.drawBitmap(b,null,bounds,pagePaint)
        val fade=if(turning && shown!=model.page) 1f-((clock-turnTime)/700f).coerceIn(0f,1f) else 1f
        lettering.draw(c,shown,clock-pageTime,fade)
    }
    private fun rounded(c:Canvas,x:Float,y:Float,w:Float,h:Float,color:Int) {
        brush.color=color
        c.drawRoundRect(x,y,x+w,y+h,h/2,h/2,brush)
    }
    private fun image(c:Canvas,b:Bitmap,x:Float,y:Float,w:Float,h:Float) {
        brush.alpha=255
        dest.set(x,y,x+w,y+h)
        c.drawBitmap(b,null,dest,brush)
    }
    private fun arrow(c:Canvas,left:Boolean) {
        val x=if(left) -45f else 1815f
        rounded(c,x+(if(left) 4 else -4),508.5f,150f,75f,0xffd92626.toInt())
        rounded(c,x,502.5f,150f,75f,0xffeb483f.toInt())
        image(c,if(left) prev else next,if(left) 20f else 1836f,505.5f,64f,69f)
    }
    private fun pill(c:Canvas,text:String,cy:Float,size:Float=29f,alpha:Int=255) {
        label.textSize=size
        val w=label.measureText(text)+70
        rounded(c,960-w/2,cy-31,w,62f,((alpha*9/10) shl 24) or 0x251358)
        label.alpha=alpha
        c.drawText(text,960f,cy-(label.ascent()+label.descent())/2,label)
        label.alpha=255
    }
    private fun controls(c:Canvas) {
        val seeking=model.mode==BookMode.SEEK
        if(model.mode!=BookMode.WATER) {
            if(model.page>1) arrow(c,true)
            arrow(c,false)
        }
        val index=if(seeking) model.selection else model.page
        val x=134.4f; val w=1651.2f; val y=1001f
        if(seeking) rounded(c,x-7,y-7,w+14,44f,Color.WHITE)
        rounded(c,x,y,w,30f,0xff9fceff.toInt())
        rounded(c,x,y,w*(index/22f-.01f),30f,0xffffe14d.toInt())
        val center=x+37.5f+(w-75)*(index-1)/21f
        val scale=if(seeking) 1.24f else 1f
        image(c,thumb,center-37.5f*scale,y+12f-18.5f*scale,75*scale,37*scale)
        // Keep the selector away from verses set along the lower edge.
        val tipY=when(shown) { 1,4,14,15,17 -> 95f; else -> 917f }
        when {
            failed -> pill(c,"Seite konnte nicht geladen werden. OK  Erneut versuchen",540f)
            seeking -> pill(c,"Seite $index von 22      ← →  Auswählen      OK  Öffnen      Zurück  Abbrechen",tipY)
            model.mode==BookMode.WATER -> {
                val cx=model.x*1920; val cy=model.y*1080
                brush.style=Paint.Style.STROKE
                brush.strokeWidth=8f; brush.color=0x88251358.toInt();c.drawCircle(cx,cy,19f,brush)
                brush.strokeWidth=4f; brush.color=Color.WHITE; c.drawCircle(cx,cy,19f,brush)
                brush.style=Paint.Style.FILL
                if(abs(cy-tipY)>75f || abs(cx-960f)>373f)
                    pill(c,"Pfeile  Wasser bewegen       OK  Zurück zum Lesen",tipY,26f)
            }
            until>clock -> pill(c,message,tipY,27f,min(255,(until-clock).toInt()))
        }
        if(help) {
            c.drawColor(0xa41f0d47.toInt())
            pill(c,"Ollie im Meer   ·   Seite ${model.page} von 22",346f,40f)
            pill(c,"← →  Blättern        ↓  Seite wählen        ↑  Ton umschalten",452f)
            pill(c,if(BookModel.underwater(model.page)) "OK  Wasser ein oder aus        Pfeile  Wasser bewegen"
                else "OK  Nächste Seite",536f)
            pill(c,"Zurück  Zum Bahnhof        Menü  Hilfe schließen",620f)
        }
    }
    override fun onDraw(canvas:Canvas) {
        update()
        canvas.save()
        canvas.scale(width/1920f,height/1080f)
        canvas.drawColor(0xff3a068d.toInt())
        picture(canvas)
        controls(canvas)
        if(turning) {
            transition.progress=((clock-turnTime)/BookModel.TURN_MS.toFloat()).coerceIn(0f,1f)
            transition.draw(canvas)
        }
        canvas.restore()
        val animate=turning || water.moving || direction!=null || until>clock ||
            (current!=null && clock-pageTime<lettering.settled(shown))
        if(playing && animate) postInvalidateDelayed(20L)
        else lastFrame=0L
    }
}
