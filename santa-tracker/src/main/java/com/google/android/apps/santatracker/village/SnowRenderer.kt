/* Google Santa Tracker Snowball Storm, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village


import android.content.res.AssetManager
import android.graphics.*
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** Orthographic camera at the Web scene's tilt. The same transform is used for
 * terrain, actors, billboards and particles, including depth while descending. */
private const val CAMERA = """
uniform vec4 view;
vec4 project(vec3 p) {
    vec2 d = p.xy - view.xy;
    return vec4(d.x * view.z, (.587785*p.z - .809017*d.y)*view.w,
                -(.587785*d.y + .809017*p.z)/1300., 1.);
}
"""

private class SnowProgram(vertex: String, fragment: String) {
    val id = glCreateProgram()
    private val camera: Int
    init {
        val ok = IntArray(1)
        fun attach(type: Int, source: String) {
            val shader = glCreateShader(type)
            glShaderSource(shader,source)
            glCompileShader(shader)
            glGetShaderiv(shader,GL_COMPILE_STATUS,ok,0)
            check(ok[0] != 0) { glGetShaderInfoLog(shader) }
            glAttachShader(id,shader)
            glDeleteShader(shader)
        }
        attach(GL_VERTEX_SHADER,CAMERA + vertex)
        attach(GL_FRAGMENT_SHADER,"precision mediump float;\n" + fragment)
        glBindAttribLocation(id,0,"point")
        glBindAttribLocation(id,1,"tex")
        glBindAttribLocation(id,2,"tint")
        glLinkProgram(id)
        glGetProgramiv(id,GL_LINK_STATUS,ok,0)
        check(ok[0] != 0) { glGetProgramInfoLog(id) }
        camera = uniform("view")
    }

    fun uniform(name: String) = glGetUniformLocation(id,name)
    fun use(m: SnowMatch, halfWidth: Float, y: Float) {
        glUseProgram(id)
        glUniform4f(camera,m.cameraX,y,1f/halfWidth,16f/9f/halfWidth)
    }
}

private fun buffer() = IntArray(1).also { glGenBuffers(1,it,0) }[0]
private fun bytes(size: Int) = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())

/** All elves share one immutable vertex buffer. Changing pose only moves the byte offset. */
private class SnowRig(assets: AssetManager) {
    private val program = SnowProgram("""
        attribute vec3 point;
        attribute vec2 tex;
        uniform vec3 center;
        uniform vec2 facing;
        varying mediump vec2 uv;
        void main() {
            vec3 p = point * (5.0/2048.0);
            vec2 side = vec2(facing.y,-facing.x);
            gl_Position = project(center + vec3(side*p.x + facing*p.z, p.y));
            uv = 512.*tex;
        }
    ""","""
        varying mediump vec2 uv;
        uniform vec3 hair, skin, coat;
        uniform float pony;
        uniform float opacity;
        void main() {
            vec3 color;
            if (uv.y < 153.) {
                if (uv.x < 128. && pony < .5) discard;
                color = uv.x < 256. ? hair : vec3(1.);
            } else if (uv.y < 327.) {
                float eyes = min(distance(uv,vec2(44.,207.)),distance(uv,vec2(150.,207.)));
                color = eyes < 21. ? vec3(.2) : skin;
            } else if (uv.x > 252. && uv.x < 312. && uv.y > 460.) {
                color = vec3(.976,.831,.282);
            } else {
                color = uv.y < 467. ? coat : vec3(.2);
            }
            gl_FragColor = vec4(color*opacity,opacity);
        }
    """)
    private val vbo = buffer()
    private val position = program.uniform("center")
    private val facing = program.uniform("facing")
    private val hair = program.uniform("hair")
    private val skin = program.uniform("skin")
    private val coat = program.uniform("coat")
    private val pony = program.uniform("pony")
    private val opacity = program.uniform("opacity")
    private val hairs = intArrayOf(0x2F3030,0x7C4149,0xAB2923,0xEA9639)
    private val skins = intArrayOf(0xE7C241,0x936644,0xB8906D,0xDBBC99)
    private val coats = intArrayOf(0x84488F,0xD55040,0x4DB1E9,0x55AB57,0x56BBCA,0xBC3EB4)
    private val stride: Int
    private val count: Int
    private val poses = IntArray(9)
    private val frames = IntArray(9)
    private val fps = IntArray(9)

