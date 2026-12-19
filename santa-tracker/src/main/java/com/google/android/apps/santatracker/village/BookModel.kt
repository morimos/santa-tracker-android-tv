/* Apache-2.0. Native adaptation of Santa Tracker Web storybook, © 2020 Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import kotlin.math.*

internal enum class BookMode { READ, SEEK, WATER }
internal enum class BookKey(val dx:Int=0,val dy:Int=0) {
    LEFT(-1), RIGHT(1), UP(0,-1), DOWN(0,1), OK, BACK, MENU
}
internal enum class BookEvent { STAY, TURN, SOUND, MOVE, HELP, EXIT }

/** One-based page numbers, like the storybook slider and the asset names. */
internal class BookModel(initial:Int=1, var muted:Boolean=true, initialLullaby:Boolean=false) {
    companion object {
        const val COUNT=22
        const val CHANGE_MS=1000L
        const val TURN_MS=2133L // transition.json, 48 frames at 45 fps and half speed
        fun underwater(page:Int)=page==1 || page in 7..19 || page==22
        fun cropTop(page:Int)=if(page==1 || page==19) 296 else 448
    }
    var page=initial.coerceIn(1,COUNT)
        private set
    var selection=page
        private set
    var mode=BookMode.READ
        private set
    // Keep the current piece on page 19 just like Storybook.onUpdate.
    var lullaby=page>=20 || (page==19 && initialLullaby)
        private set
    var x=.5f
        private set
    var y=.5f
        private set
    fun leaveMode() {mode=BookMode.READ; selection=page}
    private fun turn(target:Int):BookEvent {
        val old=page
        page=if(target>COUNT) 1 else target.coerceAtLeast(1)
        leaveMode()
        if(page==old) return BookEvent.STAY
        if(page!=19) lullaby=page>19
        return BookEvent.TURN
    }
    fun drift(dx:Float,dy:Float) {
        if(mode!=BookMode.WATER) return
        x=(x+dx).coerceIn(.045f,.955f)
        y=(y+dy).coerceIn(.06f,.90f)
    }
    fun press(key:BookKey):BookEvent {
        if(key==BookKey.BACK) {
            if(mode==BookMode.READ) return BookEvent.EXIT
            leaveMode()
            return BookEvent.STAY
        }
        if(key==BookKey.MENU) return BookEvent.HELP
        when(mode) {
            BookMode.SEEK -> when(key) {
                BookKey.OK -> return turn(selection)
                BookKey.UP,BookKey.DOWN -> leaveMode()
                else -> selection=(selection+key.dx).coerceIn(1,COUNT)
            }
            BookMode.WATER -> {
                if(key==BookKey.OK) leaveMode()
                else {
                    drift(key.dx*.03f,key.dy*.05333333f)
                    return BookEvent.MOVE
                }
            }
            BookMode.READ -> when(key) {
                BookKey.LEFT -> return turn(page-1)
                BookKey.RIGHT -> return turn(page+1)
                BookKey.UP -> {muted=!muted; return BookEvent.SOUND}
                BookKey.DOWN -> {selection=page; mode=BookMode.SEEK}
                BookKey.OK -> {
                    if(!underwater(page)) return turn(page+1)
                    x=.5f; y=.5f; mode=BookMode.WATER
                }
                else -> Unit
            }
        }
        return BookEvent.STAY
    }
}

/**
 * CPU counterpart of TouchTexture.js and WaterEffect.js. A 64 × 64 displacement
 * field drives the native Canvas mesh. The lettering and UI stay outside the water.
 */
internal class BookWater {
    private class Drop(var x:Float,var y:Float,val vx:Float,val vy:Float,val force:Float,var age:Float=0f)
    private val trail=ArrayList<Drop>(64)
    private var px=.5f
    private var py=.5f
    private val amplitude=FloatArray(65*65)
    private val directionX=FloatArray(65*65)
    private val directionY=FloatArray(65*65)
    val mesh=FloatArray(65*65*2)
    val moving get()=trail.isNotEmpty()
    fun reset(x:Float=.5f,y:Float=.5f) {trail.clear(); px=x; py=y}
    fun touch(x:Float,y:Float) {
        val dx=x-px; val dy=y-py
        val dd=dx*dx+dy*dy
        if(dd<.00000001f) return
        val len=sqrt(dd)
        if(trail.size>=64) trail.removeAt(0)
        trail.add(Drop(x,y,dx/len,dy/len,min(dd*10000f,1f)))
        px=x; py=y
    }
    fun advance(ms:Long) {
        val step=ms/ (1000f/60f)
        for(i in trail.lastIndex downTo 0) {
            val p=trail[i]
            val speed=p.force*step/64f*(1-p.age/64f)
            p.x+=p.vx*speed; p.y+=p.vy*speed
            p.age+=step
            if(p.age>=64f) trail.removeAt(i)
        }
    }
    fun buildMesh() {
        amplitude.fill(0f); directionX.fill(0f); directionY.fill(0f)
        for(p in trail) {
            val t=p.age/64f
            val v=if(t<.3f) sin(t/.3f*1.5707964f) else 1f-((t-.3f)/.7f).pow(2)
            val a=v*p.force
            val x=p.x*64f; val y=p.y*64f
            for(j in max(1,y.toInt()-14)..min(63,y.toInt()+14)) {
                for(i in max(1,x.toInt()-14)..min(63,x.toInt()+14)) {
                    val r2=(x-i)*(x-i)+(y-j)*(y-j)
                    if(r2>196f) continue
                    val k=j*65+i
                    val weight=.2f*a*exp(-r2/64f)
                    amplitude[k]=amplitude[k]*(1-weight)+a*weight
                    directionX[k]=directionX[k]*(1-weight)+(1+p.vx)*.5f*weight
                    directionY[k]=directionY[k]*(1-weight)+(1-p.vy)*.5f*weight
                }
            }
        }
        for(k in amplitude.indices) {
            val shift=amplitude[k]*.03f
            mesh[k*2]=(k%65/64f+(2*directionX[k]-1)*shift)*1920f
            mesh[k*2+1]=(k/65/64f-(2*directionY[k]-1)*shift)*1080f
        }
    }
}
