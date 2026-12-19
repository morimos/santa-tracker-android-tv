/* Apache-2.0. Native adaptation of Santa Tracker Web santaselfie, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Base64
import kotlin.math.*
import kotlin.random.Random

/** Coordinates, point order and motion match cloth.js / point.js (1200 × 1400). */
internal class Hair(val index:Int, val u:Float, val v:Float, val root:Boolean, val visible:Boolean) {
    var x=u; var y=v
    var prevX=u; var prevY=v
    var drawn=visible
    var attached=true
    var tint=0 // 1..8 = Google sprays, negative values = opaque custom ARGB
    var pattern=0
    var ornament=0
    var ox=0f; var oy=0f
    var waveLinks=0
    val rotation=Random.nextFloat()*360f
    var angle=Random.nextFloat()*360f
    val dotX=((abs(sin(u*39.3456+v*11.789)*24634.6345)%1-.5)*12).toFloat()
    val dotY=((abs(sin(u*73.1592+v*91.357)*58392.1947)%1-.5)*12).toFloat()
    val radius=12f+(abs(sin(u*12.9898+v*78.233)*43758.5453)%1*4).toFloat()
    fun clear() { tint=0; pattern=0; ornament=0; ox=0f; oy=0f; waveLinks=0 }
    fun reset(grow:Boolean) {
        if(!drawn || !grow) clear()
        x=u; y=v; prevX=u; prevY=v
        attached=true; drawn=grow || visible
    }
    fun distance2(cx:Float,cy:Float,live:Boolean=false):Float {
        val dx=(if(live) x else u)-cx
        val dy=(if(live) y else v)-cy
        return dx*dx+dy*dy
    }
}

internal class SelfieBeard {
    val points=ArrayList<Hair>(645)
    private var last:Hair?=null
    private var pullX=0f
    private var pullY=0f
    private var cutTicks=0
    val cutting get()=cutTicks>0
    init {
        fun add(x:Int,y:Int,pin:Boolean=true,show:Boolean=true) {
            points.add(Hair(points.size,x.toFloat(),y.toFloat(),pin,show))
        }
        for(r in 0..25) for(c in 0..22) {
            val x=380+c*20
            val y=670+r*20
            add(x,y,(x-600)*(x-600)+(y-700)*(y-700)<240*240,
                r<=14 || (c-11)*(c-11)+(r-14)*(r-14)<121)
        }
        for(r in 1..4) for(c in 0..1) {
            add(380+c*20,670-r*20)
            add(800+c*20,670-r*20)
        }
        for(r in 3 downTo 0) {
            val cols=when(r) {3->3..10; 2->3..11; 1->4..11; else->5..10}
            for(c in cols) add(440+c*20,505-r*20)
        }
    }
    fun reset() { endStroke(); points.forEach { it.reset(false) } }
    fun endStroke() { last=null; pullX=0f; pullY=0f; cutTicks=0 }
    private fun connect(p:Hair,q:Hair,shave:Boolean) {
        if(!p.attached) return
        val dx=p.x-q.x; val dy=p.y-q.y
        val length=sqrt(dx*dx+dy*dy)
        if(length<.0001f) return
        if(shave && dy>80f) p.attached=false
        val k=(20f-length)*.5f/length
        p.x+=dx*k; p.y+=dy*k
        q.x-=dx*k; q.y-=dy*k
    }

    /** Fixed 16 ms ticks. Three backwards constraint passes, then damped Verlet. */
    fun tick(tool:SelfieTool?,cx:Float,cy:Float) {
        val shave=tool==SelfieTool.CLIP
        repeat(3) {
            for(i in points.lastIndex downTo 0) {
                val p=points[i]
                if(p.root && p.attached) { p.x=p.prevX; p.y=p.prevY; continue }
                if(i<598) {
                    if(i>=23) connect(p,points[i-23],shave)
                    if(i%23!=0) connect(p,points[i-1],shave)
                }
                if(p.x>1199f) p.x=2398f-p.x else if(p.x<1f) p.x=2f-p.x
                if(p.y<1f) p.y=2f-p.y
                if(p.y>1399f) {p.y=1399f; p.drawn=false}
            }
        }
        if(cutTicks>0) cutTicks--
        for(i in points.lastIndex downTo 0) {
            val p=points[i]
            if(shave && p.drawn && p.attached && p.distance2(cx,cy,true)<400f) {
                p.attached=false; cutTicks=12
            }
            if(tool==SelfieTool.HAND && p.distance2(cx-pullX,cy-pullY,true)<400f) {
                p.prevX=p.x-pullX; p.prevY=p.y-pullY
            }
            val wind=if(tool==SelfieTool.DRY) sign(p.x-cx)*5500f else 0f
            val nx=p.x+.8f*(p.x-p.prevX)+.000512f*wind
            val ny=p.y+.8f*(p.y-p.prevY)+.000512f*2000f
            p.prevX=p.x; p.prevY=p.y; p.x=nx; p.y=ny
        }
        pullX=0f; pullY=0f
    }