    init {
        val raw = assets.open("snowball/elf.bin").use { it.readBytes() }
        val data = bytes(raw.size).apply { put(raw); rewind() }
        val vertices = data.getShort(0).toInt()
        count = data.getShort(2).toInt()
        stride = vertices*6
        var offset = 4+2*count+4*vertices
        for (i in poses.indices) {
            frames[i] = data.getShort(offset).toInt()
            fps[i] = data.getShort(offset+2).toInt()
            poses[i] = offset+4
            offset = poses[i]+frames[i]*stride
        }
        check(offset == raw.size)
        glBindBuffer(GL_ARRAY_BUFFER,vbo)
        glBufferData(GL_ARRAY_BUFFER,raw.size,data,GL_STATIC_DRAW)
    }

    private fun color(location: Int, rgb: Int) {
        glUniform3f(location,Color.red(rgb)/255f,Color.green(rgb)/255f,Color.blue(rgb)/255f)
    }

    fun draw(m: SnowMatch, half: Float, y: Float) {
        program.use(m,half,y)
        glBindBuffer(GL_ARRAY_BUFFER,vbo)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,vbo)
        glVertexAttribPointer(1,2,GL_UNSIGNED_SHORT,true,4,4+2*count)
        for (e in m.elves) {
            if (abs(e.x-m.cameraX) > half+40 || abs(e.y-y) > half+480) continue
            val age = m.tick-e.out
            if (!e.alive && (age >= 132 || (e.sunk && age > 22))) continue
            var clip = 0
            var time = m.tick + e.id*13
            var z = altitude(e.landing,m.tick)
            when {
                !e.alive -> {
                    clip = 3+e.fall
                    time = age
                    val length = (frames[clip]-1)*60/fps[clip]
                    if (time >= length) { time -= length; clip += 3 }
                    if (e.sunk) z -= age*age*.11f
                    else {
                        val lift = max(0,age-90)/42f
                        z += lift*lift*64/1.5f
                    }
                }
                m.tick-e.thrown < 36 -> { clip = 2; time = m.tick-e.thrown }
                e.goal >= 0 -> clip = 1
            }
            val frame = (time*fps[clip]/60)%frames[clip]
            glVertexAttribPointer(0,3,GL_SHORT,false,6,poses[clip]+stride*frame)
            glUniform3f(position,e.x,e.y,z+1f)
            glUniform2f(facing,e.dx,e.dy)
            color(skin,skins[e.skin])
            color(hair,hairs[e.hair])
            color(coat,coats[e.suit])
            glUniform1f(pony,(e.id%2).toFloat())
            glUniform1f(opacity,if (e.alive) 1f else min(1f,(132-age)/42f))
            glDrawElements(GL_TRIANGLES,count,GL_UNSIGNED_SHORT,4)
        }
    }
}

private fun altitude(landing: Int, tick: Int) = max(0,landing-tick)*1.4f

internal class SnowRenderer(private val assets: AssetManager, private val game: SnowGame) : GLSurfaceView.Renderer {
    private lateinit var rig: SnowRig
    private lateinit var batch: SnowBatch
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        glClearColor(113/255f,167/255f,219/255f,1f)
        glEnable(GL_DEPTH_TEST)
        glDepthFunc(GL_LEQUAL)
        glEnable(GL_BLEND)
        glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        batch = SnowBatch(assets)
        rig = SnowRig(assets)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) = glViewport(0,0,width,height)

    override fun onDrawFrame(gl: GL10?) {
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        synchronized(game) {
            val m = game.match ?: return
            val drop = altitude(m.me.landing,m.tick)
            val half = 398f + .27f*drop
            val y = m.cameraY - .51f*drop
            batch.begin(m,half,y)
            batch.ground(m)
            batch.props(m)
            batch.end()
            rig.draw(m,half,y)
            batch.begin(m,half,y)
            batch.effects(m)
            batch.end()
        }
    }
}

