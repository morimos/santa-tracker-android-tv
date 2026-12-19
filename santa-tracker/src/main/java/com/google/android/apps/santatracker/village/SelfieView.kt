/* Apache-2.0. Native adaptation of Santa Tracker Web santaselfie, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

internal class SelfieView(context:Context):View(context) {
    val game=SelfieGame()
    private val art=SelfieArt(context.assets,game)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bold=Typeface.create(resources.getFont(R.font.sans),720,false)
    private val script=resources.getFont(R.font.lobster)
    private val ink=0xff20355b.toInt()
    private val sun=0xffffd132.toInt()
    private val red=0xfffa275d.toInt()
    private val plum=0xff76249c.toInt()
    private val rect=RectF()
    private val field=Bitmap.createBitmap(37,21,Bitmap.Config.ARGB_8888).apply {
        for(row in 0..20) for(col in 0..36) setPixel(col,row,SelfieGame.colorAt(col,row))
    }
    var muted=true
    var playing=false
        set(value) {
            field=value
            if(!value) { held=null; game.stop() }
            frame=0; invalidate()
        }
    var saving=false
    var photo:Bitmap?=null
        private set
    var syncSound:()->Unit={}
    var held:SelfieKey?=null
        private set
    private var frame=0L
    private var clock=0L
    private var remaining=0L
    private var pressed=0L
    private var until=0L
    private var hint=""
    fun hold(key:SelfieKey) { held=key; pressed=clock }
    fun release(key:SelfieKey?=null) { if(key==null || held==key) held=null }
    fun update(action:SelfieAction) {
        if(action!=SelfieAction.NONE) until=0
        when(action) {
            SelfieAction.PICK -> art.picked=clock
            SelfieAction.PLACE -> art.placed=clock
            SelfieAction.START -> art.started=clock
            SelfieAction.LIMIT,SelfieAction.MISS -> {
                until=clock+2300
                hint=if(action==SelfieAction.MISS) "Platziere den Schmuck näher am Haar."
                    else "12 eigene Farben belegt. Reinige zuerst eine Farbe."
            }
            SelfieAction.CAPTURE -> {
                photo=Bitmap.createBitmap(1080,1080,Bitmap.Config.ARGB_8888).also {
                    val canvas=Canvas(it); canvas.translate(-420f,0f)
                    art.scene(canvas,clock,true)
                }
            }
            SelfieAction.CLOSE -> photo=null
            else -> Unit
        }
        invalidate()
    }
    private fun advance() {
        val now=SystemClock.uptimeMillis()
        if(playing && !game.preview) {
            remaining+=if(frame==0L) 0 else (now-frame).coerceIn(0,80)
            while(remaining>=16) {
                clock+=16; remaining-=16
                held?.let { if(clock-pressed>=240) game.move(it,if(clock-pressed>900) 6f else 4f) }
                game.tick()
            }
            syncSound()
        }
        frame=now
    }
    private fun box(c:Canvas,x:Float,y:Float,w:Float,h:Float,r:Float,color:Int) {
        paint.color=color
        c.drawRoundRect(x,y,x+w,y+h,r,r,paint)
    }
    private fun label(c:Canvas,text:String,cx:Float,cy:Float,size:Float,color:Int=Color.WHITE,face:Typeface=bold) {
        paint.color=color; paint.typeface=face; paint.textAlign=Paint.Align.CENTER; paint.textSize=size
        c.drawText(text,cx,cy-(paint.ascent()+paint.descent())*.5f,paint)
    }
    private fun button(c:Canvas,name:String,x:Float,y:Float,w:Float,h:Float,focus:Boolean,bg:Int=plum) {
        box(c,x,y+7,w,h,h/2,0x420a2051)
        if(focus) box(c,x-6,y-6,w+12,h+12,h/2+6,ink)
        box(c,x,y,w,h,h/2,if(focus) sun else bg)
        label(c,name,x+w/2,y+h/2,30f,if(focus) ink else Color.WHITE)
    }
    private fun tray(c:Canvas) {
        val decor=game.decor
        val tabs=game.area==SelfieArea.TABS
        val top=if(decor) 16 else 0
        art.img(c,"tray_lg",78f,144f,412f,765f)
        art.img(c,"tray_ornament_lg",93f,160f,370f,62f)
        button(c,"Frisur",92f,80f,175f,64f,tabs && !decor,if(decor) plum else red)
        button(c,"Deko",282f,80f,175f,64f,tabs && decor,if(decor) red else plum)
        for(i in top..if(decor) 29 else 15) {
            val x=139f+(i%4)*92f; val y=283f+((i-top)/4)*158f
            val focus=game.area==SelfieArea.TOOLS && i==game.index
            val selected=game.onFace && game.tool.ordinal==i
            if(focus || selected) {
                box(c,x-46,y-77,92f,154f,30f,ink)
                box(c,x-40,y-71,80f,142f,25f,if(focus) sun else 0xff9434a4.toInt())
            }
            val scale=if(focus) 1.08f else 1f
            art.icon(c,i,x,y,73f*scale,112f*scale,if(selected) 83 else 255)
        }
        art.img(c,"tray_ornament_lg",103f,804f,345f,55f)
        val chosen=game.area==SelfieArea.ACTIONS
        button(c,"Selfie",1604f,92f,220f,76f,chosen && game.action==0,red)
        button(c,"Bart ziehen",1604f,196f,220f,76f,chosen && game.action==1)
        button(c,if(muted) "Ton aus" else "Ton an",1604f,300f,220f,76f,chosen && game.action==2)
        button(c,"Zurücksetzen",1604f,404f,220f,76f,chosen && game.action==3)
    }
    private fun instructions(c:Canvas) {
        val title=when(game.area) {
            SelfieArea.ACTIONS -> "Aktionen"
            SelfieArea.TABS -> if(game.decor) "Festschmuck" else "Frisur"
            SelfieArea.COLOR -> "Eigene Farbe"
            else -> game.tool.label
        }
        val text=if(until>clock) hint else when(game.area) {
            SelfieArea.TOOLS -> "OK  Auswählen       ↑  Reiter       Menü  Selfie       Zurück  Bahnhof"
            SelfieArea.TABS -> "←  →  Reiter wechseln       OK  Werkzeuge"
            SelfieArea.ACTIONS -> "↑  ↓  Auswählen       OK  Bestätigen       ←  Werkzeuge"
            SelfieArea.COLOR -> "Pfeile  Farbe wählen       OK  Übernehmen       Zurück  Abbrechen"
            else -> when {
                game.tool.decoration -> "Pfeile  Bewegen       OK  Platzieren       Zurück  Deko"
                game.active -> "Pfeile  Bewegen       OK  Ausschalten       Zurück  Ablegen"
                else -> "Pfeile  Bewegen       OK  Einschalten       Zurück  Ablegen"
            }
        }
        // The bottom of longer beards reaches the overscan-safe footer.
        if(game.onFace && game.y>1100f) {
            box(c,480f,54f,1000f,72f,36f,ink)
            label(c,text,980f,90f,27f,if(game.active) sun else Color.WHITE)
            return
        }
        box(c,95f,924f,1724f,92f,46f,0xf220355b.toInt())
        box(c,104f,933f,352f,74f,37f,if(game.active) sun else plum)
        label(c,title,280f,970f,37f,if(game.active) ink else Color.WHITE,script)
        label(c,text,1130f,970f,30f)
    }
    private fun picker(c:Canvas) {
        box(c,76f,170f,575f,510f,34f,ink)
        rect.set(106f,271f,621f,643f)
        c.drawBitmap(field,null,rect,paint)
        label(c,"Farbe wählen",303f,218f,38f,Color.WHITE,script)
        paint.color=SelfieGame.colorAt(game.colorX,game.colorY)
        c.drawCircle(559f,220f,30f,paint)
        val x=rect.left+rect.width()*(game.colorX+.5f)/37
        val y=rect.top+rect.height()*(game.colorY+.5f)/21
        paint.style=Paint.Style.STROKE
        paint.color=ink; paint.strokeWidth=10f; c.drawCircle(x,y,16f,paint)
        paint.color=Color.WHITE; paint.strokeWidth=5f; c.drawCircle(x,y,16f,paint)
        paint.style=Paint.Style.FILL
    }
    private fun dialog(c:Canvas) {
        c.drawColor(0xa41b294e.toInt())
        val capture=game.area==SelfieArea.PHOTO
        val y=if(capture) 68f else 340f
        val bottom=if(capture) 1006f else 740f
        box(c,550f,y,820f,bottom-y,52f,Color.WHITE)
        label(c,if(capture) "Weihnachtsmann-Selfie" else "Alles zurücksetzen?",960f,y+65,52f,ink,script)
        if(capture) {
            rect.set(624f,180f,1296f,852f)
            photo?.let {c.drawBitmap(it,null,rect,paint)}
        } else {
            label(c,"Die aktuelle Frisur und die Deko gehen verloren.",960f,508f,30f,ink)
        }
        button(c,"Weiter gestalten",601f,bottom-110f,348f,73f,!game.confirm)
        val ok=when {saving -> "Speichere …"; capture -> "Lokal speichern"; else -> "Zurücksetzen"}
        button(c,ok,971f,bottom-110f,348f,73f,game.confirm,red)
    }
    override fun onDraw(canvas:Canvas) {
        advance()
        canvas.save(); canvas.scale(width/1920f,height/1080f)
        art.scene(canvas,clock)
        tray(canvas)
        if(game.onFace) art.cursor(canvas,clock)
        if(game.area==SelfieArea.COLOR) picker(canvas)
        instructions(canvas)
        if(game.preview) dialog(canvas)
        canvas.restore()
        // Leave a refresh interval for the TV compositor. Physics still ticks at 16 ms.
        if(playing && !game.preview) postInvalidateDelayed(22L)
    }
}
