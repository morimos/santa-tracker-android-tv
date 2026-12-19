/* Google Santa Tracker Elf Ski, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** Immutable snapshot for the GL thread. The camera stops at impact while the elf rolls forward. */
internal class SkiFrame(g: SkiGame) {
    val cx = (if (g.crashTicks == 0) g.x else g.crashX) + sin(g.angle)*10
    val cy = (if (g.crashTicks == 0) g.y else g.crashY) + 135 + cos(g.angle)*50
    val x = (g.x-cx).toFloat()
    val z = (g.y-cy).toFloat()
    val angle = Math.toDegrees(g.angle).toFloat()
    val roll = g.roll
    val twist = g.twist
    val spin = g.spin
    val crash = min(1f,g.crashTicks/120f)
    val tick = g.tick
    val trees = g.slope.trees
    val gifts = g.slope.gifts
    val trailX = g.trailX.clone()
    val trailY = g.trailY.clone()
}

/** Orthographic native scene. The atlas is batched as quads to avoid TV point-size limits. */
internal class SkiRenderer(private val assets: AssetManager,initial: SkiFrame) : GLSurfaceView.Renderer {
    @Volatile var scene = initial

    private val treeBatch = vertices(380*6)
    private val trail = vertices(SkiGame.TRAIL*2)
    private val elf = model("elf")
    private val box = model("present")
    private val ball = sphere()
    private val colors = arrayOf(
        intArrayOf(0xfade4b,0xbe584a),intArrayOf(0xbe584a,0xfade4b),intArrayOf(0xe68f49,0x4eb3ec),
        intArrayOf(0xfadf4b,0x4eb3ec),intArrayOf(0x87488f,0x67b783), intArrayOf(0x87488f,0xfadf4b),
        intArrayOf(0x4eb3ea,0x87488f)
    )
    private val textures = IntArray(2)
    private val transform = FloatArray(16)
    private var matrixId = 0
    private var kindId = 0
    private var primaryId = 0
    private var secondaryId = 0

    private fun vertices(count: Int) = ByteBuffer.allocateDirect(count*32)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    private fun model(name: String): FloatBuffer {
        val data = assets.open("ski/$name.bin").use { it.readBytes() }
        val bytes = ByteBuffer.allocateDirect(data.size).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put(data)
        bytes.rewind()
        return bytes.asFloatBuffer()
    }

    private fun FloatBuffer.vertex(x: Float,y: Float,z: Float,u: Float = 0f,v: Float = 0f) {
        put(x).put(y).put(z).put(0f).put(1f).put(0f).put(u).put(v)
    }

    private fun sphere(): FloatBuffer {
        val data = vertices(8*8*6)
        fun point(i: Int,j: Int) {
            val a = i*PI/4
            val b = j*PI/8-PI/2
            val x = (cos(a)*cos(b)).toFloat()
            val y = sin(b).toFloat()
            val z = (sin(a)*cos(b)).toFloat()
            data.put(x).put(y).put(z).put(x).put(y).put(z).put(0f).put(0f)
        }
        for (i in 0..7) for (j in 0..7) {
            point(i,j); point(i+1,j); point(i,j+1)
            point(i,j+1); point(i+1,j); point(i+1,j+1)
        }
        return data
    }

