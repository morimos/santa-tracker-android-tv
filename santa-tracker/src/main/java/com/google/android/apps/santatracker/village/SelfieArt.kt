/* Apache-2.0. Native adaptation of Santa Tracker Web santaselfie, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

/** Google artwork at the CSS layout dimensions for a 1920 × 1080 viewport. */
internal class SelfieArt(assets:AssetManager,private val game:SelfieGame) {
    private fun read(assets:AssetManager,path:String)=assets.open("selfie/$path.png").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    private val art=listOf("background/mirror","background/photos","background/chair",
        "background/pole--background","background/pole--foreground","background/pole--stripes",
        "santa/face","santa/body","face/nose","face/eye","face/eye--blink","face/eye--closed",
        "face/mouth--breath","face/mouth--smile","face/cheek","hair","tray_lg","tray_ornament_lg",
        "tools/hairdryer--center","tools/hairdryer--right","icons/reset","icons/bell",
        "sprites/clipper","sprites/hairgrow","sprites/hairclean").associateWith {read(assets,it)}
    private val tools=SelfieTool.entries.dropLast(1).map {read(assets,"tools/"+it.image)}
    private val sprays=(4..11).map {read(assets,"tools/sprays/"+SelfieTool.entries[it].image.removePrefix("spray--"))}
    private val custom=mutableMapOf<Int,Bitmap>()
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val atop=PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    private val dst=RectF()
    private val src=Rect()
    private val path=Path()
    private val triangle=Path().apply {moveTo(0f,-31.75f);lineTo(27.5f,15.88f);lineTo(-27.5f,15.88f);close()}
    private val dots=game.beard.points
    private val hair=art.getValue("hair")
    private val neighbours=Array(dots.size) { i ->
        val p=dots[i]
        dots.filter {it.distance2(p.u,p.v)<=400f}.toTypedArray()
    }
    private val edges=intArrayOf(1,22,23,24)
    private var nextBlink=Random.nextLong(1000,8001)
    var placed=-5000L
    var started=-5000L
    var picked=-5000L
    private var faceX=0f
    private var faceY=0f
    private var nose=1f