/** One texture atlas and a streaming triangle buffer. No bitmap allocation per frame. */
private class SnowBatch(assets: AssetManager) {
    private val program = SnowProgram("""
        attribute vec3 point;
        attribute vec2 tex;
        attribute vec4 tint;
        varying mediump vec2 uv;
        varying lowp vec4 shade;
        void main() {
            gl_Position = project(point);
            uv = tex/1024.;
            shade = tint;
        }
    ""","""
        varying mediump vec2 uv;
        varying lowp vec4 shade;
        uniform sampler2D image;
        void main() {
            vec4 value = texture2D(image,uv)*shade;
            if (value.a < .025) discard;
            gl_FragColor = value;
        }
    """)
    private val vbo = buffer()
    private val buf = bytes(24576*36).asFloatBuffer()
    private val hexX = floatArrayOf(32f,16f,-16f,-32f,-16f,16f,32f)
    private val hexY = floatArrayOf(0f,27.712812f,27.712812f,0f,-27.712812f,-27.712812f,0f)
    private val sides = intArrayOf(0xd0dfee,0xe1ecf7,0xbccfe5)
    private val gx = FloatArray(4)
    private val gy = FloatArray(4)
    private var cx = 0f
    private var cy = 0f
    private var half = 0f

    init {
        val atlas = Bitmap.createBitmap(1024,1024,Bitmap.Config.ARGB_8888)
        val c = Canvas(atlas)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        fun stamp(name: String, x: Int, y: Int, size: Int) {
            val image = assets.open("snowball/$name.png").use { requireNotNull(BitmapFactory.decodeStream(it)) }
            c.drawBitmap(image,null,Rect(x,y,x+size,y+size),paint)
            image.recycle()
        }
        stamp("tiles",0,0,1024)
        stamp("parachute",0,256,256)
        stamp("snowball",256,256,64)
        stamp("shield-gift",384,256,512)
        val wrap = intArrayOf(0xFADE4B,0xBE584A,0xE68F49,0xFADF4B,0x87488F,0x87488F,0x4EB3EA)
        val ribbon = intArrayOf(0xBE584A,0xFADE4B,0x4EB3EC,0x4EB3EC,0x67B783,0xFADF4B,0x87488F)
        for (i in wrap.indices) {
            val x = i*128f
            paint.color = wrap[i] or Color.BLACK
            c.drawRect(x,768f,x+128,896f,paint)
            paint.color = ribbon[i] or Color.BLACK
            c.drawRect(x+48,768f,x+80,896f,paint)
            c.drawRect(x,816f,x+128,848f,paint)
        }
        paint.color = Color.WHITE
        c.drawRect(980f,980f,1024f,1024f,paint)
        c.drawCircle(64f,960f,62f,paint)
        paint.shader = RadialGradient(192f,960f,62f,
            intArrayOf(0x1534eaff,0x5845dfff,0xce40d7ff.toInt(),0xf6ffffff.toInt()),
            floatArrayOf(0f,.78f,.94f,1f), Shader.TileMode.CLAMP)
        c.drawCircle(192f,960f,62f,paint)
        val texture = IntArray(1)
        glGenTextures(1,texture,0)
        glBindTexture(GL_TEXTURE_2D,texture[0])
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL_TEXTURE_2D,0,atlas,0)
        atlas.recycle()
    }

    fun begin(m: SnowMatch, width: Float, y: Float) {
        cx = m.cameraX
        cy = y
        half = width
        program.use(m,half,y)
        glEnableVertexAttribArray(2)
        glBindBuffer(GL_ARRAY_BUFFER,vbo)
        glVertexAttribPointer(0,3,GL_FLOAT,false,36,0)
        glVertexAttribPointer(1,2,GL_FLOAT,false,36,12)
        glVertexAttribPointer(2,4,GL_FLOAT,false,36,20)
    }

    private fun flush() {
        val count = buf.position()
        if (count == 0) return
        buf.flip()
        glBufferData(GL_ARRAY_BUFFER,count*4,buf,GL_STREAM_DRAW)
        glDrawArrays(GL_TRIANGLES,0,count/9)
        buf.clear()
    }

    fun end() {
        flush()
        glDisableVertexAttribArray(2)
    }

    private fun vertex(x: Float, y: Float, z: Float, color: Int = 0xffffff,
                       a: Float = 1f, u: Float = 1000f, v: Float = 1000f) {
        if (!buf.hasRemaining()) flush()
        buf.put(x).put(y).put(z).put(u).put(v)
            .put(Color.red(color)*a/255).put(Color.green(color)*a/255).put(Color.blue(color)*a/255).put(a)
    }

    private fun quad(x: Float,y: Float,z: Float, w: Float,h: Float, u: Float,v: Float,size: Float,
                     color: Int = 0xffffff, a: Float = 1f, flat: Boolean = false) {
        val l = x-w*.5f
        val r = x+w*.5f
        val dy = h * if (flat) .5f else .4045085f
        val dz = h * if (flat) 0f else .2938925f
        vertex(l,y-dy,z+dz,color,a,u,v)
        vertex(r,y-dy,z+dz,color,a,u+size,v)
        vertex(r,y+dy,z-dz,color,a,u+size,v+size)
        vertex(r,y+dy,z-dz,color,a,u+size,v+size)
        vertex(l,y+dy,z-dz,color,a,u,v+size)
        vertex(l,y-dy,z+dz,color,a,u,v)
    }

    fun ground(m: SnowMatch) {
        val map = m.island
        for (i in map.state.indices) {
            val state = map.state[i]
            if (state == 0) continue
            var x = map.x[i]
            val y = map.y[i]
            if (abs(x-cx) > half+66 || abs(y-cy) > half*.72f+136) continue
            var z = if (state == SnowIsland.CLIFF) 32f else 0f
            val elapsed = m.tick-map.changed[i]
            var alpha = 1f
            if (state == SnowIsland.SINK) {
                if (elapsed >= 18) continue
                z -= elapsed*elapsed/9f
                alpha -= elapsed/18f
            } else if (state == SnowIsland.SHAKE) {
                x += sin(elapsed*.748f)*1.5f
            }
            val top = if (state == SnowIsland.CLIFF) 0xf0f7ff else 0xffffff
            for (j in 1..4) {
                vertex(x+32,y,z,top,alpha)
                vertex(x+hexX[j],y+hexY[j],z,top,alpha)
                vertex(x+hexX[j+1],y+hexY[j+1],z,top,alpha)
            }
            for (j in 0..2) {
                val x0 = x+hexX[j]
                val y0 = y+hexY[j]
                val x1 = x+hexX[j+1]
                val y1 = y+hexY[j+1]
                val side = sides[j]
                vertex(x0,y0,z,side,alpha)
                vertex(x1,y1,z,side,alpha)
                vertex(x1,y1,z-32,side,alpha)
                vertex(x1,y1,z-32,side,alpha)
                vertex(x0,y0,z-32,side,alpha)
                vertex(x0,y0,z,side,alpha)
            }
            if (map.tree[i] >= 0) {
                quad(x,y+20,z+32,128f,128f,256f*map.tree[i],0f,256f,a=alpha)
            }
        }
    }

    private fun parachute(x: Float,y: Float,z: Float) {
        quad(x+sin(z/147*PI.toFloat())*4f,y-9f,z+64,64f,64f,0f,256f,256f)
    }

    fun props(m: SnowMatch) {
        for (g in m.gifts) {
            val x = m.island.x[g.tile]
            val y = m.island.y[g.tile]
            if (abs(x-cx) > half+40) continue
            val z = altitude(g.landing,m.tick)
            if (z > 0) parachute(x,y,z-15)
            quad(x,y,.4f,22f,18f,0f,896f,128f,0x458cb5,.22f,true)
            val a = (m.tick-g.landing)*.01f
            val r = if (g.shield) 10.6f else 8.5f + g.tile%5
            val h = if (g.shield) 13f else 10f + g.tile%6
            val bottom = z+3f+sin(a*5)*1.6f
            for (i in 0..3) {
                gx[i] = x+r*cos(a+i*1.5707963f)
                gy[i] = y+r*sin(a+i*1.5707963f)
            }
            val u = if (g.shield) 384f else (g.tile%7)*128f
            val v = if (g.shield) 512f else 768f
            val s = if (g.shield) 256f else 128f
            for (i in 0..3) {
                val j = (i+1)%4
                if (gx[i] <= gx[j]) continue
                val tint = if (i%2 == 0) 0xeeeeee else 0xcccccc
                vertex(gx[i],gy[i],bottom,tint,1f,u+s,v+s)
                vertex(gx[j],gy[j],bottom,tint,1f,u,v+s)
                vertex(gx[j],gy[j],bottom+h,tint,1f,u,v)
                vertex(gx[j],gy[j],bottom+h,tint,1f,u,v)
                vertex(gx[i],gy[i],bottom+h,tint,1f,u+s,v)
                vertex(gx[i],gy[i],bottom,tint,1f,u+s,v+s)
            }
            val top = if (g.shield) 256f else v
            for (j in 1..2) {
                vertex(gx[0],gy[0],bottom+h,u=u,v=top)
                vertex(gx[j],gy[j],bottom+h,u=u+s,v=if (j==1) top else top+s)
                vertex(gx[j+1],gy[j+1],bottom+h,u=if (j==1) u+s else u,v=top+s)
            }
        }
        for (e in m.elves) {
            if (!e.alive || abs(e.x-cx) > half+36) continue
            val z = altitude(e.landing,m.tick)
            val size = 1f-z/700f
            if (z > 0) parachute(e.x,e.y,z)
            if (e === m.me) marker(e,size)
            else quad(e.x,e.y,.45f,24f*size,21f*size,0f,896f,128f,0x548aba,.25f,true)
        }
    }

    private fun marker(elf: SnowElf, k: Float) {
        val color = 0xea4335
        fun point(forward: Float, side: Float) {
            vertex(elf.x + elf.dx*forward + elf.dy*side, elf.y+elf.dy*forward-elf.dx*side,1f,color,.85f)
        }
        for (i in 0 until 36) {
            val a = i*.17453293f
            val b = a+.17453293f
            val x = cos(a)*k
            val y = sin(a)*k
            val u = cos(b)*k
            val v = sin(b)*k
            point(15*x,15*y); point(11*x,11*y); point(15*u,15*v)
            point(11*x,11*y); point(11*u,11*v); point(15*u,15*v)
        }
        if (k >= 1f) {
            point(25.5f,0f); point(17.5f,-7f); point(20.5f,0f)
            point(25.5f,0f); point(17.5f,7f); point(20.5f,0f)
        }
    }

    fun effects(m: SnowMatch) {
        for (e in m.elves) {
            if (!e.alive || e.shield <= m.tick) continue
            val a = min(1f,(e.shield-m.tick)/20f)
            quad(e.x,e.y+13,32f,44f,44f,128f,896f,128f,a=a)
        }
        for (shot in m.shots) {
            val r = shot.size
            for (i in min(6,m.tick-shot.born) downTo 1) {
                val d = i*5.5f
                val size = (7-i)*r*.13f
                quad(shot.x-shot.dx*d,shot.y-shot.dy*d,shot.z,size,size,0f,896f,128f,0xaaccff,.48f)
            }
            quad(shot.x,shot.y,shot.z,r,r,256f,256f,64f)
        }
        for (p in m.bursts) {
            if (abs(p.x-cx) > half+80) continue
            val t = (m.tick-p.tick)/22f
            for (i in 0..11) {
                val a = i*2.4f
                val dist = (22+p.size)*t*(1f-i%3*.22f)
                val size = (4+i%4)*(1-t)
                quad(p.x+cos(a)*dist,p.y+sin(a)*dist,p.z+(55+i%5*11)*t-110*t*t,
                    size,size,256f,256f,64f)
            }
        }
    }
}
