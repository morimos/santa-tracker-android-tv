/* Google Santa Tracker Code Lab, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import com.google.android.apps.santatracker.R
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.min

/** The Web page scales 8 em squares and their 0.4 em gutters as one world. */
internal class CodeLabArt(private val ctx:Context) {
    private val cache=mutableMapOf<String,Bitmap>()
    val words=JSONObject(ctx.assets.open("codelab/de.json").bufferedReader().use { it.readText() })
    val sans=Typeface.create(ctx.resources.getFont(R.font.sans),590,false)
    val bold=Typeface.create(sans,790,false)
    val script=ctx.resources.getFont(R.font.lobster)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target=RectF()
    private val frame=Rect()
    private val shape=Path()
    private val fill=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val world=Bitmap.createBitmap(544,900,Bitmap.Config.ARGB_8888)
    private var drawnLevel=0
    private val shadow=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader=LinearGradient(-18f,0f,59f,0f,0xffd1e2eb.toInt(),0x00d1e2eb,Shader.TileMode.CLAMP)
    }

    fun png(key:String)=cache.getOrPut(key) {
        ctx.assets.open("codelab/$key.png").use { requireNotNull(BitmapFactory.decodeStream(it)) }
    }
    fun image(c:Canvas,key:String,x:Float,y:Float,w:Float,h:Float,alpha:Int=255) {
        target.set(x,y,x+w,y+h)
        fill.alpha=alpha.coerceIn(0,255)
        c.drawBitmap(png(key),null,target,fill)
    }
    fun fit(c:Canvas,key:String,x:Float,y:Float,w:Float,h:Float) {
        val b=png(key)
        val s=min(w/b.width,h/b.height)
        image(c,key,x-s*b.width/2,y-s*b.height/2,s*b.width,s*b.height)
    }
    fun text(c:Canvas,value:String,x:Float,y:Float,size:Float,max:Float,
             font:Typeface=bold,color:Int=Color.WHITE,align:Paint.Align=Paint.Align.CENTER) {
        paint.style=Paint.Style.FILL
        paint.textAlign=align
        paint.color=color
        paint.typeface=font
        paint.textSize=size
        val w=paint.measureText(value)
        if(w>max) paint.textSize*=max/w
        c.drawText(value,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }
    fun box(c:Canvas,x:Float,y:Float,w:Float,h:Float,r:Float,color:Long,stroke:Float=0f) {
        paint.color=color.toInt()
        paint.style=if(stroke>0) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth=stroke
        c.drawRoundRect(x,y,x+w,y+h,r,r,paint)
    }
    fun focus(c:Canvas,x:Float,y:Float,w:Float,h:Float,r:Float=16f) {
        box(c,x-6,y-6,w+12,h+12,r+5,0xff192457,10f)
        box(c,x-6,y-6,w+12,h+12,r+5,0xffffda54,6f)
    }

    // Same curved sockets for the puzzle pieces and the program stack.
    fun joint(c:Canvas,x:Float,y:Float,w:Float,h:Float,top:Boolean,bottom:Boolean,
              color:Long,picture:Bitmap?=null,offset:Float=0f,fullHeight:Float=h,alpha:Int=255) {
        val n=if(picture==null) 26f else w*.35f
        val notch=if(picture==null) 10f else w*.067f
        c.save()
        c.translate(x,y)
        shape.rewind()
        shape.moveTo(12f,0f)
        if(top) {
            shape.lineTo(n,0f)
            shape.cubicTo(n+notch,0f,n+notch,notch,n+notch*2,notch)
            shape.lineTo(n+notch*4,notch)
            shape.cubicTo(n+notch*5,notch,n+notch*5,0f,n+notch*6,0f)
        }
        shape.lineTo(w-12,0f); shape.quadTo(w,0f,w,12f)
        shape.lineTo(w,h-12); shape.quadTo(w,h,w-12,h)
        if(bottom) {
            shape.lineTo(n+notch*6,h)
            shape.cubicTo(n+notch*5,h,n+notch*5,h+notch,n+notch*4,h+notch)
            shape.lineTo(n+notch*2,h+notch)
            shape.cubicTo(n+notch,h+notch,n+notch,h,n,h)
        }
        shape.lineTo(12f,h); shape.quadTo(0f,h,0f,h-12)
        shape.lineTo(0f,12f); shape.quadTo(0f,0f,12f,0f); shape.close()
        paint.style=Paint.Style.FILL
        paint.color=color.toInt()
        paint.alpha=alpha
        c.drawPath(shape,paint)
        if(picture!=null) {
            c.clipPath(shape)
            target.set(0f,-offset,w,fullHeight-offset)
            fill.alpha=alpha
            c.drawBitmap(picture,null,target,fill)
        }
        c.restore()
    }

    private fun background(maze:CodeMaze) {
        val c=Canvas(world)
        c.drawColor(Color.WHITE)
        for(y in -1..12) for(x in 7 downTo 0) {
            val left=21.4f+x*71.4f
            val top=21.4f+y*71.4f
            val type=maze.tiles[y+1][x]
            if(type=='T') image(c,"tree",left,top,127.5f,68f)
            else box(c,left,top,68f,68f,13.6f,0xffe1f3f8)
        }
        for(y in -1..12) for(x in 0..7) {
            val left=21.4f+x*71.4f
            val top=21.4f+y*71.4f
            when(maze.tiles[y+1][x]) {
                'Y' -> image(c,"yeti",left+7.65f,top,125f,136f)
                'S' -> image(c,"sled",left-68f,top-340f,311f,587f)
            }
        }
    }

    private fun sprite(c:Canvas,name:String,index:Int,count:Int,w:Float,h:Float) {
        val b=png(name)
        val i=index.coerceIn(0,count-1)
        frame.set(0,i*b.height/count,b.width,(i+1)*b.height/count)
        target.set(-w/2,-h/2,w/2,h/2)
        fill.alpha=255
        c.drawBitmap(b,frame,target,fill)
    }

    fun board(c:Canvas,g:CodeLabGame,now:Long) {
        val maze=g.maze
        if(drawnLevel!=g.level) { background(maze); drawnLevel=g.level }
        c.save()
        c.translate(1056f,0f)
        c.clipRect(0,0,544,900)
        fill.alpha=255
        c.drawBitmap(world,0f,0f,fill)
        if(g.level==3) {
            val pulse=if(now in 1000..2799) 140+abs(((now-1000)%600).toInt()-300)*115/300 else 255
            image(c,"arrow",21.4f+4*71.4f+8.5f,21.4f+2*71.4f-34f,57.8f,123.25f,pulse)
        }
        val running=g.mode==LabMode.RUN || g.mode==LabMode.RESULT
        val step=if(running) g.current else null
        val prev=if(running) g.previous else null
        val final=running && step==null && g.run.steps.isNotEmpty()
        val progress=((g.phase-g.rotateTime)/g.motionTime).coerceIn(0f,1f)
        val fraction=if(g.mode==LabMode.RESULT) 1f else progress
        val alpha=if(final && g.run.won) ((1f-fraction)*255).toInt() else 255
        image(c,"present",34.15f+maze.goalX*71.4f,38.4f+maze.goalY*71.4f,51.85f,34f,alpha)
        val x=(prev?.x ?: maze.startX).toFloat()
        val y=(prev?.y ?: maze.startY).toFloat()
        val from="NESW".indexOf(g.startFacing)*90f
        val to="NESW".indexOf(step?.facing ?: g.startFacing)*90f
        val turn=when { to-from>180 -> to-from-360; from-to>180 -> to-from+360; else -> to-from }
        val angle=from+turn*(g.phase/200f).coerceIn(0f,1f)
        c.translate(55.4f+(x+((step?.x?.toFloat() ?: x)-x)*progress)*71.4f,
            55.4f+(y+((step?.y?.toFloat() ?: y)-y)*progress)*71.4f)
        c.drawOval(-17f,-19f,59f,19f,shadow)
        if(final && g.run.won) image(c,"victory",-27f,-38f,59.5f,104f)
        else {
            c.save()
            c.rotate(angle)
            if(step?.blocked==true) c.translate(0f,-14.28f*(1-abs(progress*2-1)))
            if(step?.block?.kind=='J' && !step.blocked && g.phase>=g.rotateTime) {
                sprite(c,"jump",(progress*15).toInt(),15,56.8f,75.65f)
            } else sprite(c,"walk",if(step!=null && !step.blocked) (progress*8).toInt() else 0,8,51.42f,59.3f)
            c.restore()
            if(final) {
                val scale=.5f+.5f*(fraction/.3f).coerceAtMost(1f)
                image(c,"lost",-25f*scale,-56f,50f*scale,21f*scale)
            }
        }
        c.restore()
    }
}