    private fun bitmap(c:Canvas,b:Bitmap,x:Float,y:Float,w:Float,h:Float) {
        dst.set(x,y,x+w,y+h)
        c.drawBitmap(b,null,dst,brush)
    }
    fun img(c:Canvas,name:String,x:Float,y:Float,w:Float,h:Float)=bitmap(c,art.getValue(name),x,y,w,h)
    fun icon(c:Canvas,i:Int,cx:Float,cy:Float,w:Float,h:Float,alpha:Int=255) {
        val b=tools[i]
        val s=min(w/b.width,h/b.height)
        brush.alpha=alpha
        bitmap(c,b,cx-b.width*s/2,cy-b.height*s/2,b.width*s,b.height*s)
        if(i==SelfieTool.CUSTOM.ordinal) {
            brush.color=game.custom
            c.drawCircle(cx-3*s,cy+37*s,37*s,brush)
        }
        brush.alpha=255
    }
    private fun customColor(color:Int):Bitmap {
        custom[color]?.let{return it}
        if(custom.size>=12) custom.clear()
        val b=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888)
        val grad=intArrayOf(240,222,189,138,79,38,18,8,0)
        for(i in grad.indices) grad[i]=(grad[i] shl 24) or (color and 0xffffff)
        val paint=Paint().apply { shader=RadialGradient(64f,64f,64f,grad,null,Shader.TileMode.CLAMP) }
        Canvas(b).drawRect(0f,0f,128f,128f,paint)
        custom[color]=b
        return b
    }

    private fun wave(c:Canvas,x:Float,y:Float,u:Float,v:Float,phase:Float) {
        val dx=u-x; val dy=v-y
        val len=hypot(dx,dy)
        if(len<.1f) return
        val steps=ceil(len/2f).toInt()
        path.rewind()
        for(i in 0..steps) {
            val t=i.toFloat()/steps
            val offset=7f*sin((phase+t*len)*.20943951f)/len
            val px=x+dx*t-dy*offset; val py=y+dy*t+dx*offset
            if(i==0) path.moveTo(px,py) else path.lineTo(px,py)
        }
        c.drawPath(path,brush)
    }
    private fun pattern(c:Canvas,p:Hair) {
        val white=neighbours[p.index].any {it.drawn && it.tint!=0}
        brush.color=when {white->Color.WHITE; p.pattern==1->0xff3399ff.toInt()
            p.pattern==2->0xffff3333.toInt(); else->0xff32a658.toInt()}
        if(p.pattern==1) {
            c.drawCircle(p.x+p.dotX,p.y+p.dotY,p.radius,brush)
            return
        }
        brush.style=Paint.Style.STROKE
        brush.strokeWidth=5f
        brush.strokeJoin=Paint.Join.ROUND
        brush.strokeCap=Paint.Cap.ROUND
        if(p.pattern==3) {
            c.save(); c.translate(p.x,p.y); c.rotate(p.angle); c.drawPath(triangle,brush); c.restore()
        } else {
            var linked=false
            for(i in edges.indices) {
                val bit=1 shl i
                val q=dots.getOrNull(p.index+edges[i])
                if(p.waveLinks and bit!=0 && q!=null && q.pattern==2 && q.drawn) {
                    wave(c,p.x,p.y,q.x,q.y,if(i==0) p.u else p.v)
                    linked=true
                }
                val prev=dots.getOrNull(p.index-edges[i])
                if(prev!=null && prev.pattern==2 && prev.drawn && prev.waveLinks and bit!=0) linked=true
            }
            if(!linked) wave(c,p.x-30f,p.y,p.x+30f,p.y,0f)
        }
        brush.style=Paint.Style.FILL
    }

    private fun beard(c:Canvas) {
        val painted=dots.any {it.drawn && (it.tint!=0 || it.pattern!=0)}
        if(painted) c.saveLayer(0f,0f,1200f,1400f,null)
        for(i in dots.lastIndex downTo 0) {
            val p=dots[i]
            if(!p.drawn) continue
            c.save()
            c.translate(p.x,p.y); c.rotate(p.rotation)
            bitmap(c,hair,-26.5f,-26f,53f,52f)
            c.restore()
        }
        if(painted) {
            brush.xfermode=atop
            for(i in dots.lastIndex downTo 0) {
                val p=dots[i]
                if(!p.drawn || p.tint==0) continue
                val spray=if(p.tint<0) customColor(p.tint) else sprays[p.tint-1]
                bitmap(c,spray,p.x-64f,p.y-64f,128f,128f)
            }
            for(i in dots.lastIndex downTo 0) {
                val p=dots[i]
                if(p.drawn && p.pattern!=0 && p.ornament==0) pattern(c,p)
            }
            brush.xfermode=null
            c.restore()
        }
        for(i in dots.lastIndex downTo 0) {
            val p=dots[i]
            if(!p.drawn || p.ornament==0) continue
            val b=tools[15+p.ornament]
            val w=b.width*.4f; val h=b.height*.4f
            bitmap(c,b,p.x+p.ox-w/2,p.y+p.oy-h/2,w,h)
        }
    }

    fun scene(c:Canvas,ms:Long,photo:Boolean=false) {
        c.drawColor(0xff00adeb.toInt())
        img(c,"background/mirror",413.8f,228f,1092.4f,732f)
        img(c,"background/photos",1707.8f,525f,306f,380f)
        img(c,"background/pole--background",1444.8f,252f,118f,378f)
        c.save(); c.clipRect(1456.8f,313f,1550.8f,570f)
        img(c,"background/pole--stripes",1456.8f,79f+234f*(ms%5000)/5000f,94f,600f)
        c.restore()
        img(c,"background/pole--foreground",1413.8f,251f,180f,380f)
        img(c,"background/chair",403f,570f,1114f,862f)
        val t=(ms%3000)/3000f
        val inhale=when {t<.3f->t/.3f;t<.72f->(.72f-t)/.42f;else->0f}
        img(c,"santa/body",434f,601.12f-7*inhale*inhale*(3-2*inhale),1052f,1068f)
        val edit=game.onFace && !photo
        val dx=if(edit) (game.x-600f)/960f else 0f
        val dy=if(edit) (game.y-905.5f)/540f else 0f
        if(!photo) {
            faceX+=(dx*10-faceX)*.27f; faceY+=(dy*5-faceY)*.27f
            nose+=((if(game.nearNose) .7f else 1f)-nose)*.24f
        }
        val shave=edit && game.tool==SelfieTool.CLIP
        val dry=edit && game.tool==SelfieTool.DRY && game.active
        val placing=edit && ms-placed<400
        if(ms>=nextBlink+200) nextBlink=ms+Random.nextLong(1000,8001)
        val blink=!photo && ms>=nextBlink
        val age=(ms-if(shave) picked else placed)
        val lift=if(!photo && age in 0..600) 20f*min(1f,min(age,600-age)/180f) else 0f
        c.save()
        c.translate(681f+(if(photo) 0f else faceX),163f+(if(photo) 0f else faceY))
        img(c,"santa/face",0f,0f,558f,497f)
        for(side in -1..1 step 2) {
            val ex=(if(side<0) 164f else 359f)+dx*10
            val ey=145f+dy*5
            when {
                placing || (dry && abs(dx)<=.3f) -> img(c,"face/eye--closed",ex,ey+8.75f,35f,17.5f)
                blink || (dry && dx*side>.3f) -> img(c,"face/eye--blink",ex,ey+7f,35f,21f)
                else -> img(c,"face/eye",ex,ey,35f,35f)
            }
            val bx=if(side<0) 132f else 333f
            brush.color=Color.WHITE
            c.drawRoundRect(bx,95f-lift,bx+93f,117f-lift,8f,8f,brush)
            if(!photo && ms-placed<1300) {
                brush.alpha=((1300-(ms-placed))*170/1300).toInt().coerceIn(0,170)
                img(c,"face/cheek",if(side<0) 60f else 348f,160f,150f,150f)
                brush.alpha=255
            }
        }
        c.save(); c.translate(-321f,-451.5f); beard(c); c.restore()
        val h=if(photo) 104f else 104f*nose
        img(c,"face/nose",215.5f,222f-h/2,127f,h)
        when {
            shave || placing -> img(c,"face/mouth--breath",250.5f,295f,57f,57f)
            dry -> img(c,"face/mouth--breath",when {dx<-.3f->304f;dx>.3f->234f;else->259f},295f,40f,40f)
            else -> img(c,"face/mouth--smile",234f,295f,90f,45f)
        }
        c.restore()
    }

    private fun sprite(c:Canvas,name:String,frame:Int,w:Int,h:Int,x:Float,y:Float) {
        src.set(0,h*frame,w,h*(frame+1))
        dst.set(x,y,x+w,y+h)
        c.drawBitmap(art.getValue(name),src,dst,brush)
    }

    /** The ring stays at the actual tip even when the bottle turns or the face follows it. */
    fun cursor(c:Canvas,ms:Long) {
        val tool=game.tool
        val on=game.active
        val age=ms-started
        val ok=!tool.decoration || game.beard.closest(game.x,game.y,true)!=null
        if(tool.decoration && ms-placed<340) return
        c.save(); c.translate(360f+faceX+game.x,-288.5f+faceY+game.y)
        if(tool==SelfieTool.GROW || tool==SelfieTool.CLEAN) {
            if(game.x>600f) c.scale(-1f,1f)
        }
        brush.alpha=if(on) 235 else 194
        when(tool) {
            SelfieTool.HAND -> {
                brush.style=Paint.Style.STROKE; brush.strokeWidth=5f
                brush.color=0xff20355b.toInt()
                c.drawCircle(0f,0f,30f,brush)
                brush.style=Paint.Style.FILL
            }
            SelfieTool.CLIP -> {
                if(on && game.beard.cutting) sprite(c,"sprites/clipper",((age%460)*14/460).toInt(),230,150,-110f,-80f)
                bitmap(c,tools[0],-40f,0f,80f,172f)
            }
            SelfieTool.GROW -> {
                if(on && age<230) sprite(c,"sprites/hairgrow",(age*8/230).toInt(),350,350,-160f,-165f)
                bitmap(c,tools[1],-110f,-25f,140f,161f)
            }
            SelfieTool.CLEAN -> {
                if(on) sprite(c,"sprites/hairclean",((age%460)*14/460).toInt(),230,150,-115f,-75f)
                bitmap(c,tools[2],-120f,-10f,115f,175f)
            }
            SelfieTool.DRY -> when {
                game.x<312f -> bitmap(c,tools[3],-100f,0f,221f,257f)
                game.x>888f -> img(c,"tools/hairdryer--right",-121f,0f,221f,257f)
                else -> img(c,"tools/hairdryer--center",-71.5f,0f,143f,260f)
            }
            else -> if(tool.decoration) {
                val b=tools[tool.ordinal]
                bitmap(c,b,-b.width*.2f,-b.height*.2f,b.width*.4f,b.height*.4f)
            } else icon(c,tool.ordinal,0f,98f,93f,196f,brush.alpha)
        }
        brush.style=Paint.Style.STROKE
        val r=if(tool.decoration) 58f else 20f
        brush.strokeWidth=9f; brush.color=0xff20355b.toInt(); c.drawCircle(0f,0f,r,brush)
        brush.strokeWidth=5f
        brush.color=when { !ok->0xffff4751.toInt(); on->0xffffd132.toInt(); else->Color.WHITE }
        c.drawCircle(0f,0f,r,brush)
        brush.style=Paint.Style.FILL
        if(!tool.decoration) c.drawCircle(0f,0f,4f,brush)
        brush.alpha=255
        c.restore()
    }
}
