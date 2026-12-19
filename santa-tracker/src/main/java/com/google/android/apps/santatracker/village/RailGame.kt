/* Apache-2.0. Native adaptation of Santa Tracker Web railroad, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import kotlin.math.*

internal data class WorldPoint(val x:Float,val y:Float,val z:Float) {
    fun distance(other:WorldPoint):Float {
        val dx=x-other.x
        val dy=y-other.y
        val dz=z-other.z
        return sqrt(dx*dx+dy*dy+dz*dz)
    }
}
internal data class Aim(val id:Int,val x:Float,val y:Float,val radius:Float,val distance:Float,val point:WorldPoint)
internal data class Award(val x:Float,val y:Float,val start:Float)
internal enum class RailMode { PLAY, PAUSED, OVER }
internal enum class RailKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU, PAUSE, RESUME }

/** Ballistics from js/present.js. The end point stays fixed when the train moves. */
internal class Parcel(val target:Aim, val transform:FloatArray, val wrap:Int) {
    private val from=WorldPoint(transform[12],transform[13],transform[14])
    private val to=target.point
    val duration=max(.001f,from.distance(to)/20f)
    private val arc=min(10f*duration,8f)
    var age=0f
        private set
    fun advance(dt:Float):Boolean {
        age=min(duration,age+dt)
        val f=age/duration
        transform[12]=from.x+(to.x-from.x)*f
        transform[13]=from.y+(to.y-from.y)*f+arc*age*(1-f)
        transform[14]=from.z+(to.z-from.z)*f
        return age>=duration
    }
}

/** Only the GL thread updates the round. The HUD receives immutable snapshots. */
internal class RailGame(initialMuted:Boolean) {
    var muted=initialMuted
        private set
    var mode=RailMode.PLAY
        private set
    var option=0
        private set
    var exit=false
        private set
    var round=0
        private set
    var seconds=0f
        private set
    var elapsed=0f
        private set
    var delivered=0
        private set
    var reserved=0
        private set
    var throwUntil=0f
        private set
    var wrap=nextWrap()
        private set
    private var manual=-1
    val parcels=ArrayList<Parcel>()
    val awards=ArrayList<Award>()
    val score get()=Integer.bitCount(delivered)*100
    val remaining get()=ceil(60f-seconds).toInt().coerceIn(0,60)
    fun aim(visible:List<Aim>):Aim? =
        visible.firstOrNull { it.id==manual && available(it.id) }
            ?: visible.filter { available(it.id) }.minByOrNull {it.distance}
    fun available(id:Int)=(reserved and (1 shl id))==0

    fun step(dt:Float,visible:List<Aim>) {
        if(mode!=RailMode.PLAY) return
        val delta=dt.coerceIn(0f,.5f)
        elapsed+=delta
        if(delivered!=0) seconds=min(60f,seconds+delta)
        awards.removeAll { elapsed-it.start>=1f }
        if(seconds>=60f) {
            mode=RailMode.OVER
            option=0
            return
        }
        val flights=parcels.iterator()
        while(flights.hasNext()) {
            val p=flights.next()
            if(!p.advance(delta)) continue
            delivered=delivered or (1 shl p.target.id)
            val spot=visible.firstOrNull { it.id==p.target.id } ?: p.target
            awards.add(Award(spot.x,spot.y,elapsed))
            flights.remove()
        }
        if(visible.none { it.id==manual }) manual=-1
    }

    private fun nextWrap()=min(3,kotlin.random.Random.nextInt(5))
    private fun restart() {
        delivered=0; reserved=0; elapsed=0f; seconds=0f; manual=-1
        throwUntil=0f; option=0; round++
        wrap=nextWrap()
        parcels.clear(); awards.clear()
        mode=RailMode.PLAY
    }
    fun key(key:RailKey,visible:List<Aim>,launch:FloatArray) {
        if(key==RailKey.PAUSE) {
            if(mode==RailMode.PLAY) { mode=RailMode.PAUSED; option=0 }
            return
        }
        if(key==RailKey.RESUME) {
            if(mode==RailMode.PAUSED) mode=RailMode.PLAY
            return
        }
        if(mode!=RailMode.PLAY) {
            val end=mode==RailMode.OVER
            val count=if(end) 2 else 4
            when(key) {
                RailKey.BACK,RailKey.MENU -> if(end) exit=true else mode=RailMode.PLAY
                RailKey.LEFT,RailKey.UP -> option=(option+count-1)%count
                RailKey.RIGHT,RailKey.DOWN -> option=(option+1)%count
                RailKey.OK -> when(if(end) option*2+1 else option) {
                    0->mode=RailMode.PLAY
                    1->restart()
                    2->muted=!muted
                    3->exit=true
                }
                else -> Unit
            }
            return
        }
        if(key==RailKey.BACK || key==RailKey.MENU) {
            mode=RailMode.PAUSED; option=0
            return
        }
        val current=aim(visible) ?: return
        if(key==RailKey.OK) {
            reserved=reserved or (1 shl current.id)
            parcels.add(Parcel(current,launch.copyOfRange(16,32),wrap))
            wrap=nextWrap()
            throwUntil=elapsed+.17f
            manual=-1
            return
        }
        // Prefer targets in the requested direction. At an edge, wrap to the
        // opposite side so even a nearly collinear group is fully reachable.
        val horizontal=key==RailKey.LEFT||key==RailKey.RIGHT
        val sign=if(key==RailKey.LEFT||key==RailKey.UP) -1 else 1
        val others=visible.filter { it.id!=current.id && available(it.id) }
        fun ahead(a:Aim)=sign*if(horizontal) a.x-current.x else a.y-current.y
        fun cross(a:Aim)=abs(if(horizontal) a.y-current.y else a.x-current.x)
        val next=others.filter { ahead(it)>1f }.minByOrNull { ahead(it)+1.8f*cross(it) }
            ?: others.minByOrNull { ahead(it)+.2f*cross(it) }
        if(next!=null) manual=next.id
    }
}

internal data class RailHudState(
    val mode:RailMode, val option:Int, val muted:Boolean, val score:Int, val remaining:Int,
    val t:Float, val aim:Aim?, val awards:List<Award>, val first:Boolean, val round:Int
)