    override fun onSurfaceCreated(gl: GL10?,config: EGLConfig?) {
        val program = glCreateProgram()
        val ok = IntArray(1)
        fun compile(type: Int, code: String) {
            val shader = glCreateShader(type)
            glShaderSource(shader,code)
            glCompileShader(shader)
            glGetShaderiv(shader,GL_COMPILE_STATUS,ok,0)
            check(ok[0] != 0) { glGetShaderInfoLog(shader) }
            glAttachShader(program,shader)
            glDeleteShader(shader)
        }
        compile(GL_VERTEX_SHADER,"""
            uniform mat4 projection, model;
            attribute vec3 position, normal;
            attribute vec2 uv;
            varying vec2 tex;
            varying vec3 n;
            void main() {
                tex = uv;
                n = normalize(mat3(model) * normal);
                gl_Position = projection * model * vec4(position,1.0);
            }
        """.trimIndent())
        compile(GL_FRAGMENT_SHADER,"""
            precision mediump float;
            uniform sampler2D image;
            uniform vec3 primary, secondary;
            uniform int kind;
            varying vec2 tex;
            varying vec3 n;
            void main() {
                if (kind == 1) {
                    vec4 pixel = texture2D(image,tex);
                    if (pixel.a < 0.1) discard;
                    gl_FragColor = pixel;
                    return;
                }
                vec3 light = normalize(vec3(-0.2,0.92,0.38));
                float amount = dot(normalize(n),light);
                float brightness = 0.85 + 0.24*amount;
                vec3 color = primary;
                if (kind == 0) {
                    color = texture2D(image,tex).rgb * brightness;
                } else if (kind == 2) {
                    bool ribbon = abs(tex.x - 0.25) < 0.0625 || abs(tex.y - 0.75) < 0.0625;
                    color = (ribbon ? secondary : primary) * brightness;
                } else if (kind == 3) {
                    color = mix(vec3(0.69,0.82,0.91),vec3(1.0),0.5+0.5*amount);
                }
                gl_FragColor = vec4(color,1.0);
            }
        """.trimIndent())
        listOf("position","normal","uv").forEachIndexed { i,name -> glBindAttribLocation(program,i,name) }
        glLinkProgram(program)
        glGetProgramiv(program,GL_LINK_STATUS,ok,0)
        check(ok[0] != 0) { glGetProgramInfoLog(program) }
        glUseProgram(program)
        repeat(3) { glEnableVertexAttribArray(it) }
        matrixId = glGetUniformLocation(program,"model")
        primaryId = glGetUniformLocation(program,"primary")
        secondaryId = glGetUniformLocation(program,"secondary")
        kindId = glGetUniformLocation(program,"kind")
        glUniform1i(glGetUniformLocation(program,"image"),0)
        val view = FloatArray(16)
        val ortho = FloatArray(16)
        val vp = FloatArray(16)
        Matrix.setLookAtM(view,0,0f,800f,800f,0f,0f,0f,0f,1f,0f)
        Matrix.orthoM(ortho,0,-480f,480f,-270f,270f,1f,2200f)
        Matrix.multiplyMM(vp,0,ortho,0,view,0)
        glUniformMatrix4fv(glGetUniformLocation(program,"projection"),1,false,vp,0)
        glGenTextures(2,textures,0)
        listOf("elf","tiles").forEachIndexed { i,name ->
            val texture = assets.open("ski/$name.png").use { checkNotNull(BitmapFactory.decodeStream(it)) }
            glBindTexture(GL_TEXTURE_2D,textures[i])
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GL_TEXTURE_2D,0,texture,0)
            glGenerateMipmap(GL_TEXTURE_2D)
            texture.recycle()
        }
        glClearColor(245f/255,242f/255,226f/255,1f)
        glEnable(GL_DEPTH_TEST)
        glDepthFunc(GL_LEQUAL)
        glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
        glEnable(GL_BLEND)
    }

    override fun onSurfaceChanged(gl: GL10?,width: Int,height: Int) = glViewport(0,0,width,height)

    private fun color(id: Int,rgb: Int) = glUniform3f(id,(rgb shr 16 and 255)/255f,
        (rgb shr 8 and 255)/255f,(rgb and 255)/255f)

    private fun draw(data: FloatBuffer,kind: Int,count: Int = data.capacity()/8,
                     mode: Int = GL_TRIANGLES) {
        if (count == 0) return
        glUniformMatrix4fv(matrixId,1,false,transform,0)
        glUniform1i(kindId,kind)
        data.position(0)
        glVertexAttribPointer(0,3,GL_FLOAT,false,32,data)
        data.position(3)
        glVertexAttribPointer(1,3,GL_FLOAT,false,32,data)
        data.position(6)
        glVertexAttribPointer(2,2,GL_FLOAT,false,32,data)
        glDrawArrays(mode,0,count)
    }

    private fun trees(s: SkiFrame) {
        treeBatch.clear()
        for (tree in s.trees) {
            val x = (tree.x-s.cx).toFloat()
            val z = (tree.y-s.cy).toFloat()
            if (abs(x) > 544 || abs(z-72) > 480) continue
            val u = (tree.tile%4)*.25f
            val v = (tree.tile/4)*.25f
            // Camera-facing plane, 128 DIP square, centered 72 units above the tree base.
            val offset = 45.254833f
            treeBatch.vertex(x-64,72+offset,z-offset,u,v)
            treeBatch.vertex(x-64,72-offset,z+offset,u,v+.25f)
            treeBatch.vertex(x+64,72+offset,z-offset,u+.25f,v)
            treeBatch.vertex(x+64,72+offset,z-offset,u+.25f,v)
            treeBatch.vertex(x-64,72-offset,z+offset,u,v+.25f)
            treeBatch.vertex(x+64,72-offset,z+offset,u+.25f,v+.25f)
        }
        Matrix.setIdentityM(transform,0)
        glBindTexture(GL_TEXTURE_2D,textures[1])
        draw(treeBatch,1,treeBatch.position()/8)
    }

    private fun presents(s: SkiFrame) {
        for (gift in s.gifts) {
            val x = (gift.x-s.cx).toFloat()
            val z = (gift.y-s.cy).toFloat()
            val scale = if (gift.pickup < 0) 1f else 1-(s.tick-gift.pickup)/30f
            if (abs(x)>510 || abs(z)>460 || scale <= 0f) continue
            val time = s.tick/60f
            Matrix.setIdentityM(transform,0)
            val h = (24+4*sin(time+gift.phase))*scale
            Matrix.translateM(transform,0,x,h,z)
            Matrix.rotateM(transform,0,gift.phase+gift.spin*time,0f,1f,0f)
            Matrix.scaleM(transform,0,scale*gift.width,scale*gift.height,scale*gift.depth)
            val colors = colors[gift.style]
            color(primaryId,colors[0])
            color(secondaryId,colors[1])
            draw(box,2)
        }
    }

    private fun track(s: SkiFrame,size: Float,height: Float,rgb: Int) {
        trail.clear()
        for (i in 0 until SkiGame.TRAIL) {
            val after = min(i+1,SkiGame.TRAIL-1)
            val before = max(i-1,0)
            val dx = s.trailX[after]-s.trailX[before]
            val dz = s.trailY[after]-s.trailY[before]
            val length = hypot(dx,dz)
            if (length < .01f) continue
            val x = (s.trailX[i]-s.cx).toFloat()
            val z = (s.trailY[i]-s.cy).toFloat()
            val ratio = (i.toFloat()/(SkiGame.TRAIL-1))
            val w = size*min(1f,ratio*3f)/length
            trail.vertex(x-dz*w,height,z+dx*w)
            trail.vertex(x+dz*w,height,z-dx*w)
        }
        color(primaryId,rgb)
        Matrix.setIdentityM(transform,0)
        draw(trail,4,trail.position()/8,GL_TRIANGLE_STRIP)
    }

    override fun onDrawFrame(gl: GL10?) {
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        val s = scene
        glBindTexture(GL_TEXTURE_2D,textures[0])
        track(s,7f,16f,0xcccccc)
        track(s,5f,19f,0xffffff)
        presents(s)
        Matrix.setIdentityM(transform,0)
        Matrix.translateM(transform,0,s.x,24f,s.z)
        Matrix.rotateM(transform,0,s.angle,0f,1f,0f)
        if (s.crash>0) {
            Matrix.rotateM(transform,0,s.roll,1f,0f,0f)
            Matrix.rotateM(transform,0,s.twist,0f,1f,0f)
            Matrix.rotateM(transform,0,s.spin,0f,0f,1f)
        }
        Matrix.scaleM(transform,0,5f,5f,5f)
        draw(elf,0)
        if (s.crash>0) {
            Matrix.translateM(transform,0,0f,-.5f,0f)
            Matrix.scaleM(transform,0,5*s.crash,5*s.crash,5*s.crash)
            draw(ball,3)
        }
        trees(s)
    }
}
