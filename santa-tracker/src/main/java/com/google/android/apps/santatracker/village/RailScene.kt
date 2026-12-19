/* Apache-2.0. Native adaptation of Santa Tracker Web railroad, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Compact track and mesh layout written by tools/import-railroad.cjs.
 * Frame = view matrix, throw socket, moving groups and world-space billboards.
 * The projection and the precomputed occlusion checks share a 16:9 viewport. */
internal class RailScene(input:InputStream, upload:(ByteBuffer,ByteBuffer)->Unit) {
    private val hz:Int
    private val last:Int
    val groups:Int
    val sprites:Int
    val actors:FloatArray
    val pose:FloatArray
    val elfOffset:Int
    val visible=ArrayList<Aim>()
    private val frames:FloatArray
    private val masks:IntArray
    val draws:IntArray
    private val starts:IntArray
    var firstDraw=0
        private set
    init {
        val scratch=ByteArray(65536)
        fun block(n:Int):ByteBuffer {
            val b=ByteBuffer.allocateDirect(n).order(ByteOrder.LITTLE_ENDIAN)
            while(b.hasRemaining()) {
                val count=input.read(scratch,0,min(scratch.size,b.remaining()))
                require(count>0) { "Truncated railroad data" }
                b.put(scratch,0,count)
            }
            b.flip()
            return b
        }
        fun ints(n:Int)=IntArray(n).also { block(n*4).asIntBuffer().get(it) }
        fun floats(n:Int)=FloatArray(n).also { block(n*4).asFloatBuffer().get(it) }
        val header=ints(8)
        require(header[0]==0x54524149)
        hz=header[1]; last=header[2]; groups=header[3]; sprites=header[4]
        require(last==60*hz && sprites==21)
        actors=floats(sprites*2)
        elfOffset=(groups+1)*16
        pose=FloatArray(elfOffset+4*sprites)
        frames=floats((last+1)*pose.size)
        masks=ints(last+1)
        draws=ints(header[7])
        var pos=0
        starts=IntArray(last/8+1) {
            val start=pos
            pos+=1+draws[start]*3
            start
        }
        require(pos==draws.size)
        upload(block(header[5]*20),block(header[6]*4))
        sample(0f)
    }
    fun sample(seconds:Float) {
        val time=(seconds*hz).coerceIn(0f,last.toFloat())
        val frame=time.toInt()
        firstDraw=starts[frame/8]
        val a=frame*pose.size
        val b=min(frame+1,last)*pose.size
        val fraction=time-frame
        for(i in pose.indices) pose[i]=frames[a+i]+(frames[b+i]-frames[a+i])*fraction
        val mask=masks[time.roundToInt()]
        visible.clear()
        for(i in 0 until sprites-1) {
            if(mask and (1 shl i)==0) continue
            val offset=elfOffset+i*4
            val x=pose[offset]; val y=pose[offset+1]; val z=pose[offset+2]
            val cx=pose[0]*x+pose[4]*y+pose[8]*z+pose[12]
            val cy=pose[1]*x+pose[5]*y+pose[9]*z+pose[13]
            val cz=pose[2]*x+pose[6]*y+pose[10]*z+pose[14]
            if(cz>=-.1f) continue
            val px=FOCAL / -cz
            val sx=800f+cx*px
            val sy=450f-cy*px
            if(sx !in 0f..1600f || sy !in 0f..900f) continue
            visible.add(Aim(i,sx,sy,(pose[offset+3]*px*.58f).coerceIn(22f,280f),
                sqrt(cx*cx+cy*cy+cz*cz),WorldPoint(x,y,z)))
        }
    }
    companion object { private val FOCAL=450f/tan(Math.toRadians(25.0)).toFloat() }
}