    fun closest(cx:Float,cy:Float,live:Boolean):Hair? {
        var best=70f*70f
        var nearest:Hair?=null
        for(p in points) if(p.attached && p.drawn) {
            val d=p.distance2(cx,cy,live)
            if(d<best) { best=d; nearest=p }
        }
        return nearest
    }

    private fun mark(p:Hair,tool:SelfieTool,x:Float,y:Float) {
        val prev=last
        if(prev===p) return
        val kind=tool.ordinal-SelfieTool.DOTS.ordinal+1
        if(prev!=null) {
            if(kind==2 && prev.distance2(x,y)<225f) return
            val d=p.distance2(prev.u,prev.v)
            if((kind==1 && d<1600f) || (kind==3 && d<6400f)) return
            // Store each stroke edge separately: crossing strokes survive a save and reload.
            if(kind==2 && d<=800f && p.index<598 && prev.index<598) {
                val from=if(p.index<prev.index) p else prev
                val bit=when(abs(p.index-prev.index)) {1->1;22->2;23->4;24->8;else->0}
                from.waveLinks=from.waveLinks or bit
            }
        }
        if(kind==3) p.angle=Random.nextFloat()*360f
        p.pattern=kind; last=p
    }
    fun stroke(tool:SelfieTool,x:Float,y:Float,dx:Float,dy:Float,custom:Int) {
        if(tool==SelfieTool.HAND) { pullX+=dx; pullY+=dy; return }
        if(tool==SelfieTool.DRY) return
        val steps=max(1,ceil(hypot(dx,dy)/10f).toInt())
        for(s in 1..steps) {
            val cx=x-dx*(steps-s)/steps
            val cy=y-dy*(steps-s)/steps
            if(tool in SelfieTool.DOTS..SelfieTool.TRIANGLE) {
                closest(cx,cy,false)?.let { mark(it,tool,cx,cy) }
                continue
            }
            for(p in points) {
                if(tool==SelfieTool.GROW) {
                    if(p.distance2(cx,cy)<10000f) p.reset(true)
                } else if(p.drawn && p.attached) {
                    if(tool==SelfieTool.CLIP) {
                        if(p.distance2(cx,cy,true)<400f) { p.attached=false; cutTicks=12 }
                    } else if(p.distance2(cx,cy)<400f) {
                        when(tool) {
                            SelfieTool.CLEAN -> p.clear()
                            SelfieTool.CUSTOM -> p.tint=custom
                            else -> p.tint=tool.ordinal-SelfieTool.RED.ordinal+1
                        }
                    }
                }
            }
        }
    }

    fun canUse(color:Int):Boolean {
        val used=points.filter {it.attached && it.drawn && it.tint<0}.mapTo(mutableSetOf()){it.tint}
        return used.size<12 || color in used
    }
    // Local, versioned draft. Falling hair remains cut. Do not retain motion or a running tool.
    fun encode():String {
        val bytes=ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(1)
            for(p in points) {
                out.writeBoolean(p.drawn && p.attached)
                out.writeBoolean(p.attached)
                if(!p.drawn || !p.attached) continue
                out.writeInt(p.tint); out.writeByte(p.pattern); out.writeByte(p.ornament)
                out.writeFloat(p.ox); out.writeFloat(p.oy); out.writeFloat(p.angle)
                out.writeByte(p.waveLinks)
            }
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }
    fun restore(data:String?) {
        reset()
        if(data==null) return
        try {
            require(data.length<32000)
            DataInputStream(ByteArrayInputStream(Base64.getDecoder().decode(data))).use { input ->
                require(input.readInt()==1)
                for(p in points) {
                    p.drawn=input.readBoolean(); p.attached=input.readBoolean()
                    if(!p.drawn || !p.attached) continue
                    p.tint=input.readInt(); p.pattern=input.readUnsignedByte(); p.ornament=input.readUnsignedByte()
                    p.ox=input.readFloat(); p.oy=input.readFloat(); p.angle=input.readFloat()
                    p.waveLinks=input.readUnsignedByte()
                    require(p.tint<=8 && p.pattern<=3 && p.ornament<=14 && abs(p.ox)<=70 && abs(p.oy)<=70 && p.angle in 0f..360f)
                }
                require(input.read()==-1)
            }
        } catch (_:Exception) { reset() }
    }
}
